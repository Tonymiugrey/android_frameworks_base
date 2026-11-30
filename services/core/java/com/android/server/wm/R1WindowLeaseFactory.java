package com.android.server.wm;

import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Binder;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.SystemClock;
import android.os.UserHandle;
import android.view.Display;
import android.view.IR1ScrollCaptureLease;
import android.view.IScrollCaptureResponseListener;
import android.view.WindowManager.LayoutParams;
import android.app.admin.DevicePolicyCache;

/** A short, single-use provenance lease for the original focused foreground application. */
final class R1WindowLeaseFactory {
    private static final long MAX_MS = 55_000;
    private static final String SYSTEMUI = "com.android.systemui";
    // Accessed only under the WMS global lock. At most one original window can be leased.
    private static Lease active;

    static void focusChanged(DisplayContent display, WindowState next) {
        final Lease session = active;
        if (session != null && session.display == display && session.source != next) {
            session.revokeLocked();
        }
    }

    static void secureTransition(DisplayContent display, WindowState changed) {
        final Lease session = active;
        if (session != null && session.display == display && !session.isExactChrome(changed)) {
            session.revokeLocked();
        }
    }

    private static boolean sourceUsable(WindowManagerService wm, DisplayContent dc, WindowState w,
            int taskId, int userId) {
        if (w == null || dc == null || w != dc.mCurrentFocus || !w.isVisible()
                || !w.isOnScreen() || w.getDisplayContent() != dc || !w.mClient.asBinder().isBinderAlive()
                || !dc.isDefaultDisplay || dc.isKeyguardLocked()
                || dc.getDisplayInfo().state != Display.STATE_ON
                || wm.mAmInternal.getCurrentUserId() != userId || w.mActivityRecord == null
                || w.mAttrs.type != LayoutParams.TYPE_BASE_APPLICATION || w.mShowUserId != userId
                || UserHandle.getUserId(w.getOwningUid()) != userId) return false;
        final Task task = w.getTask();
        return task != null && task.mTaskId == taskId && task.mUserId == userId
                && !task.inMultiWindowMode() && w.mActivityRecord.matchParentBounds()
                && task.getTopVisibleAppMainWindow() == w && !wm.getDisableSecureWindows()
                && DevicePolicyCache.getInstance().isScreenCaptureAllowed(userId)
                && !w.isSecureLocked();
    }

    private static boolean contextBelongsToCaller(WindowManagerService wm, DisplayContent dc,
            IBinder chrome, int caller) {
        final WindowContextListenerController controller = wm.mWindowContextListenerController;
        final WindowContainer<?> target = controller.getContainer(chrome);
        return target != null && target.getDisplayContent() == dc
                && controller.getWindowType(chrome) == LayoutParams.TYPE_SYSTEM_DIALOG
                && controller.assertCallerCanModifyListener(chrome, false, caller);
    }

    static IR1ScrollCaptureLease requestR1ScrollCapture(WindowManagerService wm,
            int displayId, int userId, IBinder chrome,
            IScrollCaptureResponseListener listener) throws RemoteException {
        wm.mContext.enforceCallingOrSelfPermission(android.Manifest.permission.READ_FRAME_BUFFER,
                "requestR1ScrollCapture");
        wm.mContext.enforceCallingOrSelfPermission(android.Manifest.permission.STATUS_BAR_SERVICE,
                "requestR1ScrollCapture");
        if (displayId != Display.DEFAULT_DISPLAY || userId != UserHandle.USER_SYSTEM
                || listener == null || chrome == null) return null;
        final int caller = Binder.getCallingUid();
        try {
            if (UserHandle.getUserId(caller) != userId || caller != wm.mContext.getPackageManager()
                    .getPackageUidAsUser(SYSTEMUI, userId)) throw new SecurityException("SystemUI only");
        } catch (PackageManager.NameNotFoundException missing) { return null; }
        final long identity = Binder.clearCallingIdentity();
        try {
            synchronized (wm.mGlobalLock) {
                final DisplayContent dc = wm.mRoot.getDisplayContent(displayId);
                final WindowState focus = dc == null ? null : dc.mCurrentFocus;
                final Task task = focus == null ? null : focus.getTask();
                if (task == null || !sourceUsable(wm, dc, focus, task.mTaskId, userId)
                        || !contextBelongsToCaller(wm, dc, chrome, caller)
                        || dc.getWindow(w -> w.isVisible() && w.isSecureLocked()) != null) return null;
                if (active != null) active.revokeLocked();
                final Lease session = new Lease(wm, dc, focus, task.mTaskId, userId, caller, chrome);
                active = session;
                try {
                    // Client-side discovery only; no capture pixels until the real long button.
                    focus.mClient.requestScrollCapture(listener);
                } catch (RemoteException | RuntimeException unavailable) {
                    session.revokeLocked();
                    return null;
                }
                wm.mH.postDelayed(() -> {
                    synchronized (wm.mGlobalLock) {session.revokeLocked();}
                }, MAX_MS);
                return session;
            }
        } finally {Binder.restoreCallingIdentity(identity);}
    }

    private static final class Lease extends IR1ScrollCaptureLease.Stub {
        final WindowManagerService wm;
        final DisplayContent display;
        final WindowState source;
        final int task, user, caller, rotation;
        final IBinder chrome;
        final Rect frame;
        final long until = SystemClock.elapsedRealtime() + MAX_MS;
        boolean revoked;

        Lease(WindowManagerService wm, DisplayContent dc, WindowState source,
                int task, int user, int caller, IBinder chrome) {
            this.wm=wm; display=dc; this.source=source;
            this.task=task; this.user=user; this.caller=caller; this.chrome=chrome;
            rotation=dc.getRotation();
            frame=new Rect(source.getFrame());
        }

        // The exact predeclared application-owned window context, never the pixel source.
        // It remains below keyguard and cannot take focus or show while locked.
        boolean isExactChrome(WindowState w) {
            if (w == null || w == source || w.getDisplayContent() != display
                    || w.getOwningUid() != caller || !SYSTEMUI.equals(w.getOwningPackage())
                    || !w.mOwnerCanAddInternalSystemWindow || w.mAttrs.type != LayoutParams.TYPE_SYSTEM_DIALOG
                    || !chrome.equals(w.mAttrs.mWindowContextToken)) return false;
            final int required = LayoutParams.FLAG_SECURE | LayoutParams.FLAG_NOT_FOCUSABLE;
            final int locked = LayoutParams.FLAG_SHOW_WHEN_LOCKED | LayoutParams.FLAG_TURN_SCREEN_ON;
            final CharSequence title = w.mAttrs.getTitle();
            return (w.mAttrs.flags & required) == required && (w.mAttrs.flags & locked) == 0
                    && (android.text.TextUtils.equals("R1CommittedScreenshotPreview", title)
                        || android.text.TextUtils.equals("scroll_screenshot_loading", title)
                        || android.text.TextUtils.equals("scroll_screenshot_loadingmask", title)
                        || android.text.TextUtils.equals("scroll_screenshot", title)
                        || android.text.TextUtils.equals("scroll_screenshot_edit", title));
        }

        void revokeLocked() {
            revoked = true;
            if (active == this) active = null;
        }

        @Override public boolean isValid() {
            if (Binder.getCallingUid() != caller) return false;
            synchronized (wm.mGlobalLock) {
                boolean validated = false;
                try {
                    validated = !revoked && active == this && SystemClock.elapsedRealtime() < until
                            && wm.mRoot.getDisplayContent(Display.DEFAULT_DISPLAY) == display
                            && display.getRotation() == rotation && frame.equals(source.getFrame())
                            && contextBelongsToCaller(wm, display, chrome, caller)
                            && sourceUsable(wm, display, source, task, user)
                            && display.getWindow(x -> x.isVisible() && x.isSecureLocked()
                                    && !isExactChrome(x)) == null;
                } catch (RuntimeException unavailable) {
                    // A missing/changed client context cannot validate an existing lease.
                }
                if (!validated) revokeLocked();
                return validated;
            }
        }

        @Override public void close() {
            if (Binder.getCallingUid() != caller) return;
            synchronized(wm.mGlobalLock) {revokeLocked();}
        }
    }
}

