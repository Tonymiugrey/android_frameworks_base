/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import static org.junit.Assert.*;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.testing.TestableLooper.RunWithLooper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.systemui.SysuiTestCase;
import com.android.systemui.res.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
@RunWithLooper
public class SmartisanNotificationGroupHeaderTest extends SysuiTestCase {
    @Test
    public void totalCountAndAutoGroupDescriptionFollowRealNotificationMetadata() {
        boolean[] foreignResources = {false};
        android.content.Context foreignContext = new android.content.ContextWrapper(mContext) {
            @Override
            public android.content.res.Resources getResources() {
                return foreignResources[0] ? android.content.res.Resources.getSystem()
                        : super.getResources();
            }
        };
        LinearLayout root = new LinearLayout(foreignContext);
        TextView count = new TextView(foreignContext);
        count.setId(com.android.internal.R.id.smartisan_notification_group_count);
        root.addView(count);
        TextView other = new TextView(foreignContext);
        other.setId(com.android.internal.R.id.smartisan_notification_group_other);
        root.addView(other);
        foreignResources[0] = true;
        Notification notification = new Notification();
        notification.contentIntent = PendingIntent.getBroadcast(mContext, 61,
                new Intent("com.android.systemui.TEST_GROUP_DETAILS")
                        .setPackage(mContext.getPackageName()), PendingIntent.FLAG_IMMUTABLE);
        notification.flags |= Notification.FLAG_AUTOGROUP_SUMMARY;
        assertTrue(SmartisanNotificationGroupHeader.bind(mContext, root, notification, 42, false));
        assertEquals(mContext.getResources().getQuantityString(
                R.plurals.smartisan_notification_group_counts, 42, 42), count.getText());
        assertEquals(mContext.getString(R.string.smartisan_notification_group_unfold),
                other.getText());
        SmartisanNotificationGroupHeader.updateDescription(mContext, root, notification, true);
        assertEquals(mContext.getString(R.string.smartisan_notification_group_fold),
                other.getText());
        notification.flags = 0;
        SmartisanNotificationGroupHeader.bind(mContext, root, notification, 2, false);
        assertEquals(mContext.getResources().getQuantityString(
                R.plurals.smartisan_notification_group_counts, 2, 2), count.getText());
        assertEquals(mContext.getString(R.string.smartisan_notification_group_details),
                other.getText());
        notification.fullScreenIntent = notification.contentIntent;
        notification.contentIntent = null;
        SmartisanNotificationGroupHeader.updateDescription(mContext, root, notification, false);
        assertEquals(View.VISIBLE, other.getVisibility());
        notification.fullScreenIntent = null;
        SmartisanNotificationGroupHeader.updateDescription(mContext, root, notification, false);
        assertEquals(View.GONE, other.getVisibility());
    }

    @Test
    public void ordinaryHeadersAndUnboundDescriptionsKeepTheirVisibility() {
        LinearLayout root = new LinearLayout(mContext);
        assertFalse(SmartisanNotificationGroupHeader.bind(mContext, root, new Notification(), 4, false));
        TextView other = new TextView(mContext);
        other.setId(com.android.internal.R.id.smartisan_notification_group_other);
        root.addView(other);
        SmartisanNotificationGroupHeader.updateDescription(mContext, root, new Notification(), false);
        assertEquals(View.GONE, other.getVisibility());
    }
}
