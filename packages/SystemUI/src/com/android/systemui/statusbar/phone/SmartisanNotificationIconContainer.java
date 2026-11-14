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
package com.android.systemui.statusbar.phone;

import static com.android.systemui.util.PluralMessageFormaterKt.icuMessageFormat;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;

import androidx.annotation.VisibleForTesting;

import com.android.systemui.res.R;

/** The original SOS number badge in the status-bar icon container's leading padding. */
public class SmartisanNotificationIconContainer extends NotificationIconContainer {
    private static final int[] BACKGROUNDS = {
            R.drawable.smartisan_bg_notification_count_single,
            R.drawable.smartisan_bg_notification_count_double,
            R.drawable.smartisan_bg_notification_count_max
    };
    private final Paint mBitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF mBadgeBounds = new RectF();
    private Bitmap mCountBitmap;
    private int mNotificationCount;

    public SmartisanNotificationIconContainer(Context context, AttributeSet attrs) {
        super(context, attrs);
        setNotificationCountTint(Color.WHITE);
    }

    public void setNotificationCount(int count) {
        count = getResources().getBoolean(R.bool.config_smartisanStatusBar) ? Math.max(0, count) : 0;
        if (mNotificationCount == count) return;
        mNotificationCount = count;
        mCountBitmap = null;
        if (count > 0) {
            int type = count > 99 ? 2 : count > 9 ? 1 : 0;
            Bitmap background = BitmapFactory.decodeResource(getResources(), BACKGROUNDS[type]);
            mCountBitmap = Bitmap.createBitmap(background.getWidth(), background.getHeight(),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(mCountBitmap);
            Rect bounds = new Rect(0, 0, background.getWidth(), background.getHeight());
            canvas.drawBitmap(background, bounds, bounds, null);
            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            text.setColor(Color.TRANSPARENT);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setFakeBoldText(true);
            text.setTextSize(getResources().getDimensionPixelSize(
                    R.dimen.smartisan_notification_text_size));
            int offsetX = type == 2 ? getResources().getDimensionPixelSize(
                    R.dimen.smartisan_notification_offset_x) : 0;
            int offsetY = getResources().getDimensionPixelSize(R.dimen.smartisan_notification_offset_y);
            float x = canvas.getWidth() / 2 - offsetX - 0.5f;
            int baseline = (int) (canvas.getHeight() / 2
                    - (text.descent() + text.ascent()) / 2f + offsetY);
            canvas.drawText(Integer.toString(Math.min(count, 99)), x, baseline, text);
        }
        // NIC only accepts StatusBarIconView children. Reserve badge space outside its icon list.
        setPaddingRelative(mCountBitmap == null ? 0 : mCountBitmap.getWidth() + 6, 0, 0, 0);
        setContentDescription(count == 0 ? null : icuMessageFormat(getResources(),
                R.string.notification_group_overflow_description, count));
        requestLayout();
        invalidate();
    }

    public void setNotificationCountTint(int tint) {
        mBitmapPaint.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
        invalidate();
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int count = mNotificationCount;
        mNotificationCount = -1;
        setNotificationCount(count);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (mCountBitmap != null) {
            int iconSize = getResources().getDimensionPixelSize(
                    R.dimen.smartisan_original_status_bar_icon_size);
            float cellWidth = Math.min(mCountBitmap.getWidth(), Math.max(0, getWidth() - 6));
            float availableHeight = Math.min(iconSize, getHeight());
            float scale = Math.min(1f, Math.min(cellWidth / mCountBitmap.getWidth(),
                    availableHeight / mCountBitmap.getHeight()));
            float width = mCountBitmap.getWidth() * scale;
            float height = mCountBitmap.getHeight() * scale;
            float left = isLayoutRtl() ? getWidth() - cellWidth - 3 : 3;
            left += (cellWidth - width) / 2f;
            float top = (getHeight() - height) / 2f;
            mBadgeBounds.set(left, top, left + width, top + height);
            canvas.drawBitmap(mCountBitmap, null, mBadgeBounds, mBitmapPaint);
        }
        super.dispatchDraw(canvas);
    }

    @VisibleForTesting
    Bitmap getCountBitmap() {
        return mCountBitmap;
    }
}
