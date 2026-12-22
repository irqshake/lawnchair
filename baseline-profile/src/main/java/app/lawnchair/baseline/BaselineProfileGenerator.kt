/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.baseline

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates a baseline profile covering the launcher's startup and its most
 * important scrolling and navigation journeys so that those code paths are
 * ahead-of-time compiled on device.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

        rule.collect(Constants.PACKAGE_NAME) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()

            val width = device.displayWidth
            val height = device.displayHeight

            // Workspace page swipes.
            repeat(2) {
                device.swipe(width * 3 / 4, height / 2, width / 4, height / 2, 20)
                device.waitForIdle()
            }
            repeat(2) {
                device.swipe(width / 4, height / 2, width * 3 / 4, height / 2, 20)
                device.waitForIdle()
            }

            // Open the app drawer and scroll through it.
            device.swipe(width / 2, height * 3 / 4, width / 2, height / 4, 20)
            device.waitForIdle()
            repeat(3) {
                device.swipe(width / 2, height * 3 / 4, width / 2, height / 4, 20)
                device.waitForIdle()
            }
            repeat(2) {
                device.swipe(width / 2, height / 4, width / 2, height * 3 / 4, 20)
                device.waitForIdle()
            }

            // Close the drawer and return to the workspace.
            device.pressBack()
            device.waitForIdle()
            pressHome()
            device.waitForIdle()
        }
    }
}
