package org.smartisan.r1.shellbootstrap;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.UserHandle;
import android.os.UserManager;
import java.lang.reflect.Method;
import java.util.List;

public final class TrustedShellBootstrap {
    private static final String PACKAGE = "org.smartisan.r1.shellspike";
    private static final String CLASS = "org.smartisan.r1.shellspike.LegacyShell";
    private static boolean attempted;
    private static Method config;

    public static void start(Context owner) {
        if (attempted) throw new IllegalStateException("Native shell already attempted");
        attempted = true;
        try {
            PackageManager pm = owner.getPackageManager();
            ApplicationInfo app = pm.getApplicationInfo(PACKAGE, 0);
            if (app.uid != owner.getApplicationInfo().uid
                    || pm.checkSignatures(owner.getPackageName(), PACKAGE) != PackageManager.SIGNATURE_MATCH
                    || (app.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                    || (app.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    || !"/system_ext/app/R1WmShellPayload/R1WmShellPayload.apk".equals(app.sourceDir)) {
                throw new SecurityException("Unexpected shell payload identity");
            }
            Context payload = owner.createPackageContext(PACKAGE, Context.CONTEXT_INCLUDE_CODE);
            ClassLoader loader = payload.getClassLoader();
            Class<?> bridge = Class.forName(CLASS, false, loader);
            if (bridge.getClassLoader() != loader) throw new LinkageError("Payload class collision");
            Method onConfig = bridge.getMethod("onConfigurationChanged", Configuration.class);
            Method start = bridge.getMethod("start", Context.class, Context.class, int.class,
                    List.class, boolean.class, boolean.class, boolean.class);
            int user = UserHandle.myUserId();
            // This isolated startup sample has no occlusion/animation signal; bind actual
            // keyguard callbacks before any production route is enabled.
            start.invoke(null, owner, payload, user,
                    owner.getSystemService(UserManager.class).getProfiles(user),
                    owner.getSystemService(KeyguardManager.class).isKeyguardLocked(), false, false);
            config = onConfig;
        } catch (ReflectiveOperationException | PackageManager.NameNotFoundException e) {
            throw new IllegalStateException("Native Shell startup failed; no legacy fallback", e);
        }
    }

    public static void config(Configuration configuration) {
        if (config == null) throw new IllegalStateException("No initialized native Shell");
        try { config.invoke(null, configuration); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private TrustedShellBootstrap() {}
}
