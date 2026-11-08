/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Resources;
import android.nearby.NearbyManager;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.systemui.res.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanShutdownUiRoutingTest {
    private final Context mContext = mock(Context.class);
    private final Resources mResources = mock(Resources.class);
    private final Dialog mDialog = mock(Dialog.class);
    private final Probe mUi = new Probe();
    private boolean mSmartisan;
    private boolean mReboot;
    private String mReason;
    private boolean mCustom;

    @Before
    public void setUp() {
        when(mContext.getResources()).thenReturn(mResources);
    }

    @Test
    public void enabledDeviceSelectsSharedSystemPresentation() {
        when(mResources.getBoolean(R.bool.config_smartisanGlobalActions)).thenReturn(true);
        assertSame(mDialog, mUi.showShutdownUi(false, null, false));
        assertTrue(mSmartisan);
        assertFalse(mReboot);
    }

    @Test
    public void disabledDeviceSelectsExistingPresentation() {
        assertSame(mDialog, mUi.showShutdownUi(false, null, false));
        assertFalse(mSmartisan);
    }

    @Test
    public void rebootReasonAndCustomStateReachSelectedRenderer() {
        when(mResources.getBoolean(R.bool.config_smartisanGlobalActions)).thenReturn(true);
        mUi.showShutdownUi(true, "recovery-update,quiescent", true);
        assertTrue(mReboot);
        assertEquals("recovery-update,quiescent", mReason);
        assertTrue(mCustom);
    }

    @Test
    public void physicalPowerActionsRetainBlackWindow() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        String prefix = "com.android.systemui.globalactions.GlobalActionsDialogLite$";
        Class<?> operation = Class.forName(prefix + "PowerOperation", false, loader);
        for (String name : new String[] {"ShutDownAction", "RestartAction", "RestartSystemAction",
                "RestartRecoveryAction", "RestartBootloaderAction", "RestartFastbootAction",
                "RestartDownloadAction"}) {
            assertTrue(name, operation.isAssignableFrom(Class.forName(prefix + name, false, loader)));
        }
    }

    @Test
    public void nonPowerActionsReleaseTheirBackground() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        String prefix = "com.android.systemui.globalactions.GlobalActionsDialogLite$";
        Class<?> operation = Class.forName(prefix + "PowerOperation", false, loader);
        for (String name : new String[] {"ScreenshotAction", "UsersAction", "LockDownAction",
                "BugReportAction"}) {
            assertFalse(name, operation.isAssignableFrom(Class.forName(prefix + name, false, loader)));
        }
    }

    private final class Probe extends ShutdownUi {
        Probe() { super(mContext, mock(NearbyManager.class)); }
        @Override Dialog showSmartisanShutdownUi(boolean reboot, String reason, boolean custom) {
            mSmartisan = true;
            return record(reboot, reason, custom);
        }
        @Override Dialog showPlatformShutdownUi(boolean reboot, String reason, boolean custom) {
            mSmartisan = false;
            return record(reboot, reason, custom);
        }
        private Dialog record(boolean reboot, String reason, boolean custom) {
            mReboot = reboot;
            mReason = reason;
            mCustom = custom;
            return mDialog;
        }
    }
}
