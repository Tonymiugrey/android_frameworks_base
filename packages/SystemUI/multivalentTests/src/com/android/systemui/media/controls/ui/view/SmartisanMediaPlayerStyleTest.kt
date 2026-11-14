/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.media.controls.ui.view

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.graphics.Color
import android.graphics.drawable.NinePatchDrawable
import android.testing.TestableLooper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.media.controls.ui.animation.ColorSchemeTransition
import com.android.systemui.monet.ColorScheme
import com.android.systemui.res.R
import com.android.systemui.surfaceeffects.ripple.MultiRippleController
import com.android.systemui.surfaceeffects.turbulencenoise.TurbulenceNoiseController
import com.android.systemui.util.animation.MeasurementInput
import com.android.systemui.util.animation.TransitionViewState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock

@SmallTest
@RunWith(AndroidJUnit4::class)
@TestableLooper.RunWithLooper(setAsMainLooper = true)
class SmartisanMediaPlayerStyleTest : SysuiTestCase() {
    @Before
    fun setUp() {
        overrideResource(R.bool.config_smartisanStatusBar, true)
    }

    private fun dp(value: Float) = (value * context.resources.displayMetrics.density + 0.5f).toInt()

    private fun holder() = MediaViewHolder.create(LayoutInflater.from(context), FrameLayout(context))
        .also {
            it.titleText.text = "测试歌曲"
            it.artistText.text = "测试艺术家"
        }

    private fun state(holder: MediaViewHolder, semantic: Boolean, width: Int = dp(400f)):
        TransitionViewState {
        val constraints = ConstraintSet().apply { load(context, R.xml.media_session_expanded) }
        val semantics = setOf(R.id.actionPrev, R.id.actionPlayPause, R.id.actionNext)
        for (id in MediaViewHolder.genericButtonIds + semantics) {
            val visible = if (semantic) id in semantics else id in MediaViewHolder.genericButtonIds
            constraints.setVisibility(id, if (visible) View.VISIBLE else View.GONE)
            constraints.setAlpha(id, if (visible) 1f else 0f)
        }
        constraints.setVisibility(R.id.media_seamless, View.VISIBLE)
        return holder.player.calculateViewState(MeasurementInput(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dp(400f), View.MeasureSpec.AT_MOST)), constraints)
    }

    @Test
    fun nativeCardUsesOriginalCoverTextAndExpandableGeometry() {
        val holder = holder()
        assertTrue(holder.player.background is NinePatchDrawable)
        assertEquals(13.5f * context.resources.displayMetrics.density, holder.titleText.textSize, 0.1f)
        val compact = state(holder, true)
        SmartisanMediaPlayerStyle.apply(context, compact, false, false)
        assertEquals(dp(60f), compact.measureHeight)
        assertEquals(dp(36f), compact.widgetStates.getValue(R.id.album_art).width)
        assertEquals(dp(12f).toFloat(), compact.widgetStates.getValue(R.id.album_art).x, 0f)
        assertTrue(compact.widgetStates.getValue(R.id.actionPlayPause).gone)
        val expanded = state(holder, true)
        SmartisanMediaPlayerStyle.apply(context, expanded, true, false)
        assertEquals(dp(100f), expanded.measureHeight)
        assertEquals(dp(48f).toFloat(), expanded.widgetStates.getValue(R.id.actionPrev).x, 0f)
        assertEquals(dp(52f).toFloat(), expanded.widgetStates.getValue(R.id.actionPlayPause).y, 0f)
        assertEquals(2, expanded.widgetStates.getValue(R.id.smartisan_media_divider).height)
        assertTrue(expanded.widgetStates.getValue(R.id.media_progress_bar).gone)
    }

    @Test
    fun genericControlsFitNarrowWidthAndManagementKeepsItsExistingSpace() {
        val holder = holder()
        val width = dp(240f)
        val expanded = state(holder, false, width)
        SmartisanMediaPlayerStyle.apply(context, expanded, true, false)
        for (id in MediaViewHolder.genericButtonIds + R.id.media_seamless) {
            val widget = expanded.widgetStates.getValue(id)
            assertTrue(widget.x >= 0f)
            assertTrue(widget.x + widget.width <= width)
        }
        val guts = state(holder, false)
        val oldHeight = guts.measureHeight
        SmartisanMediaPlayerStyle.apply(context, guts, true, true)
        assertEquals(oldHeight, guts.measureHeight)
        assertTrue(guts.widgetStates.getValue(R.id.album_art).gone)
        assertTrue(guts.widgetStates.getValue(R.id.smartisan_media_divider).gone)
    }

    @Test
    fun originalPaletteSurvivesArtworkColorChangesAndFlagDisablesTheSkin() {
        val holder = holder()
        val colors = ColorSchemeTransition(context, holder, mock(MultiRippleController::class.java),
            mock(TurbulenceNoiseController::class.java))
        colors.updateColorScheme(ColorScheme(WallpaperColors(Color.valueOf(Color.BLUE), null, null), true))
        assertEquals(0x99000000.toInt(), holder.titleText.currentTextColor)
        assertEquals(0xff9a9a9a.toInt(), holder.artistText.currentTextColor)
        assertEquals(0xa3202124.toInt(), holder.actionPlayPause.imageTintList!!.defaultColor)
        holder.gutsViewHolder.setDismissible(false)
        assertEquals(Color.WHITE, holder.gutsViewHolder.cancelText.currentTextColor)
        holder.gutsViewHolder.setColors(
            ColorScheme(WallpaperColors(Color.valueOf(Color.BLUE), null, null), true))
        assertEquals(0x99000000.toInt(), holder.gutsViewHolder.gutsText.currentTextColor)
        holder.gutsViewHolder.setDismissible(true)
        assertEquals(0x99000000.toInt(), holder.gutsViewHolder.cancelText.currentTextColor)
        overrideResource(R.bool.config_smartisanStatusBar, false)
        val platformHolder = holder()
        assertNull(platformHolder.player.findViewById<View>(R.id.smartisan_media_divider))
        val original = state(platformHolder, true)
        val height = original.measureHeight
        SmartisanMediaPlayerStyle.apply(context, original, true, false)
        assertEquals(height, original.measureHeight)
    }

    @Test
    fun bitmapCornersMatchOriginalSourcePixelsWithoutLargeCoverClipping() {
        val source = Bitmap.createBitmap(36, 36, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.RED)
        val rounded = SmartisanMediaPlayerStyle.roundedIcon(Icon.createWithBitmap(source))!!.bitmap
        assertEquals(Color.RED, source.getPixel(0, 0))
        assertEquals(0, Color.alpha(rounded.getPixel(0, 0)))
        assertEquals(Color.RED, rounded.getPixel(18, 18))
        val resource = Icon.createWithResource(context, android.R.drawable.ic_media_play)
        assertSame(resource, SmartisanMediaPlayerStyle.roundedIcon(resource))
        assertNull(SmartisanMediaPlayerStyle.roundedIcon(null))
        val holder = holder()
        assertNull(holder.albumView.background)
        assertFalse(holder.albumView.clipToOutline)
    }

}
