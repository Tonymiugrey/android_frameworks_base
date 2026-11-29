package com.android.server.statusbar;

import com.android.server.am.R1TileForegroundEpoch;
import com.android.server.am.R1TileForegroundEpoch.Owner;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;

/** Local server ledger. No callback, Binder or application I/O takes place under either lock. */
public final class R1TileRequestLedger {
    public record Key(Owner owner,long id) {}
    public record Bar(int uid,Object registration) {}
    public record Entry(Key key,Bar bar,int externalUid,String component,Object completion) {}
    public record Finished(Entry entry,int result) {}

    private final R1TileForegroundEpoch owners;
    private Bar liveBar;
    private long next;
    private final Map<Long,Entry> records=new HashMap<>();
    public R1TileRequestLedger(R1TileForegroundEpoch owners){this.owners=Objects.requireNonNull(owners);}

    public synchronized List<Entry> replace(Bar b){
        if(liveBar==b)return List.of();
        liveBar=b;
        var retired=List.copyOf(records.values());
        records.clear();
        return retired;
    }
    /** Fresh bar/process epochs do not reuse request ids within the same system_server. */
    public Entry offer(Owner o,Bar b,int uid,String component) {
        return offer(o,b,uid,component,null);
    }
    public Entry offer(Owner o,Bar b,int uid,String component,Object completion) {
        if(o==null||o.user()<0||o.serial()<0||o.generation()<0||uid<0||uid/100_000!=o.user()
                ||component==null||component.indexOf('/')<=0)return null;
        return owners.ifCurrent(o,()->offerLocked(o,b,uid,component,completion),null);
    }
    private synchronized Entry offerLocked(Owner o,Bar b,int uid,String comp,Object completion){
        if(b==null||liveBar!=b||next==Long.MAX_VALUE||records.size()>=64)return null;
        String p=pkg(comp);
        for(Entry prior:records.values()){
            if(prior.key().owner().equals(o)&&p.equals(pkg(prior.component())))return null;
        }
        var out=new Entry(new Key(o,++next),b,uid,comp,completion);
        records.put(out.key().id(),out);return out;
    }
    public boolean isCurrent(Entry e,int currentUid,Key echoed){
        if(e==null||echoed==null||currentUid!=e.bar().uid()||!echoed.equals(e.key()))return false;
        return owners.ifCurrent(echoed.owner(),()->contains(e),false);
    }
    public Finished finish(Entry e,int currentUid,Key echoed,int result) {
        if(e==null||echoed==null||currentUid!=e.bar().uid()||!echoed.equals(e.key()))return null;
        // Do not approve ADDED without a real CE commit authority. Prototype permits safe negatives.
        if(result!=0&&result!=3)return null;
        return owners.ifCurrent(echoed.owner(),()->take(e)?new Finished(e,result):null,null);
    }
    /** Server-owned abort, e.g. timeout: exact entry can never cancel a successor. */
    public boolean cancel(Entry e){return e!=null&&take(e);}
    /** Package-only old API is deliberately not allowed into the paired ledger. */
    public boolean cancelLegacyPackage(String packageName){return false;}
    private synchronized boolean contains(Entry e){
        return liveBar==e.bar()&&records.get(e.key().id())==e;
    }
    private synchronized boolean take(Entry e){
        if(!contains(e))return false;
        records.remove(e.key().id());return true;
    }
    private static String pkg(String c){return c.substring(0,c.indexOf('/'));}
}
