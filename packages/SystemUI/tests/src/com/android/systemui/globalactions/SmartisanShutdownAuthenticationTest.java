/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;
import androidx.test.platform.app.InstrumentationRegistry;

import com.android.internal.widget.LockPatternUtils;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanShutdownAuthenticationTest {
    @Test
    public void systemPromptSurvivesPanelDismissalAndRequiresCredential() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SmartisanShutdownAuthentication auth = new SmartisanShutdownAuthentication(
                context, mLocks, mUser::get, mShutdowns::incrementAndGet);
        BiometricPrompt prompt = auth.createPrompt();
        assertTrue(prompt.isAllowBackgroundAuthentication());
        assertEquals(android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                prompt.getAllowedAuthenticators());
        assertEquals(0, mShutdowns.get());
    }

    private final AtomicInteger mUser = new AtomicInteger(10);
    private final AtomicInteger mShutdowns = new AtomicInteger();
    private final AtomicInteger mCancelled = new AtomicInteger();
    private final LockPatternUtils mLocks = mock(LockPatternUtils.class);
    private final Probe mAuth = new Probe();

    private BiometricPrompt.AuthenticationResult credential() {
        BiometricPrompt.AuthenticationResult result =
                mock(BiometricPrompt.AuthenticationResult.class);
        when(result.getAuthenticationType()).thenReturn(
                BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL);
        return result;
    }

    private void secureRequest() {
        when(mLocks.isSecure(10)).thenReturn(true);
        mAuth.requestShutdown();
    }

    @Test
    public void unsecuredUserCanShutDownWithoutPrompt() {
        mAuth.requestShutdown();
        assertEquals(1, mShutdowns.get());
        assertEquals(0, mAuth.requests);
    }

    @Test
    public void enrolledCredentialMustSucceedExactlyOnce() {
        secureRequest();
        assertEquals(0, mShutdowns.get());
        assertEquals(10, mAuth.userId);
        mAuth.callback.onAuthenticationSucceeded(credential());
        mAuth.callback.onAuthenticationSucceeded(credential());
        assertEquals(1, mShutdowns.get());
    }

    @Test
    public void repeatedPressWhilePromptPendingDoesNotDuplicateIt() {
        secureRequest();
        mAuth.requestShutdown();
        assertEquals(1, mAuth.requests);
    }

    @Test
    public void cancelledRequestCannotShutDownThroughLateSuccess() {
        secureRequest();
        mAuth.cancel();
        assertTrue(mAuth.signal.isCanceled());
        mAuth.callback.onAuthenticationSucceeded(credential());
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void switchingUserInvalidatesSuccessfulConfirmation() {
        secureRequest();
        mUser.set(11);
        mAuth.callback.onAuthenticationSucceeded(credential());
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void biometricOrMissingResultCannotReplaceCredential() {
        secureRequest();
        mAuth.callback.onAuthenticationSucceeded(mock(BiometricPrompt.AuthenticationResult.class));
        mAuth.requestShutdown();
        mAuth.callback.onAuthenticationSucceeded(null);
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void errorAllowsRetryWithoutShuttingDown() {
        secureRequest();
        mAuth.callback.onAuthenticationError(5, "cancelled");
        mAuth.requestShutdown();
        assertEquals(2, mAuth.requests);
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void oldCallbackCannotConsumeNewRequest() {
        secureRequest();
        BiometricPrompt.AuthenticationCallback old = mAuth.callback;
        mAuth.cancel();
        mAuth.requestShutdown();
        old.onAuthenticationError(5, "cancelled");
        old.onAuthenticationSucceeded(credential());
        mAuth.callback.onAuthenticationSucceeded(credential());
        assertEquals(1, mShutdowns.get());
    }

    @Test
    public void failedPromptLaunchDoesNotShutDownAndCanRetry() {
        when(mLocks.isSecure(10)).thenReturn(true);
        mAuth.fail = true;
        mAuth.requestShutdown();
        assertEquals(0, mShutdowns.get());
        mAuth.fail = false;
        mAuth.requestShutdown();
        mAuth.callback.onAuthenticationSucceeded(credential());
        assertEquals(1, mShutdowns.get());
    }

    @Test
    public void cancellationAndLateErrorNotifyOwnerOnce() {
        secureRequest();
        mAuth.cancel();
        mAuth.callback.onAuthenticationError(5, "cancelled");
        assertEquals(1, mCancelled.get());
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void wrongResultReleasesBackgroundOwner() {
        secureRequest();
        mAuth.callback.onAuthenticationSucceeded(null);
        assertEquals(1, mCancelled.get());
        assertEquals(0, mShutdowns.get());
    }

    @Test
    public void failedLaunchReleasesBackgroundOwner() {
        when(mLocks.isSecure(10)).thenReturn(true);
        mAuth.fail = true;
        mAuth.requestShutdown();
        assertEquals(1, mCancelled.get());
    }

    private final class Probe extends SmartisanShutdownAuthentication {
        int requests;
        int userId;
        boolean fail;
        CancellationSignal signal;
        BiometricPrompt.AuthenticationCallback callback;

        Probe() {
            super(mock(Context.class), mLocks, mUser::get, mShutdowns::incrementAndGet,
                    mCancelled::incrementAndGet);
        }

        @Override
        protected void authenticateUser(int userId, CancellationSignal signal,
                BiometricPrompt.AuthenticationCallback callback) {
            requests++;
            this.userId = userId;
            this.signal = signal;
            this.callback = callback;
            if (fail) throw new IllegalStateException("service unavailable");
        }
    }
}
