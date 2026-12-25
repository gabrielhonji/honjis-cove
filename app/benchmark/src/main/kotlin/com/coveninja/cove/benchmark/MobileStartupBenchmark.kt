package com.coveninja.cove.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class MobileStartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStartup() = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(
            StartupTimingMetric(),
            TraceSectionMetric(
                sectionName = "Cove startup stores",
                mode = TraceSectionMetric.Mode.First,
            ),
            TraceSectionMetric(
                sectionName = "Cove startup %HTTP client",
                mode = TraceSectionMetric.Mode.Sum,
                label = "Cove startup HTTP clients",
            ),
            TraceSectionMetric(
                sectionName = "Cove startup repositories",
                mode = TraceSectionMetric.Mode.First,
            ),
        ),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = {
            UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                .grantStartupPermissions()
            pressHome()
        },
    ) {
        startActivityAndWait()
    }
}
