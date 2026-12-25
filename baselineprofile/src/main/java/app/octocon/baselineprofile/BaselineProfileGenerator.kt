package app.octocon.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.filters.LargeTest

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * This test class generates a basic startup baseline profile for the target package.
 *
 * We recommend you start with this but add important user flows to the profile to improve their performance.
 * Refer to the [baseline profile documentation](https://d.android.com/topic/performance/baselineprofiles)
 * for more information.
 *
 * You can run the generator with the "Generate Baseline Profile" run configuration in Android Studio or
 * the equivalent `generateBaselineProfile` gradle task:
 * ```
 * ./gradlew :androidApp:generateReleaseBaselineProfile
 * ```
 * The run configuration runs the Gradle task and applies filtering to run only the generators.
 *
 * Check [documentation](https://d.android.com/topic/performance/benchmarking/macrobenchmark-instrumentation-args)
 * for more information about available instrumentation arguments.
 *
 * After you run the generator, you can verify the improvements running the [StartupBenchmarks] benchmark.
 *
 * When using this class to generate a baseline profile, only API 33+ or rooted API 28+ are supported.
 *
 * The minimum required version of androidx.benchmark to generate a baseline profile is 1.2.0.
 **/
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

  @get:Rule
  val rule = BaselineProfileRule()

  @Test
  fun generate() {
    // This example works only with the variant with application id `app.octocon.OctoconApp`."
    rule.collect(
      packageName = "app.octocon.OctoconApp",

      // See: https://d.android.com/topic/performance/baselineprofiles/dex-layout-optimizations
      includeInStartupProfile = true
    ) {
      // This block defines the app's critical user journey. Here we are interested in
      // optimizing for app startup. But you can also navigate and scroll through your most important UI.

      // Start default activity for your app
      pressHome()
      startActivityAndWait()

      // Exercise the alter list, local chats list, and a conversation feed.
      // Labels are localized, so support both bundled English and Russian resources.
      device.waitForIdle()

      val altersTab = device.findObject(By.text("Alters"))
        ?: device.findObject(By.text("Альтеры"))
      altersTab?.click()
      device.waitForIdle()
      device.swipe(
        device.displayWidth / 2,
        device.displayHeight * 3 / 4,
        device.displayWidth / 2,
        device.displayHeight / 4,
        12
      )

      val chatsTab = device.findObject(By.text("Chats"))
        ?: device.findObject(By.text("Чаты"))
      chatsTab?.click()
      device.waitForIdle()
      device.swipe(
        device.displayWidth / 2,
        device.displayHeight * 3 / 4,
        device.displayWidth / 2,
        device.displayHeight / 4,
        12
      )

      // Open the always-present general chat when it is visible, then exercise message scrolling.
      device.findObject(By.text("Общий чат"))?.click()
      device.waitForIdle()
      device.swipe(
        device.displayWidth / 2,
        device.displayHeight * 3 / 4,
        device.displayWidth / 2,
        device.displayHeight / 4,
        12
      )

      // UiAutomator reference: https://d.android.com/training/testing/other-components/ui-automator
    }
  }
}