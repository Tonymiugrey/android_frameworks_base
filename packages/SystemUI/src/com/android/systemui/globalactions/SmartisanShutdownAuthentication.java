/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import android.content.Context;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.util.Log;

import com.android.internal.annotations.VisibleForTesting;
import com.android.internal.widget.LockPatternUtils;
import com.android.internal.R;

import java.util.function.IntSupplier;

/** Owns one credential-confirmed shutdown request. All access is on the main thread. */
class SmartisanShutdownAuthentication {
    private static final String TAG = "SmartisanShutdownAuth";
    private final Context mContext;
    private final LockPatternUtils mLockPatternUtils;
    private final IntSupplier mCurrentUser;
    private final Runnable mShutdown;
    private final Runnable mOnCancelled;
    private CancellationSignal mPending;

    SmartisanShutdownAuthentication(Context context, LockPatternUtils lockPatternUtils,
            IntSupplier currentUser, Runnable shutdown) {
        this(context, lockPatternUtils, currentUser, shutdown, () -> { });
    }

    SmartisanShutdownAuthentication(Context context, LockPatternUtils lockPatternUtils,
            IntSupplier currentUser, Runnable shutdown, Runnable onCancelled) {
        mOnCancelled = onCancelled;
        mContext = context;
        mLockPatternUtils = lockPatternUtils;
        mCurrentUser = currentUser;
        mShutdown = shutdown;
    }

    void requestShutdown() {
        if (mPending != null) {
            return;
        }
        final int userId = mCurrentUser.getAsInt();
        if (!mLockPatternUtils.isSecure(userId)) {
            mShutdown.run();
            return;
        }
        final CancellationSignal request = new CancellationSignal();
        mPending = request;
        try {
            authenticateUser(userId, request, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    if (mPending != request) {
                        return;
                    }
                    mPending = null;
                    if (mCurrentUser.getAsInt() == userId && result != null
                            && result.getAuthenticationType()
                            == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL) {
                        mShutdown.run();
                    } else {
                        mOnCancelled.run();
                    }
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence message) {
                    if (mPending == request) {
                        mPending = null;
                        mOnCancelled.run();
                    }
                }
            });
        } catch (RuntimeException e) {
            cancel();
            Log.w(TAG, "Unable to show shutdown credential confirmation", e);
        }
    }

    void cancel() {
        final CancellationSignal request = mPending;
        mPending = null;
        if (request != null) {
            request.cancel();
            mOnCancelled.run();
        }
    }

    @VisibleForTesting
    protected void authenticateUser(int userId, CancellationSignal request,
            BiometricPrompt.AuthenticationCallback callback) {
        createPrompt().authenticateUser(request, mContext.getMainExecutor(), callback, userId);
    }

    @VisibleForTesting
    BiometricPrompt createPrompt() {
        return new BiometricPrompt.Builder(mContext)
                .setTitle(mContext.getString(R.string.global_action_power_off))
                .setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL)
                // SystemUI has no foreground Activity after the power panel is dismissed.
                .setAllowBackgroundAuthentication(true)
                .build();
    }
}
