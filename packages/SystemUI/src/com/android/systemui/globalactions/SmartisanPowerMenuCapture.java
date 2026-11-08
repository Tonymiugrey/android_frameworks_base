/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.RemoteException;
import android.util.Log;
import android.view.IWindowManager;
import android.window.ScreenCapture;

import com.android.internal.annotations.VisibleForTesting;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Captures before the menu is visible. Request ownership and delivery belong to the main thread. */
class SmartisanPowerMenuCapture {
    private static final String TAG = "SmartisanPowerCapture";
    static final long TIMEOUT_MS = 750;
    private final IWindowManager mWindowManager;
    private final Executor mBackground;
    private final Handler mMain;
    private volatile Request mPending;

    private static final class Request {
        final Consumer<Bitmap> callback;
        Runnable timeout;
        Request(Consumer<Bitmap> callback) { this.callback = callback; }
    }

    SmartisanPowerMenuCapture(IWindowManager windowManager, Executor background, Handler main) {
        mWindowManager = windowManager;
        mBackground = background;
        mMain = main;
    }

    boolean isPending() { return mPending != null; }

    void capture(int displayId, Consumer<Bitmap> callback) {
        cancel();
        Request request = new Request(callback);
        request.timeout = () -> complete(request, null);
        mPending = request;
        mMain.postDelayed(request.timeout, TIMEOUT_MS);
        try {
            mBackground.execute(() -> {
                if (mPending != request) {
                    return;
                }
                Bitmap bitmap = null;
                try {
                    bitmap = captureBitmap(displayId);
                } catch (RemoteException | RuntimeException e) {
                    Log.w(TAG, "Power menu capture failed", e);
                }
                final Bitmap result = bitmap;
                mMain.post(() -> complete(request, result));
            });
        } catch (RuntimeException e) {
            Log.w(TAG, "Power menu capture executor unavailable", e);
            complete(request, null);
        }
    }

    void cancel() {
        Request request = mPending;
        mPending = null;
        if (request != null) {
            mMain.removeCallbacks(request.timeout);
        }
    }

    private void complete(Request request, Bitmap bitmap) {
        if (mPending != request) {
            discard(bitmap);
            return;
        }
        mPending = null;
        mMain.removeCallbacks(request.timeout);
        request.callback.accept(bitmap);
    }

    static void discard(Bitmap bitmap) {
        if (bitmap != null) {
            bitmap.recycle();
        }
    }

    @VisibleForTesting
    protected Bitmap captureBitmap(int displayId) throws RemoteException {
        ScreenCapture.SynchronousScreenCaptureListener listener =
                ScreenCapture.createSyncCaptureListener();
        ScreenCapture.CaptureArgs args = new ScreenCapture.CaptureArgs.Builder<>()
                .setCaptureSecureLayers(false)
                .setAllowProtected(false)
                .build();
        mWindowManager.captureDisplay(displayId, args, listener);
        ScreenCapture.ScreenshotHardwareBuffer result = listener.getBuffer();
        if (result == null || result.getHardwareBuffer() == null) {
            return null;
        }
        try (HardwareBuffer buffer = result.getHardwareBuffer()) {
            if (result.containsSecureLayers()) {
                return null;
            }
            // wrapHardwareBuffer retains its own native reference. Release the capture handle.
            return result.asBitmap();
        }
    }
}
