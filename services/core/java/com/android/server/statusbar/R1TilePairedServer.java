package com.android.server.statusbar;

import android.content.ComponentName;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import com.android.internal.statusbar.IAddTileResultCallback;
import com.android.internal.statusbar.IR1TileRequestHandle;
import com.android.internal.statusbar.IR1TileRequestHost;
import com.android.server.am.R1TileForegroundEpoch;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** A15 paired adapter, under existing StatusBarManagerService dispatch/permission checks. */
public final class R1TilePairedServer {
    private final Handler lane;
    private final R1TileForegroundEpoch owners=R1TileForegroundEpoch.system();
    private final R1TileRequestLedger ledger=new R1TileRequestLedger(owners);
    private volatile Peer peer;
    private R1TileTrustedRemovalServer removal;
    private record Peer(IBinder oldBar,IR1TileRequestHost host,R1TileRequestLedger.Bar registration,
            IBinder.DeathRecipient death) {}

    public static boolean productOptIn(){return R1TileForegroundEpoch.productOptIn();}
    public R1TilePairedServer(Handler lane){this.lane=Objects.requireNonNull(lane);}

    /** Called by the mBar registration owner, with STATUS_BAR_SERVICE already enforced. */
    public synchronized boolean bind(IBinder verifiedBar,int uid,IR1TileRequestHost host){
        if(!productOptIn()||verifiedBar==null||uid<0||host==null)return false;
        // Replace before issuing across the transport; a late death callback can only retire its bar.
        var registration=new R1TileRequestLedger.Bar(uid,host.asBinder());
        var death=(IBinder.DeathRecipient)()->drop(registration);
        try{host.asBinder().linkToDeath(death,0);}catch(RemoteException | RuntimeException unavailable){return false;}
        reset();
        Peer chosen=new Peer(verifiedBar,host,registration,death);
        peer=chosen;
        ledger.replace(registration);
        if(R1TileTrustedRemovalServer.productOptIn())lane.post(()->startRemovals(chosen));
        return true;
    }
    private void startRemovals(Peer expected){
        var endpoint=R1TileTrustedRemovalServer.newLocal(owners,expected.registration().uid(),()->peer==expected);
        if(endpoint==null)return;
        synchronized(this){
            if(peer!=expected){endpoint.shutdown();return;}
            removal=endpoint;
        }
        try{expected.host().onRemovalControl(endpoint);}
        catch(RemoteException | RuntimeException lost){ endpoint.shutdown(); }
    }
    private synchronized void drop(R1TileRequestLedger.Bar r){
        if(peer!=null&&peer.registration()==r)reset();
    }
    public synchronized void reset(){
        Peer p=peer;
        peer=null;
        var r=removal;
        removal=null;
        if(r!=null)r.shutdown();
        for(var old:ledger.replace(null)) {
            // An old registration can finish only that exact old app callback, never a
            // global package slot. Defer transport onto the handler after releasing locks.
            if(old.completion() instanceof IAddTileResultCallback cb) lane.post(()->complete(cb,0));
        }
        if(p!=null){
            try{p.host().asBinder().unlinkToDeath(p.death(),0);}catch(RuntimeException ignored){}
        }
    }

    /** Only called after native full-UID, current user, tile service, foreground + policy checks. */
    public boolean offer(IBinder currentBar,int uid,int user,ComponentName tile,CharSequence label,
            IAddTileResultCallback appResult,BooleanSupplier policyAllows,IntConsumer recordNativeResult) {
        Peer p=peer;
        if(!productOptIn()||p==null||!p.oldBar().equals(currentBar))return false; // Unarmed: exact old code owns request.
        if(appResult==null||tile==null||UserHandle.getUserId(p.registration().uid())!=user
                ||!policyAllows.getAsBoolean()){complete(appResult,0);return true;}
        var o=owners.snapshot();
        if(o==null||o.user()!=user){complete(appResult,0);return true;}
        var e=ledger.offer(o,p.registration(),uid,tile.flattenToShortString(),appResult);
        if(e==null){complete(appResult,0);return true;}
        var k=e.key();
        var handle=new IR1TileRequestHandle.Stub(){
            @Override public boolean isCurrent(int u,long serial,long epoch,long id){
                return ledger.isCurrent(e,Binder.getCallingUid(),key(u,serial,epoch,id));
            }
            @Override public boolean finish(int u,long serial,long epoch,long id,int result){
                var terminal=ledger.finish(e,Binder.getCallingUid(),key(u,serial,epoch,id),result);
                if(terminal==null)return false;
                // Same as native dismissal translation, but this callback is exact per request,
                // never goes through the old package map/proxy and never under a ledger lock.
                if(!lane.post(()->{
                    recordNativeResult.accept(terminal.result());
                    complete(appResult,terminal.result()==3 ? 0 : terminal.result());
                })) return false;
                return true;
            }
        };
        boolean enqueued=lane.post(()->{
            try{
                if(!ledger.isCurrent(e,p.registration().uid(),k)){cancelExact(p,e,appResult);return;}
                p.host().request(uid,user,o.serial(),o.generation(),k.id(),tile,label,handle);
            }catch(RemoteException | RuntimeException unavailable){
                if(ledger.cancel(e))complete(appResult,0);
            }
        });
        if(!enqueued||!lane.postDelayed(()->cancelExact(p,e,appResult),30_000)){
            cancelExact(p,e,appResult);
        }
        return true;
    }
    private void cancelExact(Peer p,R1TileRequestLedger.Entry e,IAddTileResultCallback appResult){
        if(!ledger.cancel(e))return;
        var k=e.key();var o=k.owner();
        try{p.host().cancel(o.user(),o.serial(),o.generation(),k.id());}
        catch(RemoteException | RuntimeException ignored){}
        complete(appResult,0);
    }
    private static R1TileRequestLedger.Key key(int user,long serial,long epoch,long id){
        return new R1TileRequestLedger.Key(new R1TileForegroundEpoch.Owner(user,serial,epoch),id);
    }
    private static void complete(IAddTileResultCallback cb,int result){
        if(cb==null)return;
        try{cb.onTileRequest(result);}catch(RemoteException | RuntimeException ignored){}
    }
}
