/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the specific language governing
 * permissions and limitations under the License.
 */

package com.android.systemui.statusbar;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;

import com.android.systemui.res.R;

import java.util.ArrayList;
import java.util.List;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.widget.TextView;

/** Shows the operator name */
public class OperatorNameView extends TextView {
    private boolean mDemoMode;
    private List<Integer> mSmartisanCarrierIcons = new ArrayList<>();
    private CharSequence mSmartisanCarrierDescription;
    private boolean mSmartisanNotificationsPresent;
    private boolean mSmartisanOngoingActivityPresent;

    public void setSmartisanNotificationsPresent(boolean present) {
        if (mSmartisanNotificationsPresent == present) return;
        mSmartisanNotificationsPresent = present;
        renderSmartisanCarriers();
    }

    public void setSmartisanOngoingActivityPresent(boolean present) {
        if (mSmartisanOngoingActivityPresent == present) return;
        mSmartisanOngoingActivityPresent = present;
        renderSmartisanCarriers();
    }

    void setSmartisanCarriers(List<Integer> icons, CharSequence description) {
        mSmartisanCarrierIcons = new ArrayList<>(icons);
        mSmartisanCarrierDescription = description;
        renderSmartisanCarriers();
    }

    void setCarrierTint(int tint) {
        setTextColor(tint);
        if (getText() instanceof Spanned) {
            Spanned text = (Spanned) getText();
            for (ImageSpan span : text.getSpans(0, text.length(), ImageSpan.class)) {
                span.getDrawable().setTint(tint);
            }
            invalidate();
        }
    }

    private void renderSmartisanCarriers() {
        if (!getResources().getBoolean(R.bool.config_smartisanStatusBar)) return;
        SpannableStringBuilder text = new SpannableStringBuilder();
        if ((mDemoMode || !mSmartisanNotificationsPresent)
                && !mSmartisanOngoingActivityPresent) {
            int size = getResources().getDimensionPixelSize(
                    R.dimen.smartisan_original_status_bar_icon_size);
            for (int resource : mSmartisanCarrierIcons) {
                // Original network_info gives each square icon 6px/7px side margins.
                Drawable icon = new InsetDrawable(getContext().getDrawable(resource).mutate(),
                        6, 0, 7, 0);
                icon.setBounds(0, 0, size + 13, size);
                icon.setTint(getCurrentTextColor());
                text.append(" ", new ImageSpan(icon, ImageSpan.ALIGN_CENTER),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        setPaddingRelative(0, 0, 0, 0);
        setText(text);
        setContentDescription(text.length() == 0 ? null : mSmartisanCarrierDescription);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        renderSmartisanCarriers();
    }

    static int smartisanCarrierIcon(String numeric) {
        if (numeric == null) return 0;
        switch (numeric) {
            case "46000":
            case "46002":
            case "46007":
                return R.drawable.smartisan_original_china_mobile;
            case "46001":
            case "46006":
                return R.drawable.smartisan_original_china_unicom;
            case "46003":
            case "46005":
            case "46011":
                return R.drawable.smartisan_original_china_telecom;
            default:
                return 0;
        }
    }

    public OperatorNameView(Context context) {
        this(context, null);
    }

    public OperatorNameView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OperatorNameView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    void setDemoMode(boolean demoMode) {
        mDemoMode = demoMode;
        renderSmartisanCarriers();
    }

    void update(
            boolean showOperatorName,
            boolean hasMobile,
            boolean airplaneMode,
            OperatorNameViewController.SubInfo sub
    ) {
        setVisibility(showOperatorName ? VISIBLE : GONE);

        if (!hasMobile || airplaneMode) {
            setText(null);
            setVisibility(GONE);
            return;
        }

        if (!mDemoMode) {
            updateText(sub);
        }
    }

    void updateText(OperatorNameViewController.SubInfo subInfo) {
        CharSequence carrierName = null;
        CharSequence displayText = null;
        if (subInfo != null) {
            carrierName = subInfo.getCarrierName();
        }
        if (!TextUtils.isEmpty(carrierName) && subInfo.simReady()) {
            if (subInfo.stateInService()) {
                displayText = carrierName;
            }
        }
        setText(displayText);
    }
}
