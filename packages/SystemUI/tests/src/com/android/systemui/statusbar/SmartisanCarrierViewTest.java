/* Copyright (C) 2026 Smartisan OS Modern. Licensed under Apache-2.0. */
package com.android.systemui.statusbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.graphics.Color;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.testing.AndroidTestingRunner;
import android.testing.TestableLooper.RunWithLooper;

import androidx.test.filters.SmallTest;

import com.android.systemui.SysuiTestCase;
import com.android.systemui.res.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

@SmallTest
@RunWith(AndroidTestingRunner.class)
@RunWithLooper(setAsMainLooper = true)
public class SmartisanCarrierViewTest extends SysuiTestCase {
    @Test
    public void originalNumericMapCoversAllThreeCarriers() {
        for (String code : new String[] {"46000", "46002", "46007"}) {
            assertEquals(R.drawable.smartisan_original_china_mobile,
                    OperatorNameView.smartisanCarrierIcon(code));
        }
        for (String code : new String[] {"46001", "46006"}) {
            assertEquals(R.drawable.smartisan_original_china_unicom,
                    OperatorNameView.smartisanCarrierIcon(code));
        }
        for (String code : new String[] {"46003", "46005", "46011"}) {
            assertEquals(R.drawable.smartisan_original_china_telecom,
                    OperatorNameView.smartisanCarrierIcon(code));
        }
        assertEquals(0, OperatorNameView.smartisanCarrierIcon("310260"));
        assertEquals(0, OperatorNameView.smartisanCarrierIcon(null));
    }

    @Test
    public void demoCarrierPreviewRestoresNotificationOccupancyOnExit() {
        mContext.getOrCreateTestableResources().addOverride(R.bool.config_smartisanStatusBar, true);
        OperatorNameView view = new OperatorNameView(mContext);
        view.setSmartisanCarriers(Arrays.asList(R.drawable.smartisan_original_china_unicom),
                "Unicom");
        view.setSmartisanNotificationsPresent(true);
        assertEquals(0, view.getText().length());
        view.setDemoMode(true);
        assertEquals(1, view.getText().length());
        view.setSmartisanOngoingActivityPresent(true);
        assertEquals(0, view.getText().length());
        view.setSmartisanOngoingActivityPresent(false);
        view.setDemoMode(false);
        assertEquals(0, view.getText().length());
    }

    @Test
    public void realAssetsKeepOriginalCanvasAndYieldToNotificationsAndOngoingChips() {
        mContext.getOrCreateTestableResources().addOverride(R.bool.config_smartisanStatusBar, true);
        OperatorNameView view = new OperatorNameView(mContext);
        view.setSmartisanCarriers(Arrays.asList(R.drawable.smartisan_original_china_unicom,
                R.drawable.smartisan_original_china_mobile), "Unicom / Mobile");
        Spanned text = (Spanned) view.getText();
        ImageSpan[] icons = text.getSpans(0, text.length(), ImageSpan.class);
        assertEquals(2, icons.length);
        int size = mContext.getResources().getDimensionPixelSize(
                R.dimen.smartisan_original_status_bar_icon_size);
        assertEquals(size + 13, icons[0].getDrawable().getBounds().width());
        assertEquals(size, icons[0].getDrawable().getBounds().height());
        assertNotNull(icons[1].getDrawable());
        view.setCarrierTint(Color.BLACK);
        assertEquals(Color.BLACK, view.getCurrentTextColor());
        view.setSmartisanNotificationsPresent(true);
        assertEquals(0, view.getText().length());
        view.setSmartisanNotificationsPresent(false);
        assertEquals(2, view.getText().length());
        view.setSmartisanOngoingActivityPresent(true);
        assertEquals(0, view.getText().length());
        view.setSmartisanNotificationsPresent(true);
        view.setSmartisanOngoingActivityPresent(false);
        assertEquals(0, view.getText().length());
        view.setSmartisanNotificationsPresent(false);
        assertEquals("Unicom / Mobile", view.getContentDescription());
    }
}
