package com.jyotirmoyb.loan.baselineprofile

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmark & Baseline Profile generator for LoanJB (`com.jyotirmoyb.loan`).
 * Covers:
 * 1. Cold start into MainActivity / Hub.
 * 2. Opening EMI calculator, generating a 360-row amortization schedule, and flinging/scrolling
 *    through the 360-row Monthly Schedule LazyColumn.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupAndScheduleMacrobenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startupColdAndScroll360Schedule() = benchmarkRule.measureRepeated(
        packageName = "com.jyotirmoyb.loan",
        metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = 5
    ) {
        pressHome()
        startActivityAndWait()
        scroll360RowSchedule()
    }

    @Test
    fun generateBaselineProfile() = baselineProfileRule.collect(
        packageName = "com.jyotirmoyb.loan",
        includeInStartupProfile = true
    ) {
        pressHome()
        startActivityAndWait()
        scroll360RowSchedule()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.scroll360RowSchedule() {
        device.wait(Until.hasObject(By.pkg("com.jyotirmoyb.loan")), 5_000)
        // Skip onboarding if first launch
        device.findObject(By.res("onboarding_skip_btn"))?.click()
        device.waitForIdle()

        // Open EMI calculator and view 360-month schedule
        device.findObject(By.res("hub_tile_loan_emi"))?.click()
        device.waitForIdle()
        device.findObject(By.res("view_results_btn"))?.click()
        device.waitForIdle()

        val monthlyList = device.findObject(By.res("results_monthly_list"))
        monthlyList?.setGestureMargin(device.displayWidth / 5)
        repeat(3) {
            monthlyList?.fling(Direction.DOWN)
            device.waitForIdle()
        }
    }
}
