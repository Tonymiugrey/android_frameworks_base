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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.platform.test.annotations.DisableFlags;
import android.view.View;
import android.testing.TestableLooper;
import android.testing.TestableLooper.RunWithLooper;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.settingslib.Utils;
import com.android.systemui.SysuiTestCase;
import com.android.systemui.flags.FakeFeatureFlagsClassic;
import com.android.systemui.flags.Flags;
import com.android.systemui.res.R;
import com.android.systemui.power.domain.interactor.PowerInteractor;
import com.android.systemui.statusbar.notification.NotificationActivityStarter;
import com.android.systemui.statusbar.notification.NotificationClicker;
import com.android.systemui.statusbar.notification.NotificationClickerLogger;
import com.android.systemui.statusbar.notification.collection.NotificationEntry;
import com.android.systemui.statusbar.notification.stack.SmartisanNotificationTailView;
import com.android.systemui.statusbar.notification.headsup.PinnedStatus;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Optional;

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

    @Test
    public void childSurfacesPreserveOriginalPixelsThroughDefaultTintAndRadiusChanges() {
        int[] resources = {R.drawable.smartisan_notification_child_material_bg,
                R.drawable.smartisan_notification_child_material_grey_bg,
                R.drawable.smartisan_notification_child_material_bg_dim};
        for (int resource : resources) {
            NotificationBackgroundView view = new NotificationBackgroundView(mContext, null);
            view.setCustomBackground(resource);
            view.layout(0, 0, 300, 180);
            Bitmap original = render(view);
            assertTrue(Color.alpha(original.getPixel(150, 90)) > 0);
            view.setTint(Utils.getColorAttrDefaultColor(mContext,
                    com.android.internal.R.attr.materialColorSurfaceContainerHigh));
            view.setRadius(100f, 100f);
            assertTrue(original.sameAs(render(view)));
            view.setTint(Color.BLUE);
            assertFalse(original.sameAs(render(view)));
            view.setTint(0);
            assertTrue(original.sameAs(render(view)));
        }
    }

    @Test
    @DisableFlags(android.app.Flags.FLAG_NOTIFICATIONS_REDESIGN_TEMPLATES)
    public void groupedRowsSelectGreyAndCustomSurfacesAndRestoreAfterRemoval() throws Exception {
        overrideResource(com.android.internal.R.bool.config_smartisanNotificationTemplatesEnabled,
                true);
        NotificationTestHelper helper = new NotificationTestHelper(
                mContext, mDependency, TestableLooper.get(this));
        helper.setDefaultInflationFlags(NotificationRowContentBinder.FLAG_CONTENT_VIEW_ALL);
        ExpandableNotificationRow group = helper.createGroup();
        var children = group.getChildrenContainer().getAttachedChildren();
        for (var child : children) {
            child.getPrivateLayout().getContractedChild().setTagInternal(
                    com.android.internal.R.id.smartisan_notification_template, 1);
            if (child.getPrivateLayout().getExpandedChild() != null) {
                child.getPrivateLayout().getExpandedChild().setTagInternal(
                        com.android.internal.R.id.smartisan_notification_template, 1);
            }
        }
        group.updateChildrenAppearance();
        assertTrue(group.isSmartisanStandardGroup());
        int[] appClicks = {0};
        group.setOnClickListener(view -> appClicks[0]++);
        group.setHeadsUp(true);
        group.performClick();
        assertEquals(1, appClicks[0]);
        group.setHeadsUp(false);
        ExpandableNotificationRow first = children.get(0);
        ExpandableNotificationRow second = children.get(1);
        assertEquals(R.drawable.smartisan_notification_material_bg,
                first.getNotificationBackgroundResource());
        assertEquals(R.drawable.smartisan_notification_child_material_grey_bg,
                second.getNotificationBackgroundResource());
        second.setActualHeight(61, false);
        second.getPrivateLayout().setContentHeight(61);
        assertEquals(4, second.getPrivateLayout().getVisibleType());
        assertEquals(View.INVISIBLE, second.getPrivateLayout().getContractedChild().getVisibility());
        second.getPrivateLayout().getContractedChild().setTagInternal(
                com.android.internal.R.id.smartisan_notification_template, 0);
        second.updateBackgroundForGroupState();
        assertEquals(R.drawable.smartisan_notification_child_material_bg,
                second.getNotificationBackgroundResource());
        second.setOnKeyguard(true);
        assertEquals(R.drawable.smartisan_notification_child_material_bg_dim,
                second.getNotificationBackgroundResource());
        group.removeChildNotification(second);
        assertEquals(R.drawable.smartisan_notification_material_bg_dim,
                second.getNotificationBackgroundResource());
        second.setOnKeyguard(false);
        assertEquals(R.drawable.smartisan_notification_material_bg,
                second.getNotificationBackgroundResource());
    }

    @Test
    public void footerUsesOriginalSurfaceAndExpandedOutlineWithSmallSizeGuard() {
        SmartisanNotificationTailView footer = new SmartisanNotificationTailView(mContext);
        assertTrue(footer.getBackground() instanceof android.graphics.drawable.NinePatchDrawable);
        assertTrue(footer.getOutlineProvider() == null);
        footer.layout(0, 0, 300, 27);
        footer.setExpanded(true);
        Outline outline = new Outline();
        footer.getOutlineProvider().getOutline(footer, outline);
        assertFalse(outline.isEmpty());
        assertEquals(.3f, outline.getAlpha(), 0f);
        footer.layout(0, 0, 20, 9);
        footer.getOutlineProvider().getOutline(footer, outline);
        assertTrue(outline.isEmpty());
        footer.setExpanded(false);
        assertTrue(footer.getOutlineProvider() == null);
    }

    @Test
    public void customExpandedSummaryUsesActivityStarterWhileGutsAndStandardGroupsBlockIt() {
        NotificationActivityStarter starter = mock(NotificationActivityStarter.class);
        NotificationClicker clicker = new NotificationClicker.Builder(
                mock(NotificationClickerLogger.class), mock(PowerInteractor.class))
                .build(Optional.empty(), starter);
        ExpandableNotificationRow row = mock(ExpandableNotificationRow.class);
        NotificationEntry entry = mock(NotificationEntry.class);
        when(row.getEntry()).thenReturn(entry);
        when(row.isSummaryWithChildren()).thenReturn(true);
        when(row.areChildrenExpanded()).thenReturn(true);
        when(row.isSmartisanGroupSummary()).thenReturn(true);
        clicker.onClick(row);
        verify(starter).onNotificationClicked(entry, row);
        when(row.areGutsExposed()).thenReturn(true);
        clicker.onClick(row);
        when(row.areGutsExposed()).thenReturn(false);
        when(row.isSmartisanStandardGroup()).thenReturn(true);
        clicker.onClick(row);
        when(row.isSmartisanGroupSummary()).thenReturn(false);
        clicker.onClick(row);
        verify(starter, times(1)).onNotificationClicked(entry, row);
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
