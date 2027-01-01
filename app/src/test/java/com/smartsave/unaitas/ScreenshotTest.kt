package com.smartsave.unaitas

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

    @Test fun screens() {
        val today = LocalDate.of(2027, 1, 18)
        fun d(daysAgo: Long, source: String, amount: Double) = Deposit(
            "$daysAgo$source", source, amount,
            today.minusDays(daysAgo).atTime(19, 32).atZone(NAIROBI).toInstant().toEpochMilli(), Status.COUNTED,
        )
        val state = UiState(
            deposits = listOf(d(0, JOB1, 1000.0), d(1, JOB2, 2000.0), d(3, SAVING, 25000.0), d(40, JOB1, 24000.0), d(70, JOB2, 18000.0)),
            smsAllowed = true,
        )
        compose.setContent { SmartSaveApp(state, Actions(), today) }
        compose.onRoot().captureRoboImage("build/screenshots/home.png")
        listOf("ACTIVITY", "REPORTS", "GOALS", "PROFILE").forEach {
            compose.onNodeWithTag("tab_$it").performClick()
            compose.onRoot().captureRoboImage("build/screenshots/${it.lowercase()}.png")
        }
    }
}
