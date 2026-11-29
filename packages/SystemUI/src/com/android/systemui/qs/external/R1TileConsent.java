package com.android.systemui.qs.external;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Main-thread owner. Never binds or creates a tile merely to preview it. */
public final class R1TileConsent {
    public static final int NOT_ADDED=0, ALREADY_ADDED=1, ADDED=2, DISMISSED=3,
            BAD_COMPONENT=1002, NOT_CURRENT_USER=1003;
    static final int MAX_TILES=20;

    public record Identity(int user, int uid, long serial, long packageUpdated,
            String component, String appLabel) {}
    public record Prompt(UUID token, String appLabel, String tileLabel) {}
    public record Layout(String stored, String defaultLayout) {
        String visibleSource() { return stored == null || stored.isEmpty() ? defaultLayout : stored; }
    }
    public enum Commit { COMMITTED, CONFLICT, FAILED, UNOWNED }

    public interface Host {
        long now();
        /** Resolve the real uid/full component, enabled/exported permission, and task/user state. */
        Identity checked(int uid, String component);
        /** Host stays bound to this user and validated request while either app or own consent is top. */
        boolean live(Identity original);
        boolean ownsWrites();
        Layout read(int user);
        /** Compare/write only through one verified serial writer, with a still-live predicate. */
        Commit append(int user, String expectedStored, String next, BooleanSupplier stillLive);
        /** Attach checked list to the pinned live QS host, then verify the real CustomTile and user. */
        boolean reloadAndContains(Identity expected, String spec);
        boolean containsLive(Identity expected, String spec);
        void close(UUID token);
    }

    private record Pending(UUID token, Identity identity, String tileLabel, long expires, IntConsumer result) {}
    private final Host host;
    private Pending pending;

    public R1TileConsent(Host host) { this.host=Objects.requireNonNull(host); }

    /** Caller gate at actual IStatusBar ingress, before queueing. */
    public static boolean trustedSender(int binderUid) { return binderUid == 1000; }

    public Prompt begin(int externalUid, String component, CharSequence untrustedLabel,
            IntConsumer result) {
        Objects.requireNonNull(result);
        if (component == null || component.isEmpty() || spec(component) == null) {
            respond(result, BAD_COMPONENT);
            return null;
        }
        final Identity identity;
        final Layout layout;
        try {
            identity=host.checked(externalUid,component);
            if (identity == null || identity.uid()!=externalUid || identity.user()<0
                    || !component.equals(identity.component()) || !host.live(identity)) {
                respond(result, DISMISSED);
                return null;
            }
            if (!host.ownsWrites()) { respond(result,DISMISSED); return null; }
            layout=host.read(identity.user());
            List<String> items=parse(layout);
            if (items == null) { respond(result,DISMISSED); return null; }
            String key=spec(component);
            String existing=findExisting(items,key);
            if (existing!=null) {
                respond(result,host.containsLive(identity,existing) ? ALREADY_ADDED : DISMISSED);
                return null;
            }
            if (items.size()>=MAX_TILES) { respond(result,DISMISSED); return null; }
        } catch (RuntimeException denied) {
            respond(result,DISMISSED);
            return null;
        }
        String appLabel=plain(identity.appLabel());
        String tileLabel=plain(untrustedLabel);
        if (appLabel.isBlank()) { respond(result,DISMISSED); return null; }
        if (tileLabel.isBlank()) tileLabel=appLabel;
        // One host; never let a late dismiss of the replaced object consume the new request.
        endPending(DISMISSED,true);
        Pending next=new Pending(UUID.randomUUID(), identity, tileLabel, host.now()+30_000,result);
        pending=next;
        return new Prompt(next.token(),appLabel,next.tileLabel());
    }

    public boolean canShow(UUID token) {
        Pending request=pending;
        if (!matches(request,token)) return false;
        if (live(request)) return true;
        endPending(DISMISSED,true);
        return false;
    }

    public void accept(UUID token) {
        Pending request=pending;
        if (!matches(request, token)) return;
        pending=null; // Take once before validating, mutating or delivering any callback.
        int outcome=DISMISSED;
        try {
            if (live(request)) outcome=approve(request);
        } catch (RuntimeException denied) {
            outcome=DISMISSED;
        } finally {
            close(request.token());
            respond(request.result(),outcome);
        }
    }

    private int approve(Pending r) {
        final Identity identity=r.identity();
        final int user=identity.user();
        final String spec=spec(identity.component());
        Layout fresh=host.read(user);
        List<String> old=parse(fresh);
        if (old==null) return DISMISSED;
        String existing=findExisting(old,spec);
        if (existing!=null) return host.containsLive(identity,existing) ? ALREADY_ADDED : DISMISSED;
        if (old.size()>=MAX_TILES) return DISMISSED;
        // Only append; identical byte order and spelling for all prior built-ins and custom rows.
        String source=fresh.visibleSource();
        String next=source==null || source.isEmpty() ? spec : source+"|"+spec;
        if (host.append(user,fresh.stored(),next,()->live(r))!=Commit.COMMITTED) return DISMISSED;
        Layout proof=host.read(user);
        if (proof==null || !next.equals(proof.stored()) || !live(r)) return DISMISSED;
        if (!host.reloadAndContains(identity,spec) || !live(r)) return DISMISSED;
        // Reload must not conceal a different stored value; no rollback that could erase a user edit.
        Layout finalProof=host.read(user);
        return finalProof!=null && next.equals(finalProof.stored()) && live(r) ? ADDED : DISMISSED;
    }

    public void deny(UUID token) {
        if (matches(pending,token)) endPending(live(pending) ? NOT_ADDED : DISMISSED,true);
    }
    public void dismiss(UUID token) {
        if (matches(pending,token)) endPending(DISMISSED,true);
    }
    public void invalidate() { endPending(DISMISSED,true); }
    public void expire() { if (pending!=null && !live(pending)) endPending(DISMISSED,true); }
    public void cancelFromServer(String packageName) {
        Pending request=pending;
        // Stock server clears the request before sending cancel. Do not send a late terminal
        // callback for that already-retired generation.
        if (request!=null && packageName!=null
                && packageName.equals(packageOf(request.identity().component()))) {
            endPending(DISMISSED,false);
        }
    }

    private boolean live(Pending r) {
        if (r == null) return false;
        try { return host.now()<r.expires() && host.live(r.identity()); }
        catch (RuntimeException denied) { return false; }
    }
    private static boolean matches(Pending p, UUID token) {
        return token!=null && p!=null && token.equals(p.token());
    }
    private void endPending(int outcome, boolean send) {
        Pending request=pending;
        if (request==null) return;
        pending=null;
        close(request.token());
        if (send) respond(request.result(),outcome);
    }
    private void close(UUID token) {
        try { host.close(token); } catch (RuntimeException otherwiseGone) { }
    }
    private static void respond(IntConsumer result,int code) {
        try { result.accept(code); } catch (RuntimeException remoteGone) { }
    }
    static List<String> parse(Layout l) {
        if (l==null) return null;
        String raw=l.visibleSource();
        if (raw==null || raw.isEmpty()) return new ArrayList<>();
        String[] items=raw.split("\\|",-1);
        List<String> result=new ArrayList<>();
        for (String item:items) {
            if (item.isEmpty()) return null;
            result.add(item);
        }
        return result;
    }
    static String packageOf(String flattened) { return flattened.split("/",2)[0]; }
    static String spec(String component) {
        if (!component.matches("[A-Za-z0-9_$.]+/[A-Za-z0-9_$.]+")) return null;
        String pkg=packageOf(component);
        String cls=component.substring(pkg.length()+1);
        if (cls.startsWith(pkg+".")) cls=cls.substring(pkg.length());
        return "custom("+pkg+"/"+cls+")";
    }
    static String findExisting(List<String> items,String desired) {
        for (String item:items) {
            if (item.startsWith("custom(") && item.endsWith(")")
                    && desired.equals(spec(item.substring(7,item.length()-1)))) return item;
        }
        return null;
    }
    static String plain(CharSequence label) {
        if (label==null) return "";
        StringBuilder out=new StringBuilder();
        for (int i=0, n=0; i<label.length() && i<512 && n<80;) {
            int cp=Character.codePointAt(label,i);
            i+=Character.charCount(cp);
            int kind=Character.getType(cp);
            if (kind==Character.CONTROL || kind==Character.FORMAT || kind==Character.LINE_SEPARATOR
                    || kind==Character.PARAGRAPH_SEPARATOR || kind==Character.SURROGATE) continue;
            out.appendCodePoint(cp);
            n++;
        }
        return out.toString().strip();
    }
}
