package com.android.server.statusbar;

import android.content.ComponentName;
import android.os.Binder;
import android.os.IBinder;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import com.android.internal.statusbar.IR1TileRemovalControl;
import com.android.internal.statusbar.IR1TileRemovalProof;
import com.android.internal.statusbar.R1TileRemovalKey;
import com.android.server.am.R1TileForegroundEpoch;
import com.android.server.am.R1TileForegroundEpoch.Owner;
import java.util.HashMap;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

/** Native server witness: private, subordinate to the already authenticated exact bar pair. */
final class R1TileTrustedRemovalServer extends IR1TileRemovalControl.Stub {
    private static final int LIMIT=64;
    private final R1TileForegroundEpoch owners;
    private final int barUid;
    private final BooleanSupplier stillThisBar;
    private final R1TileLocalPackageAbsence pms;
    private final HashMap<IBinder,Lease> live=new HashMap<>();
    private static final class Ids {
        static final AtomicLong next=new AtomicLong();
        static long allocate(){
            long result=next.updateAndGet(x->x==Long.MAX_VALUE?x:x+1);
            return result<Long.MAX_VALUE?result:-1;
        }
    }
    private boolean closed;
    private record Scope(Owner owner,long watch,long managerGen,int uid,ComponentName tile,IBinder token) {
        R1TileRemovalKey outbound(){
            var o=new R1TileRemovalKey();
            o.user=owner.user();o.serial=owner.serial();o.ownerEpoch=owner.generation();o.watchId=watch;
            o.managerGeneration=managerGen;o.appUid=uid;o.component=tile;o.managerToken=token;
            return o;
        }
        boolean matches(R1TileRemovalKey k){
            return k!=null&&k.user==owner.user()&&k.serial==owner.serial()
                    &&k.ownerEpoch==owner.generation()&&k.watchId==watch&&k.managerGeneration==managerGen
                    &&k.appUid==uid&&tile.equals(k.component)&&token.equals(k.managerToken);
        }
    }
    private static final class Lease {
        final Scope scope;
        final R1TileLocalPackageAbsence.Installed installed;
        long permitUntil;
        Lease(Scope s,R1TileLocalPackageAbsence.Installed i){scope=s;installed=i;}
    }
    /** Independent of the primary feature flag: migration is absent and no live removal is enabled. */
    static boolean productOptIn(){return false;}
    static R1TileTrustedRemovalServer newLocal(R1TileForegroundEpoch owner,int uid,BooleanSupplier stillThisBar){
        if(!productOptIn()||Process.myUid()!=Process.SYSTEM_UID)return null;
        var pm=R1TileLocalPackageAbsence.nativeServices();
        return pm==null?null:new R1TileTrustedRemovalServer(owner,uid,stillThisBar,pm);
    }
    private R1TileTrustedRemovalServer(R1TileForegroundEpoch o,int uid,
            BooleanSupplier same,R1TileLocalPackageAbsence p){
        owners=Objects.requireNonNull(o);barUid=uid;stillThisBar=Objects.requireNonNull(same);pms=p;
    }
    private boolean caller(){
        return productOptIn()&&Process.myUid()==Process.SYSTEM_UID
                &&Binder.getCallingUid()==barUid&&stillThisBar.getAsBoolean();
    }
    @Override public IR1TileRemovalProof watch(int user,long serial,long managerGen,int uid,
            ComponentName tile,IBinder managerToken){
        if(!caller()||user<0||serial<0||managerGen<0||uid<0||tile==null||managerToken==null
                ||UserHandle.getUserId(barUid)!=user||UserHandle.getUserId(uid)!=user)return null;
        Owner owner=owners.snapshot();
        if(owner==null||owner.user()!=user||owner.serial()!=serial)return null;
        var installed=pms.installedForBoundBar(barUid,user,uid,tile);
        if(installed==null)return null;
        Lease l=owners.ifCurrent(owner,()->add(owner,managerGen,uid,tile,managerToken,installed),null);
        return l==null?null:new Proof(l);
    }
    private synchronized Lease add(Owner owner,long managerGen,int uid,ComponentName tile,
            IBinder token,R1TileLocalPackageAbsence.Installed installed){
        if(closed||!stillThisBar.getAsBoolean())return null;
        live.values().removeIf(l->!l.scope.owner().equals(owner));
        if(live.containsKey(token)||live.size()>=LIMIT)return null;
        long watchId=Ids.allocate(); // No reuse across bar/process peers within this server process.
        if(watchId<0)return null;
        var l=new Lease(new Scope(owner,watchId,managerGen,uid,tile,token),installed);
        live.put(token,l);return l;
    }
    private synchronized boolean here(Lease l){
        return !closed&&stillThisBar.getAsBoolean()&&live.get(l.scope.token())==l;
    }
    private synchronized boolean permit(Lease l,boolean take){
        if(!here(l)||l.permitUntil<=SystemClock.elapsedRealtime())return false;
        if(take)live.remove(l.scope.token());
        return true;
    }
    private synchronized boolean issue(Lease l){
        if(!here(l)||l.permitUntil!=0)return false;
        l.permitUntil=SystemClock.elapsedRealtime()+15_000;return true;
    }
    private synchronized void forget(Lease l){
        if(here(l))live.remove(l.scope.token());
    }
    synchronized void shutdown(){closed=true;live.clear();}

    private final class Proof extends IR1TileRemovalProof.Stub {
        private final Lease l;
        private Proof(Lease l){this.l=l;}
        @Override public R1TileRemovalKey key(){
            if(!caller())return null;
            return owners.ifCurrent(l.scope.owner(),()->here(l)?l.scope.outbound():null,null);
        }
        @Override public boolean noteProtectedFinal(R1TileRemovalKey k,String pkg,int user,
                int extraUser,int uid,int sender,boolean fully,boolean data,boolean replacing,
                boolean archived,boolean systemUpdate){
            if(!caller()||!l.scope.matches(k)||!l.scope.tile().getPackageName().equals(pkg)
                    ||user!=l.scope.owner().user()||extraUser!=user||uid!=l.scope.uid()
                    ||(sender!=-1&&sender!=Process.SYSTEM_UID)||!fully||!data||replacing||archived
                    ||systemUpdate||!absenceStillCurrent())return false;
            return owners.ifCurrent(l.scope.owner(),()->issue(l),false);
        }
        @Override public boolean mayCommit(R1TileRemovalKey k){
            if(!caller()||!l.scope.matches(k)||!absenceStillCurrent())return false;
            return owners.ifCurrent(l.scope.owner(),()->permit(l,false),false);
        }
        @Override public boolean finishReadBack(R1TileRemovalKey k,long revision){
            if(revision<=0||!caller()||!l.scope.matches(k)||!absenceStillCurrent())return false;
            return owners.ifCurrent(l.scope.owner(),()->permit(l,true),false);
        }
        @Override public void retire(R1TileRemovalKey k){
            if(caller()&&l.scope.matches(k))forget(l); // only that original lease, even after user switch
        }
        private boolean absenceStillCurrent(){
            if(!owners.ifCurrent(l.scope.owner(),()->here(l),false))return false;
            return pms.finallyAbsentForBoundBar(barUid,l.installed,l.scope.owner().user(),l.scope.uid(),l.scope.tile());
        }
    }
}
