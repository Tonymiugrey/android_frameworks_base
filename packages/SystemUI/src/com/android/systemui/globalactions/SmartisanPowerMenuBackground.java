/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.Handler;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.function.Consumer;

import com.android.systemui.res.R;
import com.android.systemui.statusbar.phone.SystemUIDialog;

/** Separate screenshot window retained across the power panel and device-credential prompt. */
class SmartisanPowerMenuBackground {
    static final long ACTION_DURATION_MS = 550;
    private final SystemUIDialog mDialog;
    private final FrameLayout mHolder;
    private final ImageView mScreenshot;
    private final View mMask;
    private final Handler mMain;
    private final Consumer<SmartisanPowerMenuBackground> mOnClosed;
    private AnimatorSet mAnimation;
    private boolean mClosed;
    private boolean mRestoring;
    private boolean mAction;
    private boolean mKeepForShutdown;
    private boolean mAuthentication;
    private long mActionDeadline;
    private Runnable mPendingAction;
    private final Runnable mFinishAction = this::finishAction;

    private void finishAction() {
        Runnable action = mPendingAction;
        mPendingAction = null;
        if (!mClosed && action != null) {
            if (mKeepForShutdown) {
                // The shutdown service presents its process UI asynchronously. Keep the black
                // window beneath it until shutdown or an explicit session cancellation.
                cancelAnimation();
                mScreenshot.setImageDrawable(null);
                mHolder.setAlpha(0f);
            } else {
                closeImmediately();
            }
            action.run();
        }
    }

    SmartisanPowerMenuBackground(Context context, Bitmap bitmap, Handler main, Consumer<SmartisanPowerMenuBackground> onClosed) {
        mMain = main;
        mOnClosed = onClosed;
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Color.BLACK);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.setOnTouchListener((view, event) -> true);
        mHolder = new FrameLayout(context);
        root.addView(mHolder, new FrameLayout.LayoutParams(-1, -1));
        mScreenshot = new ImageView(context);
        mScreenshot.setScaleType(ImageView.ScaleType.FIT_XY);
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0.5f);
        mScreenshot.setColorFilter(new ColorMatrixColorFilter(matrix));
        mScreenshot.setImageBitmap(bitmap);
        mHolder.addView(mScreenshot, new FrameLayout.LayoutParams(-1, -1));
        mMask = new View(context);
        mMask.setBackgroundColor(Color.BLACK);
        mMask.setAlpha(0.6f);
        mHolder.addView(mMask, new FrameLayout.LayoutParams(-1, -1));
        mDialog = new SystemUIDialog(context, R.style.Theme_SystemUI_Dialog_GlobalActionsLite,
                false /* dismissOnDeviceLock */) {
            @Override
            protected void onCreate(Bundle state) {
                super.onCreate(state);
                // AlertDialog installs its own content during onCreate. Replace it afterwards.
                setContentView(root);
            }
            @Override protected int getWidth() { return WindowManager.LayoutParams.MATCH_PARENT; }
            @Override protected int getHeight() { return WindowManager.LayoutParams.MATCH_PARENT; }
        };
        Window window = mDialog.getWindow();
        window.setTitle(context.getText(R.string.accessibility_quick_settings_power_menu));
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_SECURE);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0f);
        window.setDecorFitsSystemWindows(false);
        window.getAttributes().setFitInsetsTypes(0);
        window.getAttributes().screenOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED;
        window.getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        mDialog.setOnDismissListener(dialog -> release());
    }

    void show() { mDialog.show(); }

    void enter() {
        if (mClosed) return;
        ObjectAnimator photo = ObjectAnimator.ofPropertyValuesHolder(mScreenshot,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 0.93f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 0.93f));
        ObjectAnimator mask = ObjectAnimator.ofFloat(mMask, View.ALPHA, 0.6f, 0.85f);
        photo.setDuration(SmartisanGlobalActionsLayout.ANIMATION_DURATION_MS);
        mask.setDuration(SmartisanGlobalActionsLayout.ANIMATION_DURATION_MS);
        play(photo, mask);
        mAnimation.setInterpolator(new AccelerateInterpolator(0.15f));
        mAnimation.start();
    }

    void holdForAuthentication() { mAuthentication = true; }

    boolean isRetained() { return mAuthentication || mAction; }

    void startAction(boolean keepForShutdown) {
        if (mClosed) return;
        mKeepForShutdown = keepForShutdown;
        mAuthentication = false;
        mAction = true;
        mActionDeadline = SystemClock.uptimeMillis() + ACTION_DURATION_MS;
        cancelAnimation();
        mAnimation = new AnimatorSet();
        mAnimation.play(ObjectAnimator.ofFloat(mHolder, View.ALPHA, mHolder.getAlpha(), 0f));
        mAnimation.setDuration(ACTION_DURATION_MS);
        mAnimation.start();
    }

    void afterAction(Runnable action) {
        if (mClosed) return;
        mPendingAction = action;
        mMain.removeCallbacks(mFinishAction);
        mMain.postDelayed(mFinishAction,
                Math.max(0, mActionDeadline - SystemClock.uptimeMillis()));
    }

    void afterAuthentication(Runnable action) {
        if (mClosed) return;
        mKeepForShutdown = true;
        mAction = true;
        mAuthentication = false;
        mActionDeadline = SystemClock.uptimeMillis() + ACTION_DURATION_MS;
        afterAction(action);
    }

    void cancelPendingAction() {
        boolean retained = isRetained();
        mPendingAction = null;
        mMain.removeCallbacks(mFinishAction);
        mAction = false;
        mKeepForShutdown = false;
        mAuthentication = false;
        if (retained) restore();
    }

    void restore() {
        if (mClosed || mRestoring || isRetained()) return;
        mRestoring = true;
        ObjectAnimator photo = ObjectAnimator.ofPropertyValuesHolder(mScreenshot,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X,
                        mScreenshot.getScaleX(), 1f),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y,
                        mScreenshot.getScaleY(), 1f));
        photo.setInterpolator(new DecelerateInterpolator(1.5f));
        ObjectAnimator mask = ObjectAnimator.ofFloat(mMask, View.ALPHA, mMask.getAlpha(), 0f);
        photo.setDuration(SmartisanGlobalActionsLayout.ANIMATION_DURATION_MS);
        mask.setDuration(ACTION_DURATION_MS);
        ObjectAnimator holder = ObjectAnimator.ofFloat(mHolder, View.ALPHA, mHolder.getAlpha(), 1f);
        holder.setDuration(ACTION_DURATION_MS);
        play(photo, mask, holder);
        mAnimation.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) { closeImmediately(); }
        });
        mAnimation.start();
    }

    private void play(Animator... animations) {
        cancelAnimation();
        mAnimation = new AnimatorSet();
        mAnimation.playTogether(animations);
    }

    private void cancelAnimation() {
        if (mAnimation != null) {
            mAnimation.removeAllListeners();
            mAnimation.cancel();
            mAnimation = null;
        }
    }

    void closeImmediately() {
        if (mClosed) return;
        release();
        mDialog.dismiss();
    }

    private void release() {
        if (mClosed) return;
        mClosed = true;
        mMain.removeCallbacks(mFinishAction);
        mPendingAction = null;
        cancelAnimation();
        // Detach the displayed bitmap. Its wrapped native capture handle was already closed.
        mScreenshot.setImageDrawable(null);
        mOnClosed.accept(this);
    }
}
