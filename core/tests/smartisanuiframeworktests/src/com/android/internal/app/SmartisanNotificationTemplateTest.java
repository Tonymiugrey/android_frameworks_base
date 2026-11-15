/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.widget.TextView;

import androidx.test.annotation.UiThreadTest;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.internal.R;
import com.android.internal.widget.SmartisanosNotificationActionListLayout;
import com.android.internal.util.ContrastColorUtil;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Requires the paired framework implementation and framework resources. */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanNotificationTemplateTest {
    private Context context(boolean enabled) {
        return SmartisanTestContexts.withFlag(R.bool.config_smartisanNotificationTemplatesEnabled,
                enabled, android.R.style.Theme_DeviceDefault_Light);
    }

    private Notification.Builder builder(Context context) {
        return new Notification.Builder(context, "template-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("通知标题")
                .setContentText("通知正文")
                .setShowWhen(true)
                .setWhen(1700000000000L)
                .addAction(new Notification.Action.Builder(null, "打开", null).build());
    }

    private View inflate(RemoteViews views, Context context) {
        assertNotNull(views);
        View result = views.apply(context, null);
        int width = Math.round(360 * context.getResources().getDisplayMetrics().density);
        int height = Math.round(373 * context.getResources().getDisplayMetrics().density);
        result.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        result.layout(0, 0, result.getMeasuredWidth(), result.getMeasuredHeight());
        assertTrue(result.getMeasuredHeight() > 0);
        return result;
    }

    @Test
    @UiThreadTest
    public void expandedTemplatesInflateWithTheirContentAndActions() {
        Context context = context(true);
        Notification.Builder builder = builder(context);
        View basic = inflate(builder.createBigContentView(), context);
        assertTrue(basic.findViewById(R.id.alternate_expand_target)
                instanceof android.widget.ImageView);
        assertEquals("big", basic.getTag());
        assertEquals(View.VISIBLE, basic.findViewById(R.id.actions).getVisibility());

        Notification.BigTextStyle textStyle = new Notification.BigTextStyle()
                .bigText("展开后的完整长文本");
        builder.setStyle(textStyle);
        View bigText = inflate(builder.createBigContentView(), context);
        assertEquals("bigText", bigText.getTag());
        assertEquals("展开后的完整长文本",
                ((TextView) bigText.findViewById(R.id.big_text)).getText().toString());

        float density = context.getResources().getDisplayMetrics().density;
        assertTrue(bigText.findViewById(R.id.notification_main_column).getMeasuredHeight()
                >= Math.round(39 * density));
        textStyle.setSummaryText("展开附加说明");
        View withSummary = inflate(builder.createBigContentView(), context);
        assertEquals("展开附加说明",
                ((TextView) withSummary.findViewById(R.id.text2)).getText().toString());

        builder.setStyle(new Notification.InboxStyle().addLine("第一条").addLine("第二条"));
        View inbox = inflate(builder.createBigContentView(), context);
        assertEquals("inbox", inbox.getTag());
        TextView inboxLine = inbox.findViewById(R.id.inbox_text1);
        assertEquals("第二条", inboxLine.getText().toString());
        assertEquals(0xff9a9a9a, inboxLine.getCurrentTextColor());

        Bitmap picture = Bitmap.createBitmap(400, 240, Bitmap.Config.ARGB_8888);
        builder.setContentText(null).setStyle(new Notification.BigPictureStyle()
                .bigPicture(picture).setSummaryText("图片摘要"));
        View bigPicture = inflate(builder.createBigContentView(), context);
        assertEquals("bigPicture", bigPicture.getTag());
        assertEquals(View.VISIBLE, bigPicture.findViewById(R.id.line3).getVisibility());
        assertEquals("图片摘要",
                ((TextView) bigPicture.findViewById(R.id.text)).getText().toString());
        assertTrue(bigPicture.findViewById(R.id.big_picture).getHeight() > 0);
    }

    @Test
    @UiThreadTest
    public void reapplyClearsSubtextAndProgressAndKeepsTextReadable() {
        Context context = context(true);
        Notification.Builder builder = builder(context).setSubText("附加说明");
        View view = inflate(builder.createContentView(), context);
        assertEquals(View.VISIBLE, view.findViewById(R.id.text2).getVisibility());
        builder.setSubText(null).setProgress(100, 40, false);
        builder.createContentView().reapply(context, view);
        assertEquals(View.GONE, view.findViewById(R.id.text2).getVisibility());
        ProgressBar progress = view.findViewById(R.id.progress);
        assertEquals(40, progress.getProgress());
        builder.setProgress(0, 0, false).setContentText(null).setShowWhen(false);
        builder.createContentView().reapply(context, view);
        assertEquals(View.GONE, progress.getVisibility());
        assertEquals(View.GONE, view.findViewById(R.id.line3).getVisibility());
        assertEquals(View.GONE, view.findViewById(R.id.time).getVisibility());
        assertEquals(0x99000000, ((TextView) view.findViewById(R.id.title)).getCurrentTextColor());
    }

    private void layoutActions(View actions, int width, int maxHeight) {
        actions.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        actions.layout(0, 0, actions.getMeasuredWidth(), actions.getMeasuredHeight());
    }

    @Test
    @UiThreadTest
    public void actionCellsKeepOriginalGeometryAndPlatformChildContract() {
        Context context = context(true);
        Intent intent = new Intent(context, SmartisanScrollTestActivity.class)
                .setAction("notification-action-test");
        PendingIntent pending = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            Notification.Builder builder = new Notification.Builder(context, "template-test")
                    .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("动作通知")
                    .addAction(new Notification.Action.Builder(null, "第一项", pending).build())
                    .addAction(new Notification.Action.Builder(null, "第二项", null).build())
                    .addAction(new Notification.Action.Builder(null, "第三项", pending).build());
            View view = inflate(builder.createBigContentView(), context);
            SmartisanosNotificationActionListLayout actions = view.findViewById(R.id.actions);
            assertEquals(3, actions.getChildCount());
            int width = actions.getWidth();
            int expected = (width - 4) / 3;
            for (int i = 0; i < 3; i++) {
                assertTrue(actions.getChildAt(i) instanceof android.widget.Button);
                assertEquals(expected, actions.getChildAt(i).getWidth());
            }
            assertEquals(2, actions.getChildAt(1).getLeft() - actions.getChildAt(0).getRight());
            assertEquals(0x9a000000, ((TextView) actions.getChildAt(0)).getCurrentTextColor());
            assertEquals(0xff555555, ((TextView) actions.getChildAt(1)).getCurrentTextColor());
            assertEquals(0.5f, actions.getChildAt(1).getAlpha(), 0f);
            float density = context.getResources().getDisplayMetrics().density;
            int normalHeight = Math.round(48 * density);
            assertEquals(normalHeight, actions.getHeight());
            assertEquals(View.VISIBLE,
                    view.findViewById(R.id.smartisan_notification_action_divider).getVisibility());

            actions.getChildAt(1).setVisibility(View.GONE);
            actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            layoutActions(actions, width, normalHeight * 3);
            assertEquals((width - 2) / 2, actions.getChildAt(0).getWidth());
            assertEquals(2, actions.getChildAt(0).getLeft() - actions.getChildAt(2).getRight());
            actions.setEmphasizedMode(true);
            assertTrue(actions.getExtraMeasureHeight() > 0);
            layoutActions(actions, width, normalHeight * 3);
            actions.setEmphasizedMode(false);
            layoutActions(actions, width, normalHeight * 3);
            assertEquals(normalHeight, actions.getHeight());
            assertEquals(0, actions.getExtraMeasureHeight());

            int appColor = 0xffbb0000;
            builder.setColor(appColor);
            View colored = inflate(builder.createBigContentView(), context);
            SmartisanosNotificationActionListLayout coloredActions = colored.findViewById(R.id.actions);
            boolean tinted = context.getResources().getBoolean(
                    R.bool.config_tintNotificationActionButtons);
            int contrastColor = ContrastColorUtil.resolveContrastColor(context, appColor,
                    android.graphics.Color.WHITE, false);
            assertEquals(tinted ? contrastColor : 0x9a000000,
                    ((TextView) coloredActions.getChildAt(0)).getCurrentTextColor());
            assertEquals(tinted ? contrastColor : 0xff555555,
                    ((TextView) coloredActions.getChildAt(1)).getCurrentTextColor());

            builder.setFullScreenIntent(pending, true);
            View emphasized = inflate(builder.createBigContentView(), context);
            assertTrue(emphasized.findViewById(R.id.action0)
                    instanceof com.android.internal.widget.EmphasizedNotificationButton);
        } finally {
            pending.cancel();
        }
    }

    @Test
    @UiThreadTest
    public void increasedBigTextHeadsUpKeepsPlatformLayoutAndRestoresBuilderContext() {
        Context enabled = context(true);
        Context disabled = context(false);
        Notification.Builder nativeBuilder = builder(enabled)
                .setStyle(new Notification.BigTextStyle().bigText("长文本横幅"));
        Notification.Builder platformBuilder = builder(disabled)
                .setStyle(new Notification.BigTextStyle().bigText("长文本横幅"));
        RemoteViews headsUp = nativeBuilder.createHeadsUpContentView(true);
        assertEquals(platformBuilder.createHeadsUpContentView(true).getLayoutId(),
                headsUp.getLayoutId());
        assertTrue(headsUp.getLayoutId() != R.layout.smartisan_notification_template_material_big_text);
        assertEquals(R.layout.smartisan_notification_template_material_big_text,
                nativeBuilder.createBigContentView().getLayoutId());
    }

    @Test
    @UiThreadTest
    public void mediaTemplatesPreserveArtworkControlsAndHeadsUpBoundary() {
        Context context = context(true);
        Bitmap artwork = Bitmap.createBitmap(36, 36, Bitmap.Config.ARGB_8888);
        artwork.eraseColor(android.graphics.Color.RED);
        Notification.Builder nativeBuilder = new Notification.Builder(context, "media-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setLargeIcon(artwork)
                .setContentTitle("歌曲标题")
                .setContentText("艺术家")
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0));
        for (int index = 0; index < 5; index++) {
            nativeBuilder.addAction(new Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(context,
                            android.R.drawable.ic_media_play), "播放", null).build());
        }
        RemoteViews compactViews = nativeBuilder.createContentView();
        assertEquals(R.layout.smartisan_notification_template_material_media,
                compactViews.getLayoutId());
        View compact = inflate(compactViews, context);
        assertEquals("media", compact.getTag());
        assertEquals(View.VISIBLE, compact.findViewById(R.id.action0).getVisibility());
        assertEquals(View.GONE, compact.findViewById(R.id.action1).getVisibility());
        float density = context.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(172f * density),
                ((android.view.ViewGroup.MarginLayoutParams) compact.findViewById(
                        R.id.notification_main_column).getLayoutParams()).getMarginEnd());
        android.graphics.drawable.Drawable cover = ((android.widget.ImageView)
                compact.findViewById(R.id.icon)).getDrawable();
        assertTrue(cover instanceof android.graphics.drawable.BitmapDrawable);
        assertEquals(android.graphics.Color.RED,
                ((android.graphics.drawable.BitmapDrawable) cover).getBitmap().getPixel(18, 18));
        nativeBuilder.setShowWhen(true).setWhen(1700000000000L).setSubText("专辑信息")
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2));
        View multipleActions = inflate(nativeBuilder.createContentView(), context);
        assertEquals(View.VISIBLE, multipleActions.findViewById(R.id.time).getVisibility());
        assertEquals("艺术家", ((TextView) multipleActions.findViewById(R.id.text2))
                .getText().toString());
        assertEquals("专辑信息", ((TextView) multipleActions.findViewById(R.id.text))
                .getText().toString());
        nativeBuilder.setSubText(null);
        View expanded = inflate(nativeBuilder.createBigContentView(), context);
        assertEquals("bigMediaNarrow", expanded.getTag());
        assertEquals(Math.round(100f * density), expanded.getMeasuredHeight());
        View lastAction = expanded.findViewById(R.id.action4);
        assertEquals(View.VISIBLE, lastAction.getVisibility());
        assertEquals(Math.round(36f * density), lastAction.getMeasuredWidth());
        assertEquals(Math.round(48f * density), lastAction.getMeasuredHeight());
        android.graphics.ColorFilter filter = ((android.widget.ImageView) lastAction)
                .getDrawable().getColorFilter();
        assertTrue(filter instanceof android.graphics.PorterDuffColorFilter);
        assertEquals(0xa3202124, ((android.graphics.PorterDuffColorFilter) filter).getColor());
        Notification.Builder platform = new Notification.Builder(context(false), "media-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setStyle(new Notification.MediaStyle());
        assertTrue(platform.createContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_media);
        assertEquals(platform.createHeadsUpContentView().getLayoutId(),
                nativeBuilder.createHeadsUpContentView().getLayoutId());
    }


    @Test
    @UiThreadTest
    public void messagingCompactUsesLatestIncomingAndKeepsExpandedAndHeadsUpContracts() {
        Context context = context(true);
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person sender = new android.app.Person.Builder().setName("联系人").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(user)
                .addMessage("收到的内容", 1, sender)
                .addMessage("发出的内容", 2, (android.app.Person) null);
        Notification.Builder nativeBuilder = new Notification.Builder(context, "message-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style);
        View compact = inflate(nativeBuilder.createContentView(), context);
        assertEquals("base", compact.getTag());
        assertEquals("联系人", ((TextView) compact.findViewById(R.id.title)).getText().toString());
        assertEquals("收到的内容", ((TextView) compact.findViewById(R.id.text)).getText().toString());
        style.setConversationTitle("群聊");
        View group = inflate(nativeBuilder.createContentView(), context);
        assertEquals("群聊", ((TextView) group.findViewById(R.id.title)).getText().toString());
        String groupText = ((TextView) group.findViewById(R.id.text)).getText().toString();
        assertTrue(groupText.contains("联系人"));
        assertTrue(groupText.contains("收到的内容"));
        assertEquals(R.layout.smartisan_notification_template_material_messaging,
                nativeBuilder.createBigContentView().getLayoutId());
        assertTrue(inflate(nativeBuilder.createHeadsUpContentView(), context)
                instanceof com.android.internal.widget.MessagingLayout);
        Notification.Builder disabled = new Notification.Builder(context(false), "message-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setStyle(new Notification.MessagingStyle(user).addMessage("消息", 1, sender));
        assertTrue(disabled.createContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_base);
        nativeBuilder.setStyle(new Notification.MessagingStyle(user));
        View empty = inflate(nativeBuilder.createContentView(), context);
        assertEquals(View.GONE, empty.findViewById(R.id.title).getVisibility());
    }


    @Test
    @UiThreadTest
    public void expandedTextMessagesUseSevenBoundedRowsAndReapplyClearsOldContent() {
        Context context = context(true);
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person sender = new android.app.Person.Builder().setName("联系人").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(user);
        for (int index = 0; index < 8; index++) {
            style.addMessage("消息" + index + " 长内容用于检查换行和最大高度", index, sender);
        }
        Notification.Builder builder = new Notification.Builder(context, "message-expanded")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style);
        View expanded = inflate(builder.createBigContentView(), context);
        assertEquals("messaging", expanded.getTag());
        assertTrue(!(expanded instanceof com.android.internal.widget.MessagingLayout));
        assertTrue(((TextView) expanded.findViewById(R.id.inbox_text0)).getText()
                .toString().contains("消息1"));
        assertTrue(((TextView) expanded.findViewById(R.id.inbox_text6)).getText()
                .toString().contains("消息7"));
        assertTrue(expanded.findViewById(R.id.notification_messaging).getMeasuredHeight()
                <= Math.round(165f * context.getResources().getDisplayMetrics().density));
        builder.setStyle(new Notification.MessagingStyle(user).addMessage("新消息", 9, sender));
        builder.createBigContentView().reapply(context, expanded);
        assertEquals(View.GONE, expanded.findViewById(R.id.inbox_text6).getVisibility());
        assertEquals("", ((TextView) expanded.findViewById(R.id.inbox_text6)).getText().toString());
        Notification.MessagingStyle imageStyle = new Notification.MessagingStyle(user)
                .addMessage(new Notification.MessagingStyle.Message("图片", 10, sender)
                        .setData("image/png", android.net.Uri.parse("content://test/image")));
        builder.setStyle(imageStyle);
        assertTrue(builder.createBigContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_messaging);
        builder.setStyle(new Notification.MessagingStyle(user).addMessage("会话", 11, sender)
                .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL));
        assertTrue(builder.createBigContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_messaging);
    }


    @Test
    @UiThreadTest
    public void complexMessagingUsesOriginalLightPaletteAndHeadsUpKeepsPlatformPalette() {
        android.content.res.Configuration nightConfig = new android.content.res.Configuration(
                context(true).getResources().getConfiguration());
        nightConfig.uiMode = (nightConfig.uiMode
                & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                | android.content.res.Configuration.UI_MODE_NIGHT_YES;
        Context enabled = SmartisanTestContexts.withFlag(
                R.bool.config_smartisanNotificationTemplatesEnabled, true,
                android.R.style.Theme_DeviceDefault_Light, nightConfig);
        Context disabled = SmartisanTestContexts.withFlag(
                R.bool.config_smartisanNotificationTemplatesEnabled, false,
                android.R.style.Theme_DeviceDefault_Light, nightConfig);
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person sender = new android.app.Person.Builder().setName("联系人").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(user)
                .addMessage("当前消息", 2, sender)
                .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL);
        Notification.Builder nativeBuilder = new Notification.Builder(enabled, "complex-message")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style);
        com.android.internal.widget.ConversationLayout conversation =
                (com.android.internal.widget.ConversationLayout)
                        inflate(nativeBuilder.createBigContentView(), enabled);
        assertEquals(0x66000000, ((TextView) conversation.findViewById(
                R.id.conversation_text)).getCurrentTextColor());
        TextView message = (TextView) conversation.getMessagingGroups().get(0)
                .getMessageContainer().getChildAt(0);
        assertEquals(0x66000000, message.getCurrentTextColor());
        Notification.Builder platformBuilder = new Notification.Builder(disabled, "complex-message")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setStyle(new Notification.MessagingStyle(user).addMessage("当前消息", 2, sender)
                        .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL));
        View nativeHeadsUp = inflate(nativeBuilder.createHeadsUpContentView(), enabled);
        View platformHeadsUp = inflate(platformBuilder.createHeadsUpContentView(), disabled);
        assertEquals(((TextView) platformHeadsUp.findViewById(R.id.conversation_text))
                .getCurrentTextColor(), ((TextView) nativeHeadsUp.findViewById(
                        R.id.conversation_text)).getCurrentTextColor());
        nativeBuilder.setStyle(new Notification.MessagingStyle(user)
                .addMessage("当前", 2, sender)
                .addHistoricMessage(new Notification.MessagingStyle.Message("历史", 1, sender)));
        com.android.internal.widget.MessagingLayout history =
                (com.android.internal.widget.MessagingLayout)
                        inflate(nativeBuilder.createBigContentView(), enabled);
        assertEquals(0x66000000, ((TextView) history.getMessagingGroups().get(0)
                .getMessageContainer().getChildAt(0)).getCurrentTextColor());
        nativeBuilder.setStyle(new Notification.BigTextStyle().bigText("普通长文本"))
                .setContentTitle("标题");
        assertEquals(0x99000000, ((TextView) inflate(nativeBuilder.createBigContentView(), enabled)
                .findViewById(R.id.title)).getCurrentTextColor());
    }


    @Test
    @UiThreadTest
    public void conversationGeometryMatchesOriginalStatesAndRestoresPlatformDimensions() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person first = new android.app.Person.Builder().setName("甲").build();
        android.app.Person second = new android.app.Person.Builder().setName("乙").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(user)
                .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL)
                .setGroupConversation(true).setConversationTitle("群聊")
                .addMessage("第一条", 1, first).addMessage("第二条", 2, second);
        Notification.Builder builder = new Notification.Builder(context, "conversation-geometry")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style);
        com.android.internal.widget.ConversationLayout view =
                (com.android.internal.widget.ConversationLayout)
                        inflate(builder.createBigContentView(), context);
        View facePile = view.findViewById(R.id.conversation_face_pile);
        assertEquals(View.VISIBLE, facePile.getVisibility());
        assertEquals(Math.round(36f * density), facePile.getLayoutParams().width);
        assertEquals(Math.round(25f * density), view.findViewById(
                R.id.conversation_face_pile_bottom).getLayoutParams().width);
        android.widget.FrameLayout.LayoutParams badge =
                (android.widget.FrameLayout.LayoutParams) view.findViewById(
                        R.id.conversation_icon_badge).getLayoutParams();
        assertEquals(Math.round(18f * density), badge.topMargin);
        assertEquals(Math.round(18f * density), badge.getMarginStart());
        assertEquals(Math.round(17f * density), view.findViewById(
                R.id.notification_messaging).getPaddingTop());
        assertEquals(Math.round(9f * density), view.findViewById(
                R.id.conversation_icon_container).getPaddingTop());
        assertEquals(Math.round(16f * density), view.findViewById(
                R.id.conversation_header).getPaddingTop());
        assertEquals(Math.round(38f * density), view.findViewById(
                R.id.conversation_header).getPaddingEnd());
        assertEquals(Math.round(12f * density), view.findViewById(
                R.id.notification_action_list_margin_target).getPaddingEnd());
        assertEquals(Math.round(36f * density), view.getMessagingGroups().get(0)
                .getAvatar().getLayoutParams().width);
        view.setIsCollapsed(true);
        view.setSmartisanGeometryEnabled(true);
        assertEquals(Math.round(52f * density), facePile.getLayoutParams().width);
        assertEquals(Math.round(36f * density), view.findViewById(
                R.id.conversation_face_pile_bottom).getLayoutParams().width);
        assertEquals(Math.round(36f * density), ((android.widget.FrameLayout.LayoutParams)
                view.findViewById(R.id.conversation_icon_badge).getLayoutParams()).topMargin);
        assertEquals(0, view.findViewById(R.id.notification_messaging).getPaddingTop());
        view.setSmartisanGeometryEnabled(false);
        assertEquals(context.getResources().getDimensionPixelSize(R.dimen.conversation_avatar_size),
                facePile.getLayoutParams().width);
        assertEquals(context.getResources().getDimensionPixelSize(R.dimen.messaging_avatar_size),
                view.getMessagingGroups().get(0).getAvatar().getLayoutParams().width);
        assertEquals(android.view.Gravity.BOTTOM | android.view.Gravity.END,
                ((android.widget.FrameLayout.LayoutParams) view.findViewById(
                        R.id.conversation_icon_badge).getLayoutParams()).gravity);
        builder.setStyle(new Notification.MessagingStyle(user)
                .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL)
                .addMessage("单聊", 3, first));
        View single = inflate(builder.createBigContentView(), context);
        assertEquals(Math.round(52f * density), single.findViewById(
                R.id.conversation_icon).getLayoutParams().width);
        style.setShortcutIcon(android.graphics.drawable.Icon.createWithResource(context,
                android.R.drawable.ic_dialog_info));
        builder.setStyle(style);
        View groupIcon = inflate(builder.createBigContentView(), context);
        assertEquals(Math.round(36f * density), groupIcon.findViewById(
                R.id.conversation_icon).getLayoutParams().width);
        assertEquals(Math.round(22f * density), ((android.widget.FrameLayout.LayoutParams)
                groupIcon.findViewById(R.id.conversation_icon_badge).getLayoutParams()).topMargin);
    }


    @Test
    @UiThreadTest
    public void conversationUsesOriginalChevronUnreadBadgeAndActionStrip() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person sender = new android.app.Person.Builder().setName("联系人").build();
        Notification.Builder builder = new Notification.Builder(context, "conversation-controls")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setStyle(new Notification.MessagingStyle(user)
                        .setConversationType(Notification.MessagingStyle.CONVERSATION_TYPE_NORMAL)
                        .addMessage("消息", 1, sender))
                .addAction(new Notification.Action.Builder(null, "回复", null).build());
        com.android.internal.widget.ConversationLayout view =
                (com.android.internal.widget.ConversationLayout)
                        inflate(builder.createBigContentView(), context);
        assertEquals(R.layout.smartisan_notification_template_material_conversation,
                builder.createBigContentView().getLayoutId());
        assertEquals(Math.round(22f * density), view.findViewById(
                R.id.expand_button).getLayoutParams().width);
        assertEquals(Math.round(80f * density), view.findViewById(
                R.id.expand_button_touch_container).getLayoutParams().height);
        assertEquals(Math.round(18f * density), ((android.widget.LinearLayout.LayoutParams)
                view.findViewById(R.id.expand_button).getLayoutParams()).topMargin);
        assertTrue(view.findViewById(R.id.actions)
                instanceof SmartisanosNotificationActionListLayout);
        assertEquals(Math.round(48f * density), view.findViewById(R.id.actions).getMeasuredHeight());
        assertEquals(Math.round(68f * density), view.findViewById(R.id.actions).getPaddingStart());
        view.setUnreadCount(120);
        TextView badge = view.findViewById(R.id.smartisan_conversation_unread_count);
        assertEquals(View.GONE, badge.getVisibility());
        view.setIsCollapsed(true);
        assertEquals(View.VISIBLE, badge.getVisibility());
        assertEquals(ContrastColorUtil.compositeColors(0xa3202124, android.graphics.Color.WHITE),
                badge.getBackgroundTintList().getDefaultColor());
        assertEquals(context.getString(R.string.unread_convo_overflow, 99), badge.getText().toString());
        assertEquals(View.GONE, view.findViewById(R.id.expand_button_number).getVisibility());
        view.setLayoutColor(android.graphics.Color.WHITE);
        assertEquals(android.graphics.Color.BLACK, badge.getCurrentTextColor());
        view.setLayoutColor(android.graphics.Color.BLACK);
        assertEquals(android.graphics.Color.WHITE, badge.getCurrentTextColor());
        view.setIsCollapsed(false);
        assertEquals(View.GONE, badge.getVisibility());
        assertEquals(null, view.findViewById(R.id.expand_button_pill).getBackground());
    }

    @Test
    @UiThreadTest
    public void complexLegacyMessagesKeepImageNodesAndHistoricVisibility() throws Exception {
        Context context = context(true);
        Bitmap bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(android.graphics.Color.BLUE);
        java.io.File image = new java.io.File(context.getCacheDir(), "smartisan-message-image.png");
        try (java.io.FileOutputStream stream = new java.io.FileOutputStream(image)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
        android.app.Person user = new android.app.Person.Builder().setName("我").build();
        android.app.Person sender = new android.app.Person.Builder().setName("联系人").build();
        Notification.Builder builder = new Notification.Builder(context, "message-image-history")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setStyle(new Notification.MessagingStyle(user)
                        .addHistoricMessage(new Notification.MessagingStyle.Message("旧内容", 1, sender))
                        .addMessage(new Notification.MessagingStyle.Message("图片", 2, sender)
                                .setData("image/png", android.net.Uri.fromFile(image))))
                .addAction(new Notification.Action.Builder(null, "操作", null).build());
        assertEquals(R.layout.smartisan_notification_template_material_big_messaging,
                builder.createBigContentView().getLayoutId());
        com.android.internal.widget.MessagingLayout view =
                (com.android.internal.widget.MessagingLayout)
                        inflate(builder.createBigContentView(), context);
        com.android.internal.widget.MessagingGroup group = view.getMessagingGroups().get(0);
        com.android.internal.widget.MessagingMessage historic = group.getMessages().get(0);
        com.android.internal.widget.MessagingMessage current = group.getMessages().get(1);
        assertEquals(View.GONE, historic.getView().getVisibility());
        assertTrue(current instanceof com.android.internal.widget.MessagingImageMessage);
        assertNotNull(((com.android.internal.widget.MessagingImageMessage) current).getDrawable());
        assertEquals(group.getMessageContainer(), current.getView().getParent());
        assertEquals(0, group.findViewById(R.id.message_icon_container).getLayoutParams().width);
        assertEquals(View.GONE, group.getAvatar().getVisibility());
        view.showHistoricMessages(true);
        assertEquals(View.VISIBLE, historic.getView().getVisibility());
        view.showHistoricMessages(false);
        assertEquals(View.GONE, historic.getView().getVisibility());
        assertTrue(view.findViewById(R.id.actions)
                instanceof SmartisanosNotificationActionListLayout);
    }

    @Test
    @UiThreadTest
    public void callTemplatesKeepCallerVerificationAndSystemActions() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        PendingIntent decline = PendingIntent.getBroadcast(context, 41,
                new Intent("com.android.internal.app.TEST_DECLINE"), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent answer = PendingIntent.getBroadcast(context, 42,
                new Intent("com.android.internal.app.TEST_ANSWER"), PendingIntent.FLAG_IMMUTABLE);
        Bitmap avatar = Bitmap.createBitmap(36, 36, Bitmap.Config.ARGB_8888);
        avatar.eraseColor(android.graphics.Color.BLUE);
        android.app.Person caller = new android.app.Person.Builder().setName("来电联系人")
                .setIcon(android.graphics.drawable.Icon.createWithBitmap(avatar)).build();
        Notification.CallStyle style = Notification.CallStyle.forIncomingCall(
                caller, decline, answer).setVerificationText("已验证")
                .setVerificationIcon(android.graphics.drawable.Icon.createWithResource(context,
                        android.R.drawable.ic_dialog_info));
        Notification.Builder builder = new Notification.Builder(context, "template-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style)
                .setFullScreenIntent(answer, true);
        RemoteViews compactViews = builder.createContentView();
        assertEquals(R.layout.smartisan_notification_template_material_call,
                compactViews.getLayoutId());
        View compact = inflate(compactViews, context);
        assertTrue(compact instanceof com.android.internal.widget.CallLayout);
        assertEquals("来电联系人", ((TextView) compact.findViewById(
                R.id.conversation_text)).getText().toString());
        assertEquals("已验证", ((TextView) compact.findViewById(
                R.id.verification_text)).getText().toString());
        assertEquals(View.VISIBLE, compact.findViewById(R.id.verification_icon).getVisibility());
        assertNotNull(((android.widget.ImageView) compact.findViewById(
                R.id.conversation_icon)).getDrawable());
        assertEquals(Math.round(36f * density), compact.findViewById(
                R.id.conversation_icon).getMeasuredWidth());
        Bitmap shownAvatar = ((android.graphics.drawable.BitmapDrawable)
                ((android.widget.ImageView) compact.findViewById(
                        R.id.conversation_icon)).getDrawable()).getBitmap();
        assertEquals(0, android.graphics.Color.alpha(shownAvatar.getPixel(0, 0)));
        assertEquals(android.graphics.Color.BLUE, shownAvatar.getPixel(18, 18));
        assertEquals(android.graphics.Color.BLUE, avatar.getPixel(0, 0));
        assertEquals(0x99000000, ((TextView) compact.findViewById(
                R.id.conversation_text)).getCurrentTextColor());
        assertEquals(0xff9a9a9a, ((TextView) compact.findViewById(
                R.id.text)).getCurrentTextColor());
        RemoteViews expandedViews = builder.createBigContentView();
        assertEquals(R.layout.smartisan_notification_template_material_big_call,
                expandedViews.getLayoutId());
        View expanded = inflate(expandedViews, context);
        android.view.ViewGroup actions = expanded.findViewById(R.id.actions);
        assertTrue(actions instanceof SmartisanosNotificationActionListLayout);
        assertEquals(2, actions.getChildCount());
        assertEquals(Math.round(48f * density), actions.getMeasuredHeight());
        assertEquals(actions.getChildAt(0).getMeasuredWidth(),
                actions.getChildAt(1).getMeasuredWidth());
        Notification notification = builder.build();
        assertEquals(decline, notification.actions[0].actionIntent);
        assertEquals(answer, notification.actions[1].actionIntent);
        assertTrue(builder.createHeadsUpContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_big_call);

        builder.setStyle(Notification.CallStyle.forOngoingCall(caller, decline));
        View ongoing = inflate(builder.createBigContentView(), context);
        assertEquals(1, ((android.view.ViewGroup) ongoing.findViewById(
                R.id.actions)).getChildCount());
        assertEquals(View.GONE, ongoing.findViewById(R.id.verification_text).getVisibility());
        builder.setStyle(Notification.CallStyle.forScreeningCall(caller, decline, answer));
        View screening = inflate(builder.createBigContentView(), context);
        assertEquals(2, ((android.view.ViewGroup) screening.findViewById(
                R.id.actions)).getChildCount());
    }

    @Test
    @UiThreadTest
    public void publicContentHidesPrivateFieldsAndKeepsExplicitPublicVersion() {
        Context context = context(true);
        android.graphics.drawable.Icon privateIcon = android.graphics.drawable.Icon
                .createWithResource(context, android.R.drawable.ic_dialog_info);
        Notification.Builder builder = builder(context).setLargeIcon(privateIcon)
                .setSubText("私密副标题").setContentInfo("私密摘要")
                .setProgress(100, 80, false)
                .setStyle(new Notification.BigTextStyle().bigText("私密长正文"));
        Notification original = builder.build();
        android.os.Bundle extras = original.extras;
        RemoteViews publicViews = builder.makePublicContentView(false);
        assertEquals(R.layout.smartisan_notification_template_material_base,
                publicViews.getLayoutId());
        View publicView = inflate(publicViews, context);
        assertEquals(context.getApplicationInfo().loadLabel(context.getPackageManager()).toString(),
                ((TextView) publicView.findViewById(R.id.title)).getText().toString());
        assertEquals(context.getString(R.string.notification_public_text),
                ((TextView) publicView.findViewById(R.id.text)).getText().toString());
        assertEquals(View.GONE, publicView.findViewById(R.id.line2).getVisibility());
        assertEquals(View.GONE, publicView.findViewById(R.id.progress).getVisibility());
        assertEquals(View.GONE, publicView.findViewById(R.id.right_icon).getVisibility());
        assertEquals(View.VISIBLE, publicView.findViewById(R.id.time).getVisibility());
        assertEquals(R.layout.smartisan_notification_template_material_base,
                builder.makePublicContentView(true).getLayoutId());
        assertTrue(extras == original.extras);
        assertEquals("通知标题", original.extras.getCharSequence(Notification.EXTRA_TITLE));
        assertEquals(privateIcon, original.getLargeIcon());
        assertEquals(1, builder.build().actions.length);
        View privateView = inflate(builder.createBigContentView(), context);
        assertEquals("私密长正文", ((TextView) privateView.findViewById(
                R.id.big_text)).getText().toString());

        builder.setPublicVersion(new Notification.Builder(context, "template-test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("公开标题").setContentText("公开摘要").build());
        View explicitPublic = inflate(builder.makePublicContentView(false), context);
        assertEquals("公开标题", ((TextView) explicitPublic.findViewById(
                R.id.title)).getText().toString());
        assertEquals("公开摘要", ((TextView) explicitPublic.findViewById(
                R.id.text)).getText().toString());
        assertTrue(builder(context(false)).makePublicContentView(false).getLayoutId()
                != R.layout.smartisan_notification_template_material_base);
    }

    @Test
    @UiThreadTest
    public void publicContentFailureRestoresPrivateBuilderState() {
        Context base = context(true);
        boolean[] failPublic = {false};
        android.content.res.Resources resources = new android.content.res.Resources(
                base.getAssets(), base.getResources().getDisplayMetrics(),
                base.getResources().getConfiguration()) {
            @Override
            public boolean getBoolean(int id) throws NotFoundException {
                if (failPublic[0] && id == R.bool.config_smartisanNotificationTemplatesEnabled) {
                    throw new IllegalStateException("public template failure");
                }
                return base.getResources().getBoolean(id);
            }
        };
        Context context = new android.content.ContextWrapper(base) {
            @Override
            public android.content.res.Resources getResources() {
                return resources;
            }
        };
        Notification.Builder builder = builder(context)
                .setLargeIcon(android.graphics.drawable.Icon.createWithResource(context,
                        android.R.drawable.ic_dialog_info))
                .setStyle(new Notification.BigTextStyle().bigText("异常后保留的正文"));
        Notification original = builder.build();
        android.os.Bundle extras = original.extras;
        android.graphics.drawable.Icon icon = original.getLargeIcon();
        failPublic[0] = true;
        try {
            builder.makePublicContentView(false);
            org.junit.Assert.fail("Expected injected public template failure");
        } catch (IllegalStateException expected) {
            assertEquals("public template failure", expected.getMessage());
        } finally {
            failPublic[0] = false;
        }
        assertTrue(extras == original.extras);
        assertEquals(icon, original.getLargeIcon());
        assertEquals(1, builder.build().actions.length);
        View privateView = inflate(builder.createBigContentView(), context);
        assertEquals("异常后保留的正文", ((TextView) privateView.findViewById(
                R.id.big_text)).getText().toString());
    }

    @Test
    @UiThreadTest
    public void customTemplatesKeepContentProgressAndApplicationAttribution() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        RemoteViews custom = new RemoteViews("android", android.R.layout.simple_list_item_1);
        custom.setTextViewText(android.R.id.text1, "应用自定义正文");
        custom.setTextColor(android.R.id.text1, android.graphics.Color.BLUE);
        custom.setOnClickPendingIntent(android.R.id.text1, PendingIntent.getBroadcast(context, 51,
                new Intent("com.android.internal.app.TEST_CUSTOM_CLICK"),
                PendingIntent.FLAG_IMMUTABLE));
        Notification.Builder builder = builder(context).setContentTitle("伪装来源")
                .setCustomContentView(custom).setCustomBigContentView(custom)
                .setProgress(100, 45, false).setStyle(new Notification.DecoratedCustomViewStyle());
        RemoteViews views = builder.createContentView();
        assertEquals(R.layout.smartisan_notification_template_material_base, views.getLayoutId());
        assertTrue(views.hasFlags(RemoteViews.FLAG_REAPPLY_DISALLOWED));
        View view = inflate(views, context);
        assertEquals(builder.loadHeaderAppName(), ((TextView) view.findViewById(
                R.id.title)).getText().toString());
        TextView text = view.findViewById(android.R.id.text1);
        assertEquals("应用自定义正文", text.getText().toString());
        assertEquals(android.graphics.Color.BLUE, text.getCurrentTextColor());
        assertTrue(text.hasOnClickListeners());
        assertEquals(45, ((ProgressBar) view.findViewById(R.id.progress)).getProgress());
        assertEquals(0, view.findViewById(R.id.notification_main_column).getTag(
                R.id.notification_custom_view_index_tag));
        assertEquals(Math.round(12f * density), ((android.view.ViewGroup.MarginLayoutParams)
                view.findViewById(R.id.notification_main_column).getLayoutParams()).getMarginEnd());
        assertEquals(R.layout.smartisan_notification_template_material_big_base,
                builder.createBigContentView().getLayoutId());
        View expanded = inflate(builder.createBigContentView(), context);
        assertEquals("应用自定义正文", ((TextView) expanded.findViewById(
                android.R.id.text1)).getText().toString());
        assertEquals(View.VISIBLE, expanded.findViewById(R.id.actions).getVisibility());
        assertTrue(builder.createHeadsUpContentView().getLayoutId()
                != R.layout.smartisan_notification_template_material_big_base);
        builder.setActions();
        assertEquals(R.layout.smartisan_notification_template_material_base,
                builder.createBigContentView().getLayoutId());
        builder.setStyle(null);
        View minimal = inflate(builder.createContentView(), context);
        assertEquals(builder.loadHeaderAppName(), ((TextView) minimal.findViewById(
                R.id.title)).getText().toString());
        assertEquals("应用自定义正文", ((TextView) inflate(custom, context).findViewById(
                android.R.id.text1)).getText().toString());
    }

    @Test
    @UiThreadTest
    public void decoratedMediaKeepsActionSpaceAndOriginalCustomTextColor() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        RemoteViews custom = new RemoteViews("android", android.R.layout.simple_list_item_1);
        android.text.SpannableString mediaText = new android.text.SpannableString("媒体自定义正文");
        mediaText.setSpan(new android.text.style.ForegroundColorSpan(android.graphics.Color.RED),
                0, mediaText.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        custom.setTextViewText(android.R.id.text1, mediaText);
        custom.setTextColor(android.R.id.text1, android.graphics.Color.BLUE);
        Notification.DecoratedMediaCustomViewStyle style =
                new Notification.DecoratedMediaCustomViewStyle();
        style.setShowActionsInCompactView(0);
        Notification.Builder builder = builder(context).setStyle(style)
                .setCustomContentView(custom).setCustomBigContentView(custom);
        RemoteViews compactViews = builder.createContentView();
        assertEquals(R.layout.smartisan_notification_template_material_media,
                compactViews.getLayoutId());
        View compact = inflate(compactViews, context);
        assertEquals(Math.round(172f * density), ((android.view.ViewGroup.MarginLayoutParams)
                compact.findViewById(R.id.notification_main_column).getLayoutParams())
                .getMarginEnd());
        assertEquals(0x66000000, ((TextView) compact.findViewById(
                android.R.id.text1)).getCurrentTextColor());
        android.text.SpannableString shownText = new android.text.SpannableString(
                ((TextView) compact.findViewById(android.R.id.text1)).getText());
        assertEquals(0, shownText.getSpans(0, shownText.length(),
                android.text.style.ForegroundColorSpan.class).length);
        assertEquals(View.VISIBLE, compact.findViewById(R.id.action0).getVisibility());
        RemoteViews expandedViews = builder.createBigContentView();
        assertEquals(R.layout.smartisan_notification_template_material_big_media,
                expandedViews.getLayoutId());
        View expanded = inflate(expandedViews, context);
        assertEquals(Math.round(12f * density), ((android.view.ViewGroup.MarginLayoutParams)
                expanded.findViewById(R.id.notification_main_column).getLayoutParams())
                .getMarginEnd());
        assertEquals("媒体自定义正文", ((TextView) expanded.findViewById(
                android.R.id.text1)).getText().toString());
        View headsUp = inflate(builder.createHeadsUpContentView(), context);
        assertEquals(android.graphics.Color.BLUE, ((TextView) headsUp.findViewById(
                android.R.id.text1)).getCurrentTextColor());
        assertEquals(android.graphics.Color.BLUE, ((TextView) inflate(custom, context)
                .findViewById(android.R.id.text1)).getCurrentTextColor());
    }

    @Test
    @UiThreadTest
    public void groupHeadersUseOriginalGeometryAndFallbackTitle() {
        Context context = context(true);
        float density = context.getResources().getDisplayMetrics().density;
        Notification.Builder builder = builder(context);
        RemoteViews remote = builder.makeNotificationGroupHeader();
        assertEquals(R.layout.smartisan_notification_template_group_header, remote.getLayoutId());
        remote.setViewVisibility(R.id.expand_button, View.VISIBLE);
        View header = remote.apply(context, null);
        android.view.NotificationHeaderView nativeHeader =
                (android.view.NotificationHeaderView) header;
        nativeHeader.setOnClickListener(v -> {});
        int width = Math.round(360f * density);
        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.round(373f * density),
                        View.MeasureSpec.AT_MOST));
        header.layout(0, 0, width, header.getMeasuredHeight());
        assertTrue(header instanceof android.view.NotificationHeaderView);
        assertEquals(Math.round(60f * density), header.getMeasuredHeight());
        assertEquals("通知标题", ((TextView) header.findViewById(R.id.title)).getText().toString());
        assertEquals(Math.round(36f * density), header.findViewById(R.id.icon).getMeasuredWidth());
        TextView count = header.findViewById(R.id.smartisan_notification_group_count);
        assertEquals(View.GONE, count.getVisibility());
        assertEquals(0x66000000, count.getCurrentTextColor());
        android.view.ViewGroup.MarginLayoutParams description =
                (android.view.ViewGroup.MarginLayoutParams) ((View) count.getParent())
                        .getLayoutParams();
        assertEquals(Math.round(60f * density), description.getMarginStart());
        assertEquals(Math.round(31f * density), description.topMargin);
        count.setVisibility(View.VISIBLE);
        nativeHeader.setExpandOnlyOnButton(true);
        assertTrue(!nativeHeader.isInTouchRect(180f * density, 16f * density));
        assertTrue(nativeHeader.isInTouchRect(header.getWidth() - 20f * density, 16f * density));
        nativeHeader.setExpandOnlyOnButton(false);
        assertTrue(nativeHeader.isInTouchRect(180f * density, 16f * density));
        assertTrue(!nativeHeader.isInTouchRect(180f * density, 45f * density));
        builder.setContentTitle(null);
        View fallback = inflate(builder.makeNotificationGroupHeader(), context);
        assertEquals(builder.loadHeaderAppName(), ((TextView) fallback.findViewById(
                R.id.title)).getText().toString());
        assertEquals(R.layout.smartisan_notification_template_group_header,
                builder.makeLowPriorityContentView(true).getLayoutId());
        assertTrue(builder(context(false)).makeNotificationGroupHeader().getLayoutId()
                != R.layout.smartisan_notification_template_group_header);
    }

}
