package org.smartisan.r1.shellspike;

import android.content.Context;
import com.android.wm.shell.dagger.WMComponent;
import dagger.BindsInstance;
import dagger.Component;
import dagger.Module;
import dagger.Provides;
import android.app.ActivityTaskManager;
import android.app.KeyguardManager;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.hardware.input.InputManager;
import android.os.ServiceManager;
import android.os.UserManager;
import android.view.IWindowManager;
import android.view.WindowManager;
import android.view.WindowManagerGlobal;
import android.view.accessibility.AccessibilityManager;
import com.android.internal.jank.InteractionJankMonitor;
import com.android.internal.logging.UiEventLogger;
import com.android.internal.logging.UiEventLoggerImpl;
import com.android.internal.statusbar.IStatusBarService;
import javax.inject.Singleton;

/** Compile-time test root; deliberately independent of legacy and modern SysUI classes. */
@Singleton
@Component(modules = Root.Declarations.class)
public interface Root {
    WMComponent.Builder shellBuilder();

    @Module(subcomponents = WMComponent.class)
    interface Declarations {
        @Provides static IWindowManager wm() { return WindowManagerGlobal.getWindowManagerService(); }
        @Provides static AccessibilityManager a11y(Context c) { return c.getSystemService(AccessibilityManager.class); }
        @Provides static UserManager users(Context c) { return c.getSystemService(UserManager.class); }
        @Provides static UiEventLogger events() { return new UiEventLoggerImpl(); }
        @Provides static ActivityTaskManager tasks() { return ActivityTaskManager.getInstance(); }
        @Provides static InteractionJankMonitor jank() { return InteractionJankMonitor.getInstance(); }
        @Provides static KeyguardManager keyguard(Context c) { return c.getSystemService(KeyguardManager.class); }
        @Provides static InputManager input(Context c) { return c.getSystemService(InputManager.class); }
        @Provides static PackageManager packages(Context c) { return c.getPackageManager(); }
        @Provides static IStatusBarService status() {
            return IStatusBarService.Stub.asInterface(ServiceManager.getService(Context.STATUS_BAR_SERVICE));
        }
        @Provides static WindowManager windows(Context c) { return c.getSystemService(WindowManager.class); }
        @Provides static LauncherApps launchers(Context c) { return c.getSystemService(LauncherApps.class); }
    }

    @Component.Factory
    interface Factory { Root create(@BindsInstance Context shellContext); }
}
