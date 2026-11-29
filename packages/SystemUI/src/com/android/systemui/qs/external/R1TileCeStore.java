package com.android.systemui.qs.external;

import java.io.IOException;
import java.util.List;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;

/** The editor and the native add request share this owner, never the legacy Settings key. */
public final class R1TileCeStore {
    public record Owner(int user, long serial) {}
    public enum Origin { IN_PLACE_QUIESCENT, CLEAN_NO_RESTORE }
    public record Source(Owner owner, long generation, Origin origin) {}
    public record Legacy(String primary, String additional) {}
    public record Page(Owner owner, long revision, Origin origin, Legacy legacy, String layout) {}
    public enum Outcome { SAVED, EXISTS, REFUSED, CONFLICT, INVALID, IO_FAILED }
    public enum Presence { VALID, MISSING, UNAVAILABLE }
    public record Inspection(Presence state, Page page) {}
    public interface Disk {
        /** null means known absent. IO/corrupt state throws. */
        Page read(Owner o) throws IOException;
        void write(Page p, BooleanSupplier live) throws IOException;
    }
    public interface Authority {
        boolean editable(Owner o);
        /** Must establish genuine current in-place/quiescent or clean/no restore authority. */
        boolean seedAllowed(Source s);
        Legacy readLegacy(Source s) throws IOException;
    }
    private final Thread main=Thread.currentThread();
    private final Disk disk;
    private final Authority authority;
    private Source attempt;
    private boolean busy;

    public R1TileCeStore(Disk disk, Authority authority) {
        this.disk=Objects.requireNonNull(disk);
        this.authority=Objects.requireNonNull(authority);
    }
    public Inspection inspect(Owner o) {
        if (!idleOnLane()||!live(o)) return new Inspection(Presence.UNAVAILABLE,null);
        busy=true;
        try {
            Page p=load(o);
            if(!live(o)) return new Inspection(Presence.UNAVAILABLE,null);
            return new Inspection(p==null?Presence.MISSING:Presence.VALID,p);
        } catch(IOException | RuntimeException | LinkageError refused) { return new Inspection(Presence.UNAVAILABLE,null); }
        finally { busy=false; }
    }
    public Page read(Owner o) {
        if (!idleOnLane()||!live(o)) return null;
        busy=true;
        try { Page p=load(o); return live(o)?p:null; }
        catch(IOException | RuntimeException | LinkageError denied) { return null; }
        finally { busy=false; }
    }
    public Outcome seed(Source source,String defaults) {
        if (!idleOnLane()||!seedLive(source)) return Outcome.REFUSED;
        if (!valid(defaults)||size(defaults)>20) return Outcome.INVALID;
        busy=true;
        try {
            Owner o=source.owner();
            if(load(o)!=null) return Outcome.EXISTS;
            if(attempt!=null&&attempt.owner().equals(o)&&attempt.generation()==source.generation()) return Outcome.REFUSED;
            attempt=source;
            if(!seedLive(source)) return Outcome.REFUSED;
            Legacy raw=source.origin()==Origin.CLEAN_NO_RESTORE ? new Legacy(null,null) : authority.readLegacy(source);
            if(raw==null||!validNullable(raw.primary())||!validNullable(raw.additional())) return Outcome.INVALID;
            String value=raw.primary()==null||raw.primary().isEmpty()?defaults:raw.primary();
            return save(new Page(o,1,source.origin(),raw,value),()->seedLive(source));
        } catch(IOException | RuntimeException | LinkageError denied) { return Outcome.IO_FAILED; }
        finally { busy=false; }
    }
    public Outcome add(Owner o, Page expected, String spec, BooleanSupplier consentLive) {
        if(spec==null||!spec.startsWith("custom(")||!spec.endsWith(")")
                ||!spec.equals(R1TileConsent.spec(spec.substring(7,spec.length()-1)))) return Outcome.INVALID;
        return mutate(o,expected,consentLive,old->{
            List<String> existing=split(old);
            if(existing.size()>=20||R1TileConsent.findExisting(existing,spec)!=null) return null;
            return old.isEmpty()?spec:old+"|"+spec;
        });
    }
    /** Remove the one exact, proven component through the very same revision/write lane. */
    public Outcome removeExact(Owner o,Page expected,String component,BooleanSupplier stillRemoved) {
        String spec=component==null?null:R1TileConsent.spec(component);
        if(spec==null)return Outcome.INVALID;
        return mutate(o,expected,stillRemoved,layout->{
            var remaining=new ArrayList<String>();
            int removed=0;
            for(String item:split(layout)){
                if(item.startsWith("custom(")&&item.endsWith(")")
                        &&spec.equals(R1TileConsent.spec(item.substring(7,item.length()-1)))) removed++;
                else remaining.add(item);
            }
            // No guessed duplicate cleanup or success when the original scope isn't present.
            return removed==1?String.join("|",remaining):null;
        });
    }
    public Outcome edit(Owner o, Page expected,List<String> slots,BooleanSupplier editorLive) {
        if(slots==null||slots.size()>20) return Outcome.INVALID;
        HashSet<String> unique=new HashSet<>();
        for(String s:slots) {
            if(s==null||s.isBlank()||s.contains("|")) return Outcome.INVALID;
            String canonical=s.startsWith("custom(")&&s.endsWith(")")
                    ?R1TileConsent.spec(s.substring(7,s.length()-1)):s;
            if(canonical==null||!unique.add(canonical)) return Outcome.INVALID;
        }
        String next=String.join("|",slots);
        return mutate(o,expected,editorLive,unused->next);
    }
    private Outcome mutate(Owner o,Page expected,BooleanSupplier scope,UnaryOperator<String> change) {
        if(!idleOnLane()||!live(o)||scope==null) return Outcome.REFUSED;
        busy=true;
        try {
            BooleanSupplier allowed=()->live(o)&&scope.getAsBoolean();
            if(!allowed.getAsBoolean()) return Outcome.REFUSED;
            Page old=load(o);
            if(old==null||!old.equals(expected)) return Outcome.CONFLICT;
            String text=change.apply(old.layout());
            if(!valid(text)||old.revision()==Long.MAX_VALUE) return Outcome.INVALID;
            return save(new Page(o,old.revision()+1,old.origin(),old.legacy(),text),allowed);
        } catch(IOException | RuntimeException | LinkageError denied) {return Outcome.IO_FAILED;}
        finally { busy=false; }
    }
    private Outcome save(Page p,BooleanSupplier scope) throws IOException {
        if(!scope.getAsBoolean()) return Outcome.REFUSED;
        disk.write(p,scope);
        if(!scope.getAsBoolean()) return Outcome.REFUSED;
        return p.equals(load(p.owner()))&&scope.getAsBoolean()?Outcome.SAVED:Outcome.IO_FAILED;
    }
    private Page load(Owner o)throws IOException {
        Page p=disk.read(o);
        if(p!=null&&(!o.equals(p.owner())||!validPage(p))) throw new IOException("invalid/foreign page");
        return p;
    }
    static boolean validPage(Page p) {
        return p!=null&&p.owner()!=null&&p.owner().user()>=0&&p.owner().serial()>=0&&p.revision()>0
                &&p.origin()!=null&&p.legacy()!=null&&valid(p.layout())
                &&validNullable(p.legacy().primary())&&validNullable(p.legacy().additional())
                &&(p.origin()!=Origin.CLEAN_NO_RESTORE||p.legacy().equals(new Legacy(null,null)));
    }
    private boolean idleOnLane(){return Thread.currentThread()==main&&!busy;}
    private boolean live(Owner o){
        try{return o!=null&&o.user()>=0&&o.serial()>=0&&authority.editable(o);}
        catch(RuntimeException | LinkageError denied){return false;}
    }
    private boolean seedLive(Source s) {
        try{return s!=null&&s.origin()!=null&&s.generation()>=0&&live(s.owner())&&authority.seedAllowed(s);}
        catch(RuntimeException | LinkageError denied){return false;}
    }
    private static boolean validNullable(String s){return s==null||valid(s);}
    private static int size(String s){return split(s).size();}
    private static List<String> split(String s){return s.isEmpty()?List.of():List.of(s.split("\\|",-1));}
    private static boolean valid(String s){
        return s!=null&&s.length()<=16384&&s.codePoints().noneMatch(c->Character.isISOControl(c)
                ||Character.getType(c)==Character.SURROGATE)&&split(s).stream().noneMatch(String::isBlank);
    }
}
