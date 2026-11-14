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
package com.android.systemui.statusbar.phone

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.testing.TestableLooper.RunWithLooper
import android.view.View.MeasureSpec
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.res.R
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
@RunWithLooper
class SmartisanNotificationIconContainerTest : SysuiTestCase() {
    @Before
    fun setup() {
        overrideResource(R.bool.config_smartisanStatusBar, true)
    }

    @Test
    fun badgeReservesSpaceWithoutAnyIconAndCollapsesAtZero() {
        val view = object : SmartisanNotificationIconContainer(context, null) {
            // NIC skips onDraw in normal rendering; its onDraw contains debug-only outlines.
            fun drawIcons(canvas: Canvas) = super.dispatchDraw(canvas)
        }
        view.setNotificationCount(5)
        val bitmap = view.countBitmap!!
        view.measure(MeasureSpec.makeMeasureSpec(1000, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(100, MeasureSpec.EXACTLY))
        assertThat(view.measuredWidth).isEqualTo(bitmap.width + 6)
        assertThat(view.childCount).isEqualTo(0)
        view.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(100, MeasureSpec.EXACTLY))
        view.layout(0, 0, 0, 100)
        val output = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        view.drawIcons(Canvas(output))
        val pixels = IntArray(100 * 100)
        output.getPixels(pixels, 0, 100, 0, 0, 100, 100)
        assertThat(pixels.any { it != 0 }).isFalse()
        view.setNotificationCount(0)
        view.measure(MeasureSpec.makeMeasureSpec(1000, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(100, MeasureSpec.EXACTLY))
        assertThat(view.measuredWidth).isEqualTo(0)
        assertThat(view.countBitmap).isNull()
    }

    @Test
    fun badgeUsesOriginalBackgroundsAndCutsTransparentNumbers() {
        val view = SmartisanNotificationIconContainer(context, null)
        val cases = listOf(
            9 to R.drawable.smartisan_bg_notification_count_single,
            10 to R.drawable.smartisan_bg_notification_count_double,
            100 to R.drawable.smartisan_bg_notification_count_max,
        )
        for ((count, resource) in cases) {
            view.setNotificationCount(count)
            val background = BitmapFactory.decodeResource(context.resources, resource)
            val bitmap = view.countBitmap!!
            assertThat(bitmap.width).isEqualTo(background.width)
            assertThat(bitmap.height).isEqualTo(background.height)
            var removedAlpha = 0L
            for (y in 0 until bitmap.height) {
                for (x in 0 until bitmap.width) {
                    removedAlpha += (background.getPixel(x, y) ushr 24) -
                        (bitmap.getPixel(x, y) ushr 24)
                }
            }
            assertThat(removedAlpha).isGreaterThan(0L)
        }
    }
}
