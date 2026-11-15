/*
 * Copyright (C) 2021 The Android Open Source Project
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

package com.android.systemui.qs.tileimpl

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.service.quicksettings.Tile
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.TextView
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.res.R

/** SOS grid presentation backed by the platform tile's state and click handling. */
class SmartisanQSTileView(context: Context) : QSTileViewImpl(context) {
    private var smartisanState: QSTile.State? = null
    private val gridLabel: TextView
        get() = getLabel() as TextView

    init {
        applyGridLayout()
        setBackgroundResource(R.drawable.smartisan_qs_tile_bg_toggle_off)
        setPadding(0, 0, 0, 0)
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        applyGridLayout()
        smartisanState?.let { applyAppearance(it) }
    }

    override fun animationsEnabled(): Boolean = false

    override fun handleStateChanged(state: QSTile.State) {
        super.handleStateChanged(state)
        smartisanState = state
        applyAppearance(state)
    }

    private fun applyGridLayout() {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, 0)
        val size = resources.getDimensionPixelSize(R.dimen.smartisan_qs_icon_size)
        (getIcon() as QSIconViewImpl).setIconSize(size)
        getIcon().layoutParams = LayoutParams(size, size)
        val labels = getLabelContainer() as LinearLayout
        labels.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            .apply { topMargin = resources.getDimensionPixelSize(R.dimen.smartisan_qs_label_spacing) }
        labels.gravity = Gravity.CENTER
        gridLabel.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        gridLabel.gravity = Gravity.CENTER
        gridLabel.maxLines = 1
        gridLabel.ellipsize = TextUtils.TruncateAt.END
        gridLabel.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            resources.getDimension(R.dimen.smartisan_qs_label_size),
        )
        secondaryLabel.visibility = View.GONE
        sideView.visibility = View.GONE
    }

    private fun applyAppearance(state: QSTile.State) {
        val active = state.state == Tile.STATE_ACTIVE
        val tint = when {
            state.state == Tile.STATE_UNAVAILABLE || state.disabledByPolicy ->
                R.color.smartisan_qs_tile_unavailable
            active -> R.color.smartisan_qs_tile_active
            else -> R.color.smartisan_qs_tile_inactive
        }
        setBackgroundResource(
            when {
                !active -> R.drawable.smartisan_qs_tile_bg_toggle_off
                state.spec == "airplane" -> R.drawable.smartisan_qs_airplane_tile_bg_toggle_on
                else -> R.drawable.smartisan_qs_tile_bg_toggle_on
            }
        )
        setPadding(0, 0, 0, 0)
        val color = context.getColor(tint)
        gridLabel.setTextColor(color)
        (getIcon().iconView as ImageView).imageTintList = ColorStateList.valueOf(color)
        secondaryLabel.visibility = View.GONE
        sideView.visibility = View.GONE
    }
}
