package com.android.server.statusbar;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManagerInternal;
import android.os.Binder;
import android.os.Process;
import android.os.UserHandle;
import android.service.quicksettings.TileService;
import com.android.server.LocalManagerRegistry;
import com.android.server.LocalServices;
import com.android.server.pm.PackageManagerLocal;
import com.android.server.pm.pkg.PackageState;
import java.util.Objects;

/**
 * Real A15 PMS witness, local system_server only. No Binder endpoint, migration issuer,
 * manifest grant, caller identity clearing, CE write or production registration.
 */
final class R1TileLocalPackageAbsence {
    private record Stamp(int appId,long firstInstall,long update) {}
    static final class Installed {
        private final R1TileLocalPackageAbsence issuer;
        private final int user,uid;
        private final ComponentName component;
        private final Stamp capture;
        private Installed(R1TileLocalPackageAbsence issuer,int user,int uid,ComponentName component,Stamp capture){
            this.issuer=issuer;this.user=user;this.uid=uid;this.component=component;this.capture=capture;
        }
    }
    private final PackageManagerLocal snapshots;
    private final PackageManagerInternal scanner;
    private R1TileLocalPackageAbsence(PackageManagerLocal p, PackageManagerInternal s){
        snapshots=Objects.requireNonNull(p);scanner=Objects.requireNonNull(s);
    }
    static R1TileLocalPackageAbsence nativeServices(){
        if(!systemLane())return null;
        try {
            var p=LocalManagerRegistry.getManager(PackageManagerLocal.class);
            var s=LocalServices.getService(PackageManagerInternal.class);
            return p==null||s==null?null:new R1TileLocalPackageAbsence(p,s);
        }catch(RuntimeException | LinkageError unavailable){return null;}
    }
    /** Existing process-local invocation, and the separately authenticated bound-bar role. */
    Installed installed(int user,int uid,ComponentName cmp){
        return systemLane()?readInstalled(user,uid,cmp):null;
    }
    Installed installedForBoundBar(int barUid,int user,int uid,ComponentName cmp){
        return scopedCaller(barUid)?readInstalled(user,uid,cmp):null;
    }
    private Installed readInstalled(int user,int uid,ComponentName cmp){
        if(user<0||uid<0||UserHandle.getUserId(uid)!=user||cmp==null)return null;
        try{
            String pkg=cmp.getPackageName();
            Stamp before=installedStamp(pkg,user,uid);
            if(before==null)return null;
            // Query declaration, not an explicit ResolveService that could skip the intent filter.
            var hits=scanner.queryIntentServices(new Intent(TileService.ACTION_QS_TILE).setPackage(pkg),
                    0L,Process.SYSTEM_UID,user);
            if(hits==null||hits.stream().noneMatch(x->x!=null&&x.serviceInfo!=null
                    &&pkg.equals(x.serviceInfo.packageName)&&cmp.getClassName().equals(x.serviceInfo.name)
                    &&x.serviceInfo.enabled&&x.serviceInfo.exported&&x.serviceInfo.applicationInfo!=null
                    &&x.serviceInfo.applicationInfo.enabled&&x.serviceInfo.applicationInfo.uid==uid
                    &&Manifest.permission.BIND_QUICK_SETTINGS_TILE.equals(x.serviceInfo.permission)))return null;
            Stamp after=installedStamp(pkg,user,uid);
            return before.equals(after)?new Installed(this,user,uid,cmp,before):null;
        }catch(RuntimeException | LinkageError uncertain){return null;}
    }
    /** Requires the private installed receipt and a separately verified exact removal event. */
    boolean finallyAbsent(Installed prior,int eventUser,int eventUid,ComponentName expected){
        return systemLane()&&readAbsent(prior,eventUser,eventUid,expected);
    }
    boolean finallyAbsentForBoundBar(int barUid,Installed prior,int eventUser,int eventUid,ComponentName expected){
        return scopedCaller(barUid)&&readAbsent(prior,eventUser,eventUid,expected);
    }
    private boolean readAbsent(Installed prior,int eventUser,int eventUid,ComponentName expected){
        if(prior==null||prior.issuer!=this||prior.capture==null||prior.user!=eventUser||prior.uid!=eventUid
                ||!prior.component.equals(expected))return false;
        try(PackageManagerLocal.UnfilteredSnapshot read=snapshots.withUnfilteredSnapshot()){
            PackageState p=read.getPackageStates().get(expected.getPackageName());
            if(p==null)return true; // Genuine unfiltered PMS no-record, not app visibility.
            var user=p.getUserStateOrDefault(eventUser);
            // A current install, even a different UID/version, or an archive retains the tile.
            return !user.isInstalled()&&user.getArchiveState()==null;
        }catch(RuntimeException | LinkageError unavailable){return false;}
    }
    private Stamp installedStamp(String pkg,int userId,int uid){
        try(PackageManagerLocal.UnfilteredSnapshot s=snapshots.withUnfilteredSnapshot()){
            var p=s.getPackageStates().get(pkg);
            if(p==null||UserHandle.getUid(userId,p.getAppId())!=uid)return null;
            var user=p.getUserStateOrDefault(userId);
            if(!user.isInstalled()||user.getArchiveState()!=null)return null;
            return new Stamp(p.getAppId(),user.getFirstInstallTimeMillis(),p.getLastUpdateTime());
        }
    }
    private static boolean scopedCaller(int barUid){
        return barUid>=0&&Process.myUid()==Process.SYSTEM_UID&&Binder.getCallingUid()==barUid;
    }
    private static boolean systemLane(){
        return Process.myUid()==Process.SYSTEM_UID&&Binder.getCallingUid()==Process.SYSTEM_UID;
    }
}
