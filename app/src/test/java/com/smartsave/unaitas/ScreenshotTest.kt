package com.smartsave.unaitas

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Renders each screen with made-up data so the layout can be checked without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun phone() = screens("phone")

    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    @Test fun smallPhone() = screens("small")

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test fun landscape() = screens("landscape")

    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    @Test fun tablet() = screens("tablet")

    private fun screens(device: String) {
        val today = LocalDate.of(2027, 1, 18)
        fun d(daysAgo: Long, source: String, amount: Double) = Deposit(
            "$daysAgo$source", source, amount,
            today.minusDays(daysAgo).atTime(19, 32).atZone(NAIROBI).toInstant().toEpochMilli(), Status.COUNTED,
        )
        val state = UiState(
            deposits = listOf(d(0, JOB1, 1000.0), d(1, JOB2, 2000.0), d(3, SAVING, 25000.0), d(40, JOB1, 24000.0), d(70, JOB2, 18000.0)),
            activities = listOf(
                MoneyActivity("a", 37967.0, d(1, JOB1, 1.0).date, FlowKind.TRANSFER, "A VERY LONG MADE UP PAYEE NAME THAT KEEPS GOING AND GOING"),
                MoneyActivity("b", 220.0, d(0, JOB1, 1.0).date, FlowKind.PURCHASE, "Sample Shop"),
            ),
            smsAllowed = true,
        )
        compose.setContent { SmartSaveApp(state, Actions(), today) }
        compose.onRoot().captureRoboImage("build/screenshots/$device-home.png")
        listOf("ADVISOR", "ACTIVITY", "REPORTS", "GOALS").forEach {
            compose.onNodeWithTag("tab_$it").performClick()
            compose.onRoot().captureRoboImage("build/screenshots/$device-${it.lowercase()}.png")
            if (it == "REPORTS") listOf("Trends", "Payees", "Budget").forEach { chip ->
                compose.onNodeWithTag("chip_$chip").performScrollTo().performClick()
                compose.onRoot().captureRoboImage("build/screenshots/$device-reports-${chip.lowercase()}.png")
            }
        }
    }
}
