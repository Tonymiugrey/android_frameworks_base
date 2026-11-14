/*
 * Copyright (C) 2022 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.wifi.ui.view

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.MutableStateFlow
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import com.android.settingslib.flags.Flags.newStatusBarIcons
import com.android.systemui.res.R
import com.android.systemui.statusbar.StatusBarIconView
import com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView
import com.android.systemui.statusbar.pipeline.wifi.ui.binder.WifiViewBinder
import com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.LocationBasedWifiViewModel

/**
 * A new and more modern implementation of [com.android.systemui.statusbar.StatusBarWifiView] that
 * is updated by [WifiViewBinder].
 */
class ModernStatusBarWifiView(
    context: Context,
    attrs: AttributeSet?,
) : ModernStatusBarView(context, attrs) {
    internal val smartisanColorIcon = MutableStateFlow(false)
    internal val smartisanConfiguration = MutableStateFlow(0)

    fun setColorIcon(enabled: Boolean) {
        smartisanColorIcon.value = enabled
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val canvas = findViewById<ViewGroup>(R.id.smartisan_wifi_canvas) ?: return
        val params = canvas.layoutParams as ViewGroup.MarginLayoutParams
        params.height = resources.getDimensionPixelSize(R.dimen.smartisan_original_status_bar_icon_size)
        params.leftMargin = resources.getDimensionPixelSize(R.dimen.smartisan_original_wifi_margin_left)
        params.rightMargin = resources.getDimensionPixelSize(R.dimen.smartisan_original_wifi_margin_right)
        canvas.layoutParams = params
        for (id in intArrayOf(R.id.wifi_signal, R.id.smartisan_wifi_activity, R.id.smartisan_wifi_six)) {
            requireViewById<ImageView>(id).setImageDrawable(null)
        }
        smartisanConfiguration.value++
    }


    override fun toString(): String {
        return "ModernStatusBarWifiView(" +
            "slot='$slot', " +
            "isCollecting=${binding.isCollecting()}, " +
            "visibleState=${StatusBarIconView.getVisibleStateString(visibleState)}); " +
            "viewString=${super.toString()}"
    }

    companion object {
        /**
         * Inflates a new instance of [ModernStatusBarWifiView], binds it to a view model, and
         * returns it.
         */
        @SuppressLint("InflateParams")
        @JvmStatic
        fun constructAndBind(
            context: Context,
            slot: String,
            wifiViewModel: LocationBasedWifiViewModel,
        ): ModernStatusBarWifiView {
            val smartisan = context.resources.getBoolean(R.bool.config_smartisanStatusBar)
            val layout = if (smartisan) R.layout.smartisan_status_bar_wifi else R.layout.new_status_bar_wifi_group
            return (LayoutInflater.from(context).inflate(layout, null)
                    as ModernStatusBarWifiView)
                .also {
                    // Flag-specific configuration
                    if (!smartisan && newStatusBarIcons()) {
                        // The newer asset does not embed whitespace around it, and is therefore
                        // rectangular. Use wrap_content for the width in this case
                        val iconView = it.requireViewById<ImageView>(R.id.wifi_signal)
                        val lp = iconView.layoutParams
                        lp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                    }

                    it.initView(slot) { WifiViewBinder.bind(it, wifiViewModel) }
                }
        }
    }
}
