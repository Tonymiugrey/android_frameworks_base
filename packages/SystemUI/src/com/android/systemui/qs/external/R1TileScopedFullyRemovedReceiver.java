package com.android.systemui.qs.external;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.PatternMatcher;
import android.os.UserHandle;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Optional future binding for one already verified manager/registration; never installed here. */
final class R1TileScopedFullyRemovedReceiver extends BroadcastReceiver implements AutoCloseable {
    private final Context context;
    private final Handler worker;
    private final R1TileServiceRemovalRoute lane;
    private final R1TileServiceRemovalRoute.Registration registration;
    private final BooleanSupplier ownsOriginalManager;
    private boolean registered;

    R1TileScopedFullyRemovedReceiver(Context c,Handler worker,R1TileServiceRemovalRoute route,
            R1TileServiceRemovalRoute.Registration r,BooleanSupplier ownsOriginalManager) {
        this.context=Objects.requireNonNull(c);this.worker=Objects.requireNonNull(worker);
        this.lane=Objects.requireNonNull(route);this.registration=Objects.requireNonNull(r);
        this.ownsOriginalManager=Objects.requireNonNull(ownsOriginalManager);
    }
    /** Invoke on the captured real TileServiceManager worker after installed identity was proven. */
    boolean register(){
        if(registered||!worker.getLooper().isCurrentThread())return false;
        try{
            if(registration.originalWorker()!=worker.getLooper()||registration.owner()==null
                    ||registration.tile()==null||registration.life()==null||registration.epoch()<0
                    ||registration.owner().serial()<0||registration.externalUid()<0
                    ||UserHandle.getUserId(registration.externalUid())!=registration.owner().user()
                    ||context.getUserId()!=registration.owner().user()
                    ||UserHandle.myUserId()!=registration.owner().user()
                    ||!ownsOriginalManager.getAsBoolean())return false;
            var f=new IntentFilter(Intent.ACTION_PACKAGE_FULLY_REMOVED);
            f.addDataScheme("package");
            f.addDataSchemeSpecificPart(registration.tile().getPackageName(),PatternMatcher.PATTERN_LITERAL);
            context.registerReceiverAsUser(this,UserHandle.of(registration.owner().user()),
                    f,null,worker,Context.RECEIVER_NOT_EXPORTED);
            registered=true;
            return true;
        }catch(RuntimeException | LinkageError denied){return false;}
    }
    @Override public void onReceive(Context ignored,Intent intent){
        if(!registered||!worker.getLooper().isCurrentThread())return;
        try{
            if(ownsOriginalManager.getAsBoolean()){
                // Receiver user reflects actual broadcast target, not sender's logged-in user.
                // A normal PMS broadcast may not share sender identity; absence of that optional
                // field always requires the independent owner-lane PM witness.
                lane.onProtectedPackageFullyRemoved(registration,intent,getSendingUserId(),getSentFromUid());
            }
        }catch(RuntimeException | LinkageError denied){/* No accepted evidence. */}
    }
    @Override public void close(){
        if(!worker.getLooper().isCurrentThread()||!registered)return;
        registered=false;
        try{context.unregisterReceiver(this);}catch(RuntimeException | LinkageError ignored){}
    }
}
