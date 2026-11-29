package com.android.systemui.qs.external;

import android.content.Context;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import com.android.internal.statusbar.IR1TileRemovalControl;
import com.android.internal.statusbar.IR1TileRemovalProof;
import com.android.internal.statusbar.R1TileRemovalKey;
import com.android.systemui.statusbar.R1TilePairedCommandQueue;
import java.util.Objects;

import static com.android.systemui.qs.external.R1TileServiceRemovalRoute.*;

/**
 * Same-user private bridge into the existing CE single writer; no new storage/original
 * callback, exported API, simulated package record, or migration issuer.
 */
final class R1TileCePairedRemoval implements R1TilePairedCommandQueue.RemovalSink {
    interface LocalHost {
        /** Same private authority configured for the already adopted app/host. Never infer here. */
        boolean authorizedOwner();
        /** Original worker's confirmed still-bound manager token, no current-user fallback. */
        boolean ownsOnWorker(Registration old);
        /** Primary owner's live exact CustomTile binding (user/serial/generation and manager). */
        boolean ownsOnMain(Registration old);
        /** Use the actual scoped unit; no legacy package-only lifecycle callback. */
        void reloadRemovedOnMain(Registration old,R1TileCeStore.Page written);
    }
    private final Handler primary;
    private final R1TileCeStore sameWriter;
    private final LocalHost local;
    private volatile IR1TileRemovalControl transport;
    R1TileCePairedRemoval(Handler main,R1TileCeStore actualHostStore,LocalHost owner){
        primary=Objects.requireNonNull(main);sameWriter=Objects.requireNonNull(actualHostStore);
        local=Objects.requireNonNull(owner);
    }
    @Override public void authenticatedTransport(IR1TileRemovalControl c){
        if(primary.getLooper().isCurrentThread()&&c!=null&&local.authorizedOwner()
                &&R1TilePairedCommandQueue.productOptIn())transport=c;
    }

    /** Future actual TileServices/getTileWrapper owner invokes on its worker with the genuine token. */
    AutoCloseable watch(Context context,Handler worker,Registration reg){
        IR1TileRemovalControl current=transport;
        if(current==null||reg==null||reg.owner()==null||reg.tile()==null||reg.epoch()<0
                ||!worker.getLooper().isCurrentThread()||worker.getLooper()!=reg.originalWorker()
                ||!(reg.life() instanceof IBinder token)||reg.owner().serial()<0||reg.externalUid()<0
                ||context.getUserId()!=reg.owner().user()
                ||UserHandle.myUserId()!=reg.owner().user()
                ||!local.authorizedOwner()||!local.ownsOnWorker(reg))return null;
        try {
            var proof=current.watch(reg.owner().user(),reg.owner().serial(),reg.epoch(),reg.externalUid(),
                    reg.tile(),token);
            if(proof==null)return null;
            var key=proof.key();
            if(key==null)return null; // retired while opening; no route or proven identity to retire.
            if(transport!=current||!matches(reg,key,token)||!local.ownsOnWorker(reg)) {
                proof.retire(key);return null;
            }
            var w=new Watch(reg,current,proof,key);
            var route=new R1TileServiceRemovalRoute(primary,sameWriter,w);
            w.receiver=new R1TileScopedFullyRemovedReceiver(context,worker,route,reg,w::workerLive);
            if(!w.receiver.register()){ w.close();return null; }
            return w;
        }catch(RemoteException | RuntimeException | LinkageError denied){ return null; }
    }
    private static boolean matches(Registration r,R1TileRemovalKey k,IBinder token){
        return k.user==r.owner().user()&&k.serial==r.owner().serial()
                &&k.managerGeneration==r.epoch()&&k.watchId>0&&k.ownerEpoch>=0&&k.appUid==r.externalUid()
                &&r.tile().equals(k.component)&&token.equals(k.managerToken);
    }
    private final class Watch implements PrimaryAuthority,AutoCloseable {
        private final Registration original;
        private final IR1TileRemovalControl peer;
        private final IR1TileRemovalProof proof;
        private final R1TileRemovalKey key;
        private R1TileScopedFullyRemovedReceiver receiver;
        private volatile boolean closed;
        Watch(Registration r,IR1TileRemovalControl p,IR1TileRemovalProof nativeProof,R1TileRemovalKey k){
            original=r;peer=p;proof=nativeProof;key=k;
        }
        boolean workerLive(){
            return !closed&&transport==peer&&original.originalWorker().isCurrentThread()
                    &&local.authorizedOwner()&&local.ownsOnWorker(original);
        }
        @Override public boolean admitFinalOnWorker(Registration r,FinalEvent e){
            if(r!=original||!workerLive())return false;
            try{return proof.noteProtectedFinal(key,e.packageName(),e.targetUser(),e.extraUser(),e.fullUid(),
                    e.senderUid(),e.fullyRemoved(),e.dataRemoved(),e.replacing(),e.archived(),e.systemUpdate())
                    &&workerLive();}
            catch(RemoteException | RuntimeException | LinkageError denied){return false;}
        }
        @Override public boolean owns(Registration r){
            return r==original&&!closed&&transport==peer&&primary.getLooper().isCurrentThread()
                    &&local.authorizedOwner()&&local.ownsOnMain(r);
        }
        @Override public boolean confirmedFinallyAbsent(Registration r){
            if(!owns(r))return false;
            try{return proof.mayCommit(key)&&owns(r);}
            catch(RemoteException | RuntimeException | LinkageError denied){return false;}
        }
        @Override public void reloadedRemovedIfCurrent(Registration r,R1TileCeStore.Page written){
            if(!owns(r)||written==null||!original.owner().equals(written.owner()))return;
            try{
                if(proof.finishReadBack(key,written.revision())&&owns(r)){
                    local.reloadRemovedOnMain(r,written);
                }
            }catch(RemoteException | RuntimeException | LinkageError denied){/* No native completion claim. */}
        }
        @Override public void close(){
            if(closed||!original.originalWorker().isCurrentThread())return;
            closed=true;
            if(receiver!=null)receiver.close();
            try{proof.retire(key);}catch(RemoteException | RuntimeException | LinkageError ignored){}
        }
    }
}
