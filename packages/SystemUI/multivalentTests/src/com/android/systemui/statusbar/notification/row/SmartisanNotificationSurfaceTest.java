/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.systemui.statusbar.notification.row;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.testing.TestableLooper;
import android.testing.TestableLooper.RunWithLooper;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.settingslib.Utils;
import com.android.systemui.SysuiTestCase;
import com.android.systemui.flags.FakeFeatureFlagsClassic;
import com.android.systemui.flags.Flags;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.notification.headsup.PinnedStatus;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
@RunWithLooper
public class SmartisanNotificationSurfaceTest extends SysuiTestCase {
    @Before
    public void setUp() {
        allowTestableLooperAsMainThread();
        overrideResource(R.bool.config_smartisanStatusBar, true);
    }

    @Test
    public void nativeNinePatchPreservesItsSurfaceAndSupportsTintAndAnimation() {
        NotificationBackgroundView view = new NotificationBackgroundView(mContext, null);
        view.setCustomBackground(R.drawable.smartisan_notification_material_bg);
        view.layout(0, 0, 300, 180);
        Bitmap original = render(view);
        int normal = Utils.getColorAttrDefaultColor(mContext,
                com.android.internal.R.attr.materialColorSurfaceContainerHigh);
        view.setTint(normal);
        view.setRadius(100f, 100f);
        view.setExpandAnimationRunning(true);
        view.setExpandAnimationRunning(false);
        assertTrue(original.sameAs(render(view)));
        view.setTint(Color.BLUE);
        assertFalse(original.sameAs(render(view)));
        view.setTint(0);
        assertTrue(original.sameAs(render(view)));
    }

    @Test
    public void pinnedAndDisappearingHeadsUpUsePlatformSurface() throws Exception {
        ExpandableNotificationRow row = createRow();
        assertEquals(R.drawable.smartisan_notification_material_bg,
                row.getNotificationBackgroundResource());
        row.setHeadsUp(true);
        row.setPinnedStatus(PinnedStatus.PinnedBySystem);
        assertEquals(R.drawable.notification_material_bg, row.getNotificationBackgroundResource());
        row.setHeadsUpAnimatingAway(true);
        row.setPinnedStatus(PinnedStatus.NotPinned);
        assertEquals(R.drawable.notification_material_bg, row.getNotificationBackgroundResource());
        row.setHeadsUpAnimatingAway(false);
        assertEquals(R.drawable.smartisan_notification_material_bg,
                row.getNotificationBackgroundResource());
    }

    @Test
    public void keyguardSelectsOriginalDimmedSurfaceAndModeDisabledUsesPlatform() throws Exception {
        ExpandableNotificationRow row = createRow();
        row.setOnKeyguard(true);
        assertEquals(R.drawable.smartisan_notification_material_bg_dim,
                row.getNotificationBackgroundResource());
        row.setOnKeyguard(false);
        assertEquals(R.drawable.smartisan_notification_material_bg,
                row.getNotificationBackgroundResource());
        overrideResource(R.bool.config_smartisanStatusBar, false);
        assertEquals(R.drawable.notification_material_bg, row.getNotificationBackgroundResource());
    }

    private ExpandableNotificationRow createRow() throws Exception {
        FakeFeatureFlagsClassic flags = new FakeFeatureFlagsClassic();
        flags.set(Flags.ENABLE_NOTIFICATIONS_SIMULATE_SLOW_MEASURE, false);
        NotificationTestHelper helper = new NotificationTestHelper(
                mContext, mDependency, TestableLooper.get(this), flags);
        helper.setDefaultInflationFlags(NotificationRowContentBinder.FLAG_CONTENT_VIEW_ALL);
        return helper.createRow();
    }

    private Bitmap render(NotificationBackgroundView view) {
        Bitmap bitmap = Bitmap.createBitmap(300, 180, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }
}
