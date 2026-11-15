/*
 * Copyright (C) 2019 The Android Open Source Project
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

package com.android.systemui.shade;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.widget.FrameLayout;
import android.widget.TextClock;

import com.android.systemui.res.R;

/** The shared SOS clock and date, drawn independently of the QS and notification content. */
public final class SmartisanShadeHeader extends FrameLayout {
    private final Rect mRevealBounds = new Rect();
    private TextClock mDate;

    public SmartisanShadeHeader(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mDate = requireViewById(R.id.smartisan_shade_date);
        updateDateFormat();
    }

    @Override
    protected void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        updateDateFormat();
    }

    void setReveal(float reveal, int panelHeight) {
        if (reveal <= 0f) {
            setVisibility(INVISIBLE);
            return;
        }
        setVisibility(VISIBLE);
        final int bottom = Math.round(panelHeight * reveal);
        if (bottom >= getHeight()) {
            setClipBounds(null);
        } else {
            mRevealBounds.set(0, 0, getWidth(), bottom);
            setClipBounds(mRevealBounds);
        }
    }

    private void updateDateFormat() {
        String pattern = DateFormat.getBestDateTimePattern(
                getResources().getConfiguration().getLocales().get(0), "EMMMd");
        mDate.setFormat12Hour(pattern);
        mDate.setFormat24Hour(pattern);
    }
}
