package com.android.systemui.qs.external;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import static com.android.systemui.qs.external.R1TileCeStore.*;

/** Candidate worker-to-primary transport for final protected uninstall; no owner or receiver registered. */
final class R1TileServiceRemovalRoute {
    record Registration(Owner owner,long epoch,int externalUid,ComponentName tile,
            Looper originalWorker,Object life) {}
    record FinalEvent(int targetUser,int extraUser,int fullUid,int senderUid,String packageName,
            boolean fullyRemoved,boolean dataRemoved,boolean replacing,boolean archived,boolean systemUpdate) {}
    interface PrimaryAuthority {
        /** Actual protected receiver metadata, checked by the bound native lease before posting. */
        boolean admitFinalOnWorker(Registration registration,FinalEvent event);
        /** Exact still-registered CustomTile, same user/serial and real foreground/admission epoch. */
        boolean owns(Registration registration);
        /** Trusted same-user PackageManager evidence. Unknown/filtered/replacing cannot return true. */
        boolean confirmedFinallyAbsent(Registration registration);
        /** Actual host/TileLifecycleManager settlement for this same entry, no USER_CURRENT fallback. */
        void reloadedRemovedIfCurrent(Registration registration,Page written);
    }
    private final Handler main;
    private final R1TileCeStore store;
    private final PrimaryAuthority authority;
    R1TileServiceRemovalRoute(Handler main,R1TileCeStore exactSameStore,PrimaryAuthority authority){
        this.main=Objects.requireNonNull(main);store=Objects.requireNonNull(exactSameStore);
        this.authority=Objects.requireNonNull(authority);
    }
    /** Only called by the bound protected receiver. Retain no mutable Intent after posting. */
    boolean onProtectedPackageFullyRemoved(Registration r, Intent i, int receivedUser, int senderUid){
        if(r==null||r.owner()==null||r.tile()==null||r.originalWorker()==null
                ||!r.originalWorker().isCurrentThread()||r.life()==null||r.epoch()<0
                ||UserHandle.getUserId(r.externalUid())!=r.owner().user()||i==null) return false;
        var data=i.getData();
        if(data==null||!"package".equals(data.getScheme()))return false;
        var finalEvent=new FinalEvent(receivedUser,i.getIntExtra(Intent.EXTRA_USER_HANDLE,-1),
                i.getIntExtra(Intent.EXTRA_UID,-1),senderUid,data.getSchemeSpecificPart(),
                Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(i.getAction()),
                i.getBooleanExtra(Intent.EXTRA_DATA_REMOVED,false),i.getBooleanExtra(Intent.EXTRA_REPLACING,false),
                i.getBooleanExtra(Intent.EXTRA_ARCHIVAL,false),i.getBooleanExtra(Intent.EXTRA_SYSTEM_UPDATE_UNINSTALL,false));
        if(!R1TileFullyRemovedEvidence.scoped(r.owner().user(),r.externalUid(),r.tile().getPackageName(),
                finalEvent.targetUser(),finalEvent.extraUser(),finalEvent.fullUid(),finalEvent.packageName(),
                finalEvent.senderUid(),finalEvent.fullyRemoved(),finalEvent.dataRemoved(),finalEvent.replacing(),
                finalEvent.archived(),finalEvent.systemUpdate())||!authority.admitFinalOnWorker(r,finalEvent))return false;
        return main.post(()->onOwnerLane(r));
    }
    private void onOwnerLane(Registration r){
        if(!main.getLooper().isCurrentThread())return;
        BooleanSupplier current=()->authority.owns(r)&&authority.confirmedFinallyAbsent(r);
        try{
            if(!current.getAsBoolean())return;
            Page expected=store.read(r.owner());
            if(expected==null||store.removeExact(r.owner(),expected,r.tile().flattenToShortString(),current)
                    !=Outcome.SAVED||!current.getAsBoolean())return;
            var committed=store.read(r.owner());
            if(committed!=null&&committed.revision()==expected.revision()+1&&current.getAsBoolean()){
                authority.reloadedRemovedIfCurrent(r,committed);
            }
        }catch(RuntimeException | LinkageError unavailable){ /* No fallback mutation on uncertain proof. */ }
    }
}
