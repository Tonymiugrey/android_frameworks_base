/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import android.app.Notification;
import android.content.Context;
import android.view.NotificationHeaderView;
import android.view.View;
import android.widget.TextView;

import com.android.systemui.res.R;

/** Original group descriptions on the platform's real notification header. */
public final class SmartisanNotificationGroupHeader {
    private SmartisanNotificationGroupHeader() {}

    public static boolean bind(Context context, View header, Notification notification, int count,
            boolean expanded) {
        if (header == null) return false;
        TextView countView = header.findViewById(
                com.android.internal.R.id.smartisan_notification_group_count);
        if (countView == null) return false;
        int total = Math.max(0, count);
        countView.setText(context.getResources().getQuantityString(
                R.plurals.smartisan_notification_group_counts, total, total));
        countView.setVisibility(View.VISIBLE);
        if (header instanceof NotificationHeaderView notificationHeader) {
            notificationHeader.setExpandOnlyOnButton(
                    (notification.flags & Notification.FLAG_AUTOGROUP_SUMMARY) == 0);
        }
        updateDescription(context, header, notification, expanded);
        return true;
    }

    public static void updateDescription(Context context, View header, Notification notification,
            boolean expanded) {
        TextView other = header.findViewById(
                com.android.internal.R.id.smartisan_notification_group_other);
        if (other == null) return;
        TextView count = header.findViewById(
                com.android.internal.R.id.smartisan_notification_group_count);
        if (count == null || count.getVisibility() != View.VISIBLE) {
            other.setText(null);
            other.setVisibility(View.GONE);
            return;
        }
        if ((notification.flags & Notification.FLAG_AUTOGROUP_SUMMARY) != 0) {
            other.setText(context.getText(expanded ? R.string.smartisan_notification_group_fold
                    : R.string.smartisan_notification_group_unfold));
        } else if (notification.contentIntent != null || notification.fullScreenIntent != null) {
            other.setText(context.getText(R.string.smartisan_notification_group_details));
        } else {
            other.setText(null);
            other.setVisibility(View.GONE);
            return;
        }
        other.setVisibility(View.VISIBLE);
    }
}
