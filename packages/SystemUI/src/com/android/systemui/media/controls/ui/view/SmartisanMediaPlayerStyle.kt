/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.media.controls.ui.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.graphics.Typeface
import android.graphics.Outline
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import android.widget.ImageView
import androidx.constraintlayout.widget.ConstraintLayout
import com.android.systemui.res.R
import com.android.systemui.util.animation.TransitionViewState
import com.android.systemui.util.animation.WidgetState
import kotlin.math.roundToInt
import kotlin.math.min

/** Original SOS media geometry applied to the existing media-session player. */
object SmartisanMediaPlayerStyle {
    @JvmStatic
    fun isEnabled(context: Context): Boolean =
        context.resources.getBoolean(R.bool.config_smartisanStatusBar)

    @JvmStatic
    fun artworkSize(context: Context): Int = dp(context, 36f)

    @JvmStatic
    fun roundedIcon(icon: Icon?): Icon? {
        if (icon == null || icon.type != Icon.TYPE_BITMAP) return icon
        val bitmap = icon.bitmap ?: return icon
        val source = if (bitmap.config == Bitmap.Config.HARDWARE)
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return icon else bitmap
        val rounded = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val bounds = Rect(0, 0, source.width, source.height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        Canvas(rounded).apply {
            drawRoundRect(RectF(bounds), 9f, 9f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            drawBitmap(source, bounds, bounds, paint)
        }
        return Icon.createWithBitmap(rounded)
    }

    private fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    fun initialize(holder: MediaViewHolder) {
        val context = holder.player.context
        if (!isEnabled(context)) return
        holder.gutsViewHolder.useSmartisanColors = true
        holder.player.setBackgroundResource(R.drawable.smartisan_notification_material_bg)
        holder.player.backgroundTintList = null
        holder.player.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height,
                    context.resources.getDimension(R.dimen.smartisan_notification_corner_radius))
            }
        }
        holder.albumView.background = null
        holder.albumView.clipToOutline = false
        holder.albumView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        holder.titleText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f)
        holder.titleText.setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
        holder.artistText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
        holder.titleText.setSingleLine(true)
        holder.artistText.setSingleLine(true)
        holder.titleText.ellipsize = TextUtils.TruncateAt.MARQUEE
        holder.artistText.ellipsize = TextUtils.TruncateAt.MARQUEE
        holder.titleText.isHorizontalFadingEdgeEnabled = true
        holder.artistText.isHorizontalFadingEdgeEnabled = true
        for (id in MediaViewHolder.genericButtonIds + semanticButtons) {
            holder.getAction(id).setPadding(0, 0, 0, 0)
            holder.getAction(id).background = null
        }
        holder.seamless.background = null
        holder.seamless.setPadding(0, 0, 0, 0)
        (holder.seamless as? LinearLayout)?.gravity = Gravity.CENTER
        holder.seamlessButton.background = null
        holder.seamlessButton.setPadding(0, 0, 0, 0)
        (holder.seamlessButton as? LinearLayout)?.gravity = Gravity.CENTER
        holder.seamlessButton.layoutParams = holder.seamlessButton.layoutParams.apply {
            width = ViewGroup.LayoutParams.MATCH_PARENT
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
        holder.seamlessText.visibility = View.GONE
        holder.player.addView(ImageView(context).apply {
            id = R.id.smartisan_media_divider
            setBackgroundColor(0x14000000)
            visibility = View.GONE
            layoutParams = ConstraintLayout.LayoutParams(0, 2).apply {
                leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            }
        })
    }

    private val semanticButtons = setOf(R.id.actionPrev, R.id.actionPlayPause, R.id.actionNext)

    /** Keeps bound actions and their callbacks, and replaces only their measured presentation. */
    fun apply(context: Context, state: TransitionViewState, expanded: Boolean, guts: Boolean) {
        if (!isEnabled(context)) return
        val divider = state.widgetStates.getOrPut(R.id.smartisan_media_divider) { WidgetState() }
        divider.gone = true
        divider.alpha = 0f
        if (guts) {
            for (id in MediaViewHolder.backgroundIds) {
                state.widgetStates[id]?.apply { gone = true; alpha = 0f }
            }
            return
        }
        val width = state.measureWidth
        val height = dp(context, if (expanded) 100f else 60f)
        state.height = height
        state.measureHeight = height
        fun place(id: Int, x: Int, y: Int, w: Int, h: Int, show: Boolean = true) {
            val item = state.widgetStates[id] ?: return
            item.x = x.toFloat()
            item.y = y.toFloat()
            item.width = w.coerceAtLeast(0)
            item.height = h.coerceAtLeast(0)
            item.measureWidth = item.width
            item.measureHeight = item.height
            item.gone = !show
            item.alpha = if (show) 1f else 0f
            item.scale = 1f
        }
        fun hide(id: Int) = place(id, 0, 0, 0, 0, false)
        val semantic = semanticButtons.any {
            state.widgetStates[it]?.let { item -> !item.gone && item.alpha > 0f } == true
        }
        val order = if (semantic) listOf(R.id.action0, R.id.actionPrev, R.id.actionPlayPause,
            R.id.actionNext, R.id.action1) else MediaViewHolder.genericButtonIds.toList()
        val visible = order.filter {
            state.widgetStates[it]?.let { item -> !item.gone && item.alpha > 0f } == true
        }
        // The original SystemUI wrapper hides compact actions for expandable media cards.
        val actions = if (expanded) visible else emptyList()
        val hasOutput = expanded && state.widgetStates[R.id.media_seamless]?.gone == false
        val count = actions.size + if (hasOutput) 1 else 0
        val slot = min(dp(context, 48f),
            ((width - dp(context, 72f)).coerceAtLeast(0) / count.coerceAtLeast(1)))
        val inset = min(dp(context, 12f), slot / 4)
        val actionStart = dp(context, 36f)
        val actionWidth = min(dp(context, 36f), (slot - inset).coerceAtLeast(0))
        for (id in MediaViewHolder.genericButtonIds + semanticButtons) {
            val index = actions.indexOf(id)
            if (index < 0) hide(id) else place(id,
                actionStart + index * slot + inset,
                dp(context, 52f), actionWidth, dp(context, 48f))
        }
        val textEnd = width - dp(context, 38f)
        val textStart = dp(context, 60f)
        place(R.id.album_art, dp(context, 12f), dp(context, 12f),
            artworkSize(context), artworkSize(context))
        place(R.id.icon, width - dp(context, 26f), dp(context, 11f),
            dp(context, 14f), dp(context, 14f))
        val titleHeight = state.widgetStates[R.id.header_title]?.measureHeight ?: dp(context, 18f)
        val artistHeight = state.widgetStates[R.id.header_artist]?.measureHeight ?: dp(context, 17f)
        place(R.id.header_title, textStart, dp(context, 9f), textEnd - textStart, titleHeight)
        place(R.id.header_artist, textStart, dp(context, 30.8f), textEnd - textStart, artistHeight)
        if (expanded) {
            place(R.id.smartisan_media_divider, 0, dp(context, 52f), width, 2)
            val outputX = actionStart + actions.size * slot
            place(R.id.media_seamless, outputX, dp(context, 52f), slot,
                dp(context, 48f), hasOutput)
        } else hide(R.id.media_seamless)
        // Original media cards show transport actions without a separate seek/effects strip.
        for (id in intArrayOf(R.id.media_progress_bar, R.id.media_scrubbing_elapsed_time,
            R.id.media_scrubbing_total_time, R.id.media_explicit_indicator,
            R.id.touch_ripple_view, R.id.turbulence_noise_view, R.id.loading_effect_view)) hide(id)
    }
}
