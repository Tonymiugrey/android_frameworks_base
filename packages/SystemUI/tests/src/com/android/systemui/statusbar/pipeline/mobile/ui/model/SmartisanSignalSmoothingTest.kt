/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.model

import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SmartisanSignalSmoothingTest {
    @Test fun decreasesOneBarEverySixSecondsWithoutResettingDeadline() = runTest {
        val input = MutableStateFlow(SmartisanMobileRadio(true, true, 5))
        val seen = mutableListOf<SmartisanMobileRadio>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.smoothSmartisanSignal { true }.collect { seen.add(it) }
        }
        input.value = input.value.copy(level = 2)
        runCurrent()
        advanceTimeBy(3000)
        input.value = input.value.copy(level = 1)
        runCurrent()
        advanceTimeBy(2999)
        assertEquals(5, seen.last().level)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(4, seen.last().level)
        advanceTimeBy(18000)
        runCurrent()
        assertEquals(listOf(5, 4, 3, 2, 1), seen.map { it.level })
    }

    @Test fun improvementCancelsPendingDescentAndNextDropGetsNewDeadline() = runTest {
        val input = MutableStateFlow(SmartisanMobileRadio(true, true, 4))
        val seen = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.smoothSmartisanSignal { true }.collect { seen.add(it.level) }
        }
        input.value = input.value.copy(level = 1)
        runCurrent()
        advanceTimeBy(3000)
        input.value = input.value.copy(level = 5)
        runCurrent()
        advanceTimeBy(3000)
        runCurrent()
        assertEquals(listOf(4, 5), seen)
        input.value = input.value.copy(level = 2)
        runCurrent()
        advanceTimeBy(5999)
        assertEquals(5, seen.last())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(4, seen.last())
    }

    @Test fun serviceLossAndRemovalAreImmediate() = runTest {
        val input = MutableStateFlow(SmartisanMobileRadio(true, true, 5))
        val seen = mutableListOf<SmartisanMobileRadio>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.smoothSmartisanSignal { true }.collect { seen.add(it) }
        }
        input.value = input.value.copy(level = 1)
        runCurrent()
        input.value = SmartisanMobileRadio(true, false, 0)
        runCurrent()
        assertEquals(input.value, seen.last())
        input.value = SmartisanMobileRadio()
        runCurrent()
        advanceTimeBy(12000)
        runCurrent()
        assertEquals(input.value, seen.last())
    }

    @Test fun disabledOptimizationAndPlatformStatesAreImmediate() = runTest {
        val input = MutableStateFlow(SmartisanMobileRadio(true, true, 5))
        val seen = mutableListOf<SmartisanMobileRadio>()
        var enabled = false
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.smoothSmartisanSignal { enabled }.collect { seen.add(it) }
        }
        input.value = input.value.copy(level = 3)
        runCurrent()
        assertEquals(3, seen.last().level)
        enabled = true
        input.value = input.value.copy(level = 1,
            platformSignal = SignalIconModel.Cellular(1, 6, false, true))
        runCurrent()
        assertEquals(input.value, seen.last())
    }

    @Test fun eachSubscriptionOwnsItsTimerAndCancellationStopsIt() = runTest {
        val first = MutableStateFlow(SmartisanMobileRadio(true, true, 5))
        val second = MutableStateFlow(SmartisanMobileRadio(true, true, 4))
        var firstLevel = -1
        var secondLevel = -1
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            first.smoothSmartisanSignal { true }.collect { firstLevel = it.level }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            second.smoothSmartisanSignal { true }.collect { secondLevel = it.level }
        }
        first.value = first.value.copy(level = 1)
        runCurrent()
        advanceTimeBy(3000)
        second.value = second.value.copy(level = 1)
        runCurrent()
        advanceTimeBy(3000)
        runCurrent()
        assertEquals(4, firstLevel)
        assertEquals(4, secondLevel)
        job.cancel()
        runCurrent()
        advanceTimeBy(3000)
        runCurrent()
        assertEquals(4, firstLevel)
        assertEquals(3, secondLevel)
    }
}
