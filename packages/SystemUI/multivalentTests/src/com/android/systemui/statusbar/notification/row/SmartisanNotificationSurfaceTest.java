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
import com.android.systemui.statusbar.notification.stack.NotificationChildrenContainer;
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

    @Test
    @DisableFlags(android.app.Flags.FLAG_NOTIFICATIONS_REDESIGN_TEMPLATES)
    public void footerFollowsLastVisibleClippedRowAndRestoresAfterResetAndRemoval()
            throws Exception {
        ExpandableNotificationRow group = createNativeGroup(3, true);
        group.setDismissUsingRowTranslationX(true);
        NotificationChildrenContainer container = group.getChildrenContainer();
        var children = container.getAttachedChildren();
        ExpandableNotificationRow second = children.get(1);
        ExpandableNotificationRow last = children.get(2);
        SmartisanNotificationTailView footer = null;
        for (int i = 0; i < container.getChildCount(); i++) {
            if (container.getChildAt(i) instanceof SmartisanNotificationTailView tail) footer = tail;
        }
        assertTrue(footer != null);
        second.setTranslation(20f);
        last.setTranslation(40f);
        assertEquals(40f, footer.getTranslationX(), 0f);
        last.setVisibility(View.INVISIBLE);
        container.updateSmartisanTailTranslation();
        assertEquals(20f, footer.getTranslationX(), 0f);
        last.setVisibility(View.VISIBLE);
        last.setClipToActualHeight(false);
        container.updateSmartisanTailTranslation();
        assertEquals(20f, footer.getTranslationX(), 0f);
        last.setClipToActualHeight(true);
        container.updateSmartisanTailTranslation();
        assertEquals(40f, footer.getTranslationX(), 0f);
        last.resetTranslation();
        assertEquals(0f, footer.getTranslationX(), 0f);
        last.setTranslation(35f);
        group.removeChildNotification(last);
        assertEquals(20f, footer.getTranslationX(), 0f);
        last.setTranslation(90f);
        assertEquals(20f, footer.getTranslationX(), 0f);
        group.removeChildNotification(second);
        group.removeChildNotification(children.get(0));
        assertEquals(0f, footer.getTranslationX(), 0f);
    }

    @Test
    @DisableFlags(android.app.Flags.FLAG_NOTIFICATIONS_REDESIGN_TEMPLATES)
    public void customGroupDragInterpolatesOnlyFirstVisibleChildrenFromEmpty() throws Exception {
        ExpandableNotificationRow group = createNativeGroup(3, true);
        NotificationChildrenContainer container = group.getChildrenContainer();
        var children = container.getAttachedChildren();
        int fullHeight = children.get(0).getShowingLayout().getMinHeight(true);
        int collapsed = container.getCollapsedHeight();
        int tail = mContext.getResources().getDimensionPixelSize(
                R.dimen.smartisan_notification_group_tail_height);
        int goal = collapsed + tail + fullHeight * 2;
        group.setUserLocked(true);
        container.setActualHeight(goal - 1);
        assertEquals((goal - 1 - collapsed) / (float) (goal - collapsed),
                container.getGroupExpandFraction(), .000001f);
        container.setActualHeight(collapsed + (goal - collapsed) / 2);
        float fraction = container.getGroupExpandFraction();
        assertEquals(.5f, fraction, .01f);
        assertEquals((int) (fullHeight * fraction), children.get(0).getActualHeight());
        assertEquals((int) (fullHeight * fraction), children.get(1).getActualHeight());
        assertEquals(fullHeight, children.get(2).getActualHeight());
        assertEquals(4, children.get(0).getPrivateLayout().calculateVisibleType());
        assertEquals(4, children.get(1).getPrivateLayout().calculateVisibleType());
    }

    @Test
    @DisableFlags(android.app.Flags.FLAG_NOTIFICATIONS_REDESIGN_TEMPLATES)
    public void standardGroupDragPreservesForegroundAndFullCardHeightThroughCancellation()
            throws Exception {
        ExpandableNotificationRow group = createNativeGroup(3, false);
        NotificationChildrenContainer container = group.getChildrenContainer();
        var children = container.getAttachedChildren();
        int collapsed = container.getCollapsedHeight();
        int expanded = container.getMaxContentHeight();
        group.setActualHeight(collapsed, false);
        container.updateState(group.getViewState());
        container.applyState();
        group.setUserLocked(true);
        for (int step = 0; step <= 20; step++) {
            int progress = step <= 10 ? step : 20 - step;
            int height = collapsed + (expanded - collapsed) * progress / 10;
            group.setActualHeight(height, false);
            group.getViewState().height = height;
            container.updateState(group.getViewState());
            container.applyState();
            for (var child : children) {
                assertTrue(child.getActualHeight() >= 100);
                assertTrue(child.getViewState().height >= 100);
            }
            assertTrue(children.get(0).getPrivateLayout().calculateVisibleType() != 4);
            assertTrue(children.get(0).getPrivateLayout().getVisibleType() != 4);
            assertEquals(0, children.get(0).getViewState().getYTranslation(), 0f);
        }
        group.setUserLocked(false);
        assertEquals(collapsed, group.getActualHeight());
        assertEquals(0, children.get(0).getPrivateLayout().getVisibleType());
        assertEquals(4, children.get(1).getPrivateLayout().getVisibleType());
    }

    private ExpandableNotificationRow createNativeGroup(int count, boolean custom) throws Exception {
        overrideResource(com.android.internal.R.bool.config_smartisanNotificationTemplatesEnabled,
                true);
        NotificationTestHelper helper = new NotificationTestHelper(
                mContext, mDependency, TestableLooper.get(this));
        helper.setDefaultInflationFlags(NotificationRowContentBinder.FLAG_CONTENT_VIEW_ALL);
        ExpandableNotificationRow group = helper.createGroup(count);
        for (var child : group.getChildrenContainer().getAttachedChildren()) {
            View contracted = child.getPrivateLayout().getContractedChild();
            contracted.setTagInternal(com.android.internal.R.id.smartisan_notification_template,
                    custom ? 0 : 1);
            contracted.layout(0, 0, 400, 100);
            View expanded = child.getPrivateLayout().getExpandedChild();
            if (expanded != null) {
                expanded.setTagInternal(com.android.internal.R.id.smartisan_notification_template,
                        custom ? 0 : 1);
                expanded.layout(0, 0, 400, 100);
            }
            child.setVisibility(View.VISIBLE);
        }
        group.updateChildrenAppearance();
        return group;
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
