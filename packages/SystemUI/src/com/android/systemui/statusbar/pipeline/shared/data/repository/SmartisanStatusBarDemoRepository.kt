/* Copyright (C) 2026 Smartisan OS Modern. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.shared.data.repository

import android.content.Context
import android.os.Bundle
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.demomode.DemoMode
import com.android.systemui.demomode.DemoModeController
import com.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Shared presentation policy for native SOS network consumers in Android's demo mode. */
@SysUISingleton
class SmartisanStatusBarDemoRepository @Inject constructor(
    context: Context,
    private val controller: DemoModeController,
    @Main dispatcher: CoroutineDispatcher,
    @Application scope: CoroutineScope,
) {
    data class State(
        val active: Boolean = false,
        val validated: Boolean = true,
        val wifiVisible: Boolean = false,
    )

    val state: StateFlow<State> =
        if (context.resources.getBoolean(R.bool.config_smartisanStatusBar)) {
            callbackFlow {
                var current = State(active = controller.isInDemoMode)
                val callback = object : DemoMode {
                    override fun demoCommands() = listOf(DemoMode.COMMAND_NETWORK)
                    override fun onDemoModeStarted() {
                        current = State(active = true)
                        trySend(current)
                    }
                    override fun onDemoModeFinished() {
                        current = State()
                        trySend(current)
                    }
                    override fun dispatchDemoCommand(command: String, args: Bundle) {
                        current = current.copy(
                            validated = args.getString("fully")?.toBoolean() ?: current.validated,
                            wifiVisible = args.getString("wifi")?.let { it == "show" }
                                ?: current.wifiVisible,
                        )
                        trySend(current)
                    }
                }
                controller.addCallback(callback)
                trySend(current)
                awaitClose { controller.removeCallback(callback) }
            }.flowOn(dispatcher).stateIn(scope, SharingStarted.Eagerly,
                State(active = controller.isInDemoMode))
        } else {
            MutableStateFlow(State())
        }
}
