package org.smartisan.r1.shellspike;

import android.content.Context;
import android.content.pm.UserInfo;
import android.content.res.Configuration;
import android.os.Looper;
import android.os.UserHandle;
import java.util.List;

/** Entry point for a linked system payload, not a second SystemUI. */
public final class LegacyShell {
    private enum State { NEW, STARTING, READY, FAILED }
    private static State state = State.NEW;
    private static Host host;
    private static Context shellContext;
    private static final String IDENTITY = "com.android.systemui";
    private static final String ASSETS = "org.smartisan.r1.shellspike";

    public static void start(Context owner, Context resources, int userId,
            List<UserInfo> profiles, boolean keyguard, boolean occluded, boolean animating) {
        requireMain();
        if (state != State.NEW) throw new IllegalStateException("Shell start: " + state);
        if (!IDENTITY.equals(owner.getPackageName()) || !IDENTITY.equals(owner.getOpPackageName())) {
            throw new IllegalArgumentException("Expected original privileged SystemUI context");
        }
        if (!ASSETS.equals(resources.getPackageName())) {
            throw new IllegalArgumentException("Expected separate linked Shell resources");
        }
        // Fail before starting the organizer if the linked R belongs to another resource table.
        if (!ASSETS.equals(resources.getResources().getResourcePackageName(
                com.android.wm.shell.R.bool.config_enableShellMainThread))) {
            throw new IllegalStateException("WM Shell resource table mismatch");
        }
        state = State.STARTING;
        try {
            Context shell = new ShellProcessContext(owner, resources,
                    LegacyShell.class.getClassLoader());
            Host candidate = Host.attach(shell, DaggerRoot.factory().create(shell)::shellBuilder);
            candidate.configChanged(shell.getResources().getConfiguration());
            candidate.userChanged(userId, shell.createContextAsUser(UserHandle.of(userId), 0),
                    List.copyOf(profiles));
            candidate.keyguardChanged(keyguard, occluded, animating);
            shellContext = shell;
            host = candidate;
            state = State.READY;
        } catch (RuntimeException | LinkageError e) {
            // Do not retry after a partially initialized organizer.
            state = State.FAILED;
            throw e;
        }
    }

    public static void onConfigurationChanged(Configuration c) {
        ready().configChanged(new Configuration(c));
    }
    public static void onUserChanged(int id, List<UserInfo> profiles) {
        ready().userChanged(id, shellContext.createContextAsUser(UserHandle.of(id), 0),
                List.copyOf(profiles));
    }
    public static void onKeyguardVisibility(boolean showing, boolean occluded, boolean animating) {
        ready().keyguardChanged(showing, occluded, animating);
    }
    public static void onKeyguardDismissAnimationFinished() { ready().keyguardDismissed(); }
    public static void onStartedGoingToSleep() { ready().sleepStarted(); }
    public static void onStartedWakingUp() { ready().wakeStarted(); }
    public static void onPipSystemUiState(boolean valid, long flags) {
        ready().pipSystemUiState(valid, flags);
    }
    public static void showPipMenu() { ready().showPipMenu(); }
    public static void splitPair(int topOrLeft, int bottomOrRight) {
        ready().launchPair(topOrLeft, bottomOrRight);
    }

    private static void requireMain() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("Legacy SystemUI main-thread callback required");
        }
    }
    private static Host ready() {
        requireMain();
        if (state != State.READY) throw new IllegalStateException("Shell not ready: " + state);
        return host;
    }
    private LegacyShell() {}
}
