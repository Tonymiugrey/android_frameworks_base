package org.smartisan.r1.shellspike;

import android.content.Context;
import android.content.pm.UserInfo;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.HandlerThread;
import com.android.internal.logging.InstanceIdSequence;
import com.android.wm.shell.dagger.WMComponent;
import com.android.wm.shell.dagger.WMShellConcurrencyModule;
import com.android.wm.shell.pip.Pip;
import com.android.wm.shell.splitscreen.SplitScreen;
import com.android.wm.shell.sysui.ShellInterface;
import com.android.wm.shell.shared.split.SplitScreenConstants;
import java.util.List;
import java.util.function.Supplier;

/** Host seam only. Caller owns privileged process/resources and sole platform organizer. */
public final class Host {
    private final ShellInterface shell;
    private final SplitScreen split;
    private final Pip pip;
    private final InstanceIdSequence ids = new InstanceIdSequence(1 << 20);

    private Host(WMComponent component) {
        split = component.getSplitScreen().orElseThrow(
                () -> new IllegalStateException("Standard split unsupported by platform"));
        pip = component.getPip().orElseThrow(
                () -> new IllegalStateException("Standard PiP unsupported by platform"));
        shell = component.getShell();
        component.init();
    }

    public static Host attach(Context resourceContext, Supplier<WMComponent.Builder> builders) {
        if (!WMShellConcurrencyModule.enableShellMainThread(resourceContext)) {
            return new Host(builders.get().setShellMainThread(null).build());
        }
        HandlerThread thread = WMShellConcurrencyModule.createShellMainThread();
        thread.start();
        Host[] result = new Host[1];
        RuntimeException[] failure = new RuntimeException[1];
        if (!Handler.createAsync(thread.getLooper()).runWithScissors(() -> {
            try {
                result[0] = new Host(builders.get().setShellMainThread(thread).build());
            } catch (RuntimeException e) {
                failure[0] = e;
            }
        }, 5000)) {
            throw new IllegalStateException("WM Shell host initialization timed out");
        }
        if (failure[0] != null) throw failure[0];
        return result[0];
    }

    public void launchPair(int topOrLeft, int bottomOrRight) {
        if (topOrLeft < 0 || bottomOrRight < 0 || topOrLeft == bottomOrRight)
            throw new IllegalArgumentException("Expected two distinct recent-task IDs");
        split.startTasks(topOrLeft, null, bottomOrRight, null,
                SplitScreenConstants.SPLIT_POSITION_TOP_OR_LEFT,
                SplitScreenConstants.SNAP_TO_2_50_50, null, ids.newInstanceId());
    }

    public void configChanged(Configuration c) { shell.onConfigurationChanged(c); }
    public void keyguardChanged(boolean showing, boolean occluded, boolean animating) {
        shell.onKeyguardVisibilityChanged(showing, occluded, animating);
    }
    public void userChanged(int userId, Context context, List<UserInfo> profiles) {
        shell.onUserChanged(userId, context);
        shell.onUserProfilesChanged(profiles);
    }
    public void keyguardDismissed() { shell.onKeyguardDismissAnimationFinished(); }
    public void sleepStarted() { split.onStartedGoingToSleep(); }
    public void wakeStarted() { split.onStartedWakingUp(); }
    public void pipSystemUiState(boolean valid, long flags) { pip.onSystemUiStateChanged(valid, flags); }
    public void showPipMenu() { pip.showPictureInPictureMenu(); }
}
