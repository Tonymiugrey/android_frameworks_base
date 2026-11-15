/* Copyright (C) 2026 Smartisan OS Modern. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.notification.row;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.testing.AndroidTestingRunner;
import android.testing.TestableLooper.RunWithLooper;
import android.util.Xml;
import android.view.View;
import android.widget.ImageView;
import android.widget.RemoteViews;

import androidx.test.filters.SmallTest;

import com.android.systemui.SysuiTestCase;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;

@SmallTest
@RunWith(AndroidTestingRunner.class)
@RunWithLooper(setAsMainLooper = true)
public class SmartisanNotificationInflationCompatibilityTest extends SysuiTestCase {
    @Before
    public void setUpNativeTemplates() {
        mContext.getOrCreateTestableResources().addOverride(
                com.android.internal.R.bool.config_smartisanNotificationTemplatesEnabled, true);
    }

    private Notification.Builder builder() {
        return new Notification.Builder(mContext, "compatibility-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Notification").setContentText("Body");
    }

    private View apply(RemoteViews views) {
        assertNotNull(views);
        SmartisanNotificationInflationCompatibility.install(views);
        return views.apply(mContext, null);
    }

    @Test
    public void basicAndExpandedTemplatesLoadUsingRealRemoteViews() {
        Notification.Builder builder = builder().setStyle(
                new Notification.BigTextStyle().bigText("Expanded body"));
        View basic = apply(builder.createContentView());
        assertTrue(basic.findViewById(com.android.internal.R.id.alternate_expand_target)
                instanceof ImageView);
        assertNotNull(apply(builder.createBigContentView()));
    }

    @Test
    public void groupAndMediaTemplatesLoadUsingRealRemoteViews() {
        assertNotNull(apply(builder().makeNotificationGroupHeader()));
        assertNotNull(apply(builder().makeLowPriorityContentView(true)));
        assertNotNull(apply(builder()
                .addAction(android.R.drawable.ic_media_play, "Play", null)
                .addAction(android.R.drawable.ic_media_pause, "Pause", null)
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0))
                .createBigContentView()));
    }

    @Test
    public void arbitraryXmlKeepsThePlatformRemoteViewsFilter() throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new StringReader("<View xmlns:android=\"http://schemas.android.com/apk/res/android\" "
                + "android:id=\"@android:id/alternate_expand_target\"/>"));
        parser.nextTag();
        assertNull(SmartisanNotificationInflationCompatibility.createReplacement("View", mContext,
                Xml.asAttributeSet(parser)));
        assertNull(SmartisanNotificationInflationCompatibility.createReplacement("android.view.View",
                mContext, Xml.asAttributeSet(parser)));
    }
}
