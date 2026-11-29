package com.android.systemui.statusbar;

import android.content.ComponentName;
import android.os.Binder;
import android.os.Handler;
import android.os.Process;
import android.os.RemoteException;
import android.os.UserHandle;
import com.android.internal.statusbar.IR1TileRequestHandle;
import com.android.internal.statusbar.IR1TileRemovalControl;
import com.android.internal.statusbar.IR1TileRequestHost;
import com.android.internal.statusbar.IStatusBar;
import com.android.internal.statusbar.IStatusBarService;
import java.util.Objects;

/** Paired CommandQueue ingress. No legacy code or old Binder transaction order changes. */
public final class R1TilePairedCommandQueue extends IR1TileRequestHost.Stub {
    public record Key(int user,long serial,long epoch,long id) {}
    public record Inbound(Key key,int uid,ComponentName tile,CharSequence label,
            IR1TileRequestHandle handle) {}
    public interface Sink {
        void accepted(Inbound receipt);
        void cancelled(Key expected);
    }
    public interface RemovalSink {
        void authenticatedTransport(IR1TileRemovalControl control);
    }
    private record Arm(IStatusBar existing, R1TilePairedCommandQueue endpoint) {}
    private static Arm eligibleOnMain;
    private final Handler lane;
    private final Sink sink;
    private final RemovalSink removals;
    private final R1TilePairedUiSlot<Key,Inbound> slot=new R1TilePairedUiSlot<>();
    public R1TilePairedCommandQueue(Handler lane,Sink sink){
        this(lane,sink,null);
    }
    public R1TilePairedCommandQueue(Handler lane,Sink sink,RemovalSink removals) {
        this.lane=Objects.requireNonNull(lane);this.sink=Objects.requireNonNull(sink);
        this.removals=removals;
    }
    // A real migrated owner is not supplied by this source. The production gate remains false.
    public static boolean productOptIn(){return false;}
    /** Future same-main caller must be the actually verified owner, not BaseStatusBar itself. */
    public boolean setEligibleExplicitOwner(IStatusBar actualCommandQueue) {
        if(!productOptIn()||actualCommandQueue==null||!verifiedMigrationOwner()
                ||!lane.getLooper().isCurrentThread())return false;
        eligibleOnMain=new Arm(actualCommandQueue,this);
        return true;
    }
    /** No trusted migration issuer exists on this product. Independent of product opt-in. */
    private boolean verifiedMigrationOwner(){return false;}
    public static void afterExistingBarRegistration(IStatusBarService service,IStatusBar actuallyRegistered) {
        if(!productOptIn())return; // Original inactive path does not touch sidecar, config or Binder.
        Arm a=eligibleOnMain;
        if(a!=null&&actuallyRegistered!=null&&a.endpoint().lane.getLooper().isCurrentThread()
                &&a.existing().asBinder().equals(actuallyRegistered.asBinder())) {
            a.endpoint().registerAfterExistingBar(service,actuallyRegistered);
        }
    }
    private boolean registerAfterExistingBar(IStatusBarService service,IStatusBar exactBar) {
        if(!productOptIn()||service==null||exactBar==null)return false;
        try{return service.registerR1TileRequestHost(exactBar,this);}
        catch(RemoteException | RuntimeException | LinkageError noPair){return false;}
    }
    @Override public void onRemovalControl(IR1TileRemovalControl control){
        if(Binder.getCallingUid()!=Process.SYSTEM_UID||!productOptIn()||control==null||removals==null)return;
        lane.post(()->{
            Arm exact=eligibleOnMain;
            if(exact!=null&&exact.endpoint()==this&&verifiedMigrationOwner()){
                removals.authenticatedTransport(control);
            }
        });
    }
    @Override public void request(int uid,int user,long serial,long epoch,long id,
            ComponentName tile,CharSequence label,IR1TileRequestHandle handle) {
        if(Binder.getCallingUid()!=Process.SYSTEM_UID||uid<0||UserHandle.getUserId(uid)!=user
                ||user!=UserHandle.myUserId()||serial<0||epoch<0||id<=0||tile==null||handle==null)return;
        var receipt=new Inbound(new Key(user,serial,epoch,id),uid,tile,label,handle);
        // Identity captured before post; authoritative handle also rechecks after queue.
        if(!current(receipt))return;
        lane.post(()->{
            if(!current(receipt))return;
            var prior=slot.peek();
            if(prior!=null&&!current(prior)){
                var retired=slot.cancel(prior.key());
                if(retired!=null)sink.cancelled(retired.key());
            }
            if(!slot.admit(receipt.key(),receipt)){
                finish(receipt,3); // Existing genuine prompt remains. Exact new request only.
                return;
            }
            sink.accepted(receipt);
        });
    }
    @Override public void cancel(int user,long serial,long epoch,long id) {
        if(Binder.getCallingUid()!=Process.SYSTEM_UID||user!=UserHandle.myUserId()
                ||serial<0||epoch<0||id<=0)return;
        var key=new Key(user,serial,epoch,id);
        lane.post(()->{
            var retired=slot.cancel(key);
            if(retired!=null)sink.cancelled(retired.key());
        });
    }
    public static boolean current(Inbound r){
        Key k=r.key();
        try{return r.handle().isCurrent(k.user(),k.serial(),k.epoch(),k.id());}
        catch(RemoteException | RuntimeException | LinkageError unavailable){return false;}
    }
    /** Called by the real prompt owner on its same main lane; no implicit grant. */
    public boolean complete(Inbound r,int result){
        if(r==null||slot.peek()!=r||!finish(r,result))return false;
        return slot.cancel(r.key())==r;
    }
    private static boolean finish(Inbound r,int result){
        Key k=r.key();
        try{return r.handle().finish(k.user(),k.serial(),k.epoch(),k.id(),result);}
        catch(RemoteException | RuntimeException | LinkageError unavailable){return false;}
    }
}
