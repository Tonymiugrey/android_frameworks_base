/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.model

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.selects.select

/** One pending six-second descent per subscription, matching the original handler contract. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<SmartisanMobileRadio>.smoothSmartisanSignal(
    optimizationEnabled: () -> Boolean,
): Flow<SmartisanMobileRadio> = channelFlow {
    val updates = this@smoothSmartisanSignal.distinctUntilChanged().produceIn(this)
    var current = updates.receiveCatching().getOrNull() ?: return@channelFlow
    var target = current
    var timer: Deferred<Unit>? = null
    var sourceFinished = false
    send(current)
    try {
        while (!sourceFinished || timer != null) {
            val scheduled = timer
            select<Unit> {
                if (!sourceFinished) {
                    updates.onReceiveCatching { result ->
                        val next = result.getOrNull()
                        if (next == null) {
                            result.exceptionOrNull()?.let { throw it }
                            sourceFinished = true
                        } else {
                            target = next
                            val descend = next.available && next.inService &&
                                next.platformSignal == null && current.platformSignal == null &&
                                current.level > next.level && optimizationEnabled()
                            if (descend) {
                                current = next.copy(level = current.level)
                                send(current)
                                if (timer == null) timer = async { delay(6000) }
                            } else {
                                timer?.cancel()
                                timer = null
                                current = next
                                send(current)
                            }
                        }
                    }
                }
                if (scheduled != null) {
                    scheduled.onAwait {
                        timer = null
                        current = target.copy(level = maxOf(target.level, current.level - 1))
                        send(current)
                        if (current.level > target.level && optimizationEnabled()) {
                            timer = async { delay(6000) }
                        }
                    }
                }
            }
        }
    } finally {
        timer?.cancel()
        updates.cancel()
    }
}.distinctUntilChanged()
