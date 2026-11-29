package com.android.systemui.r1;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.util.Log;
import android.util.TypedValue;
import android.widget.RemoteViews;

/** Reuses the A15 Smartisan notification body; adds only the original right-side eject affordance. */
public final class R1UsbEjectNotification {
    private R1UsbEjectNotification() {}

    public static CharSequence usbTitle(Context context, String description) {
        final int id = context.getResources().getIdentifier("r1_usb_storage_inserted", "string",
                context.getPackageName());
        if (id == 0) return description;
        try {
            return context.getString(id, description);
        } catch (Resources.NotFoundException e) {
            return description;
        }
    }

    public static Notification build(Context context, Notification.Builder builder,
            PendingIntent eject) {
        if (eject == null || !eject.isImmutable()
                || !context.getPackageName().equals(eject.getCreatorPackage())
                || context.checkSelfPermission("android.permission.MOUNT_UNMOUNT_FILESYSTEMS")
                        != PackageManager.PERMISSION_GRANTED) {
            return builder.build();
        }

        try {
            final Resources resources = context.getResources();
            final String own = context.getPackageName();
            final int iconLayout = resources.getIdentifier("r1_usb_eject_action", "layout", own);
            final int iconView = resources.getIdentifier("r1_usb_eject_button", "id", own);
            final int collapsed = resources.getIdentifier(
                    "smartisan_notification_template_material_base", "layout", "android");
            final int expanded = resources.getIdentifier(
                    "smartisan_notification_template_material_big_base", "layout", "android");
            final int expandedText = resources.getIdentifier(
                    "smartisan_notification_template_material_big_text", "layout", "android");
            final int parent = resources.getIdentifier("status_bar_latest_event_content", "id", "android");
            final int body = resources.getIdentifier("notification_main_column", "id", "android");
            if (iconLayout == 0 || iconView == 0 || collapsed == 0
                    || expanded == 0 || expandedText == 0 || parent == 0 || body == 0) {
                Log.w("R1UsbEject", "USB eject affordance unavailable: missing known view resource");
                return builder.build();
            }

            final RemoteViews compactView = builder.createContentView();
            RemoteViews expandedView = builder.createBigContentView();
            if (compactView == null || compactView.getLayoutId() != collapsed
                    || (expandedView != null && expandedView.getLayoutId() != expanded
                            && expandedView.getLayoutId() != collapsed
                            && expandedView.getLayoutId() != expandedText)) {
                Log.w("R1UsbEject", "USB eject affordance unavailable: unsupported notification template");
                return builder.build();
            }
            if (expandedView == null || compactView == expandedView) {
                expandedView = compactView.clone();
            }
            decorate(compactView, own, iconLayout, iconView, parent, body, eject);
            decorate(expandedView, own, iconLayout, iconView, parent, body, eject);
            return builder.setCustomContentView(compactView)
                    .setCustomBigContentView(expandedView).build();
        } catch (Resources.NotFoundException | IllegalArgumentException | SecurityException e) {
            Log.w("R1UsbEject", "USB eject affordance unavailable; browse notice kept", e);
            return builder.setCustomContentView(null).setCustomBigContentView(null).build();
        }
    }

    private static void decorate(RemoteViews card, String owner, int iconLayout, int iconView,
            int parent, int body, PendingIntent eject) {
        final RemoteViews button = new RemoteViews(owner, iconLayout);
        button.setOnClickPendingIntent(iconView, eject);
        card.setViewLayoutMargin(body, RemoteViews.MARGIN_END, 63f, TypedValue.COMPLEX_UNIT_DIP);
        // The app adds only its own right-side button child. Force a clean reinflate on a refresh
        // rather than wiping any pre-existing header/body children or duplicating the control.
        card.addView(parent, button);
        card.addFlags(RemoteViews.FLAG_REAPPLY_DISALLOWED);
    }
}

