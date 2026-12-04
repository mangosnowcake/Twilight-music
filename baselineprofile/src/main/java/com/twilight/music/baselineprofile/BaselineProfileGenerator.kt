package com.twilight.music.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through what people do most: open the app, scroll the songs, visit each tab, start a song
 * and open Now Playing. The code that runs during this walk is what Android prepares ahead of time.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        // Skip the permission screen, so the walk reaches the library.
        val permission = if (android.os.Build.VERSION.SDK_INT >= 33) {
            "android.permission.READ_MEDIA_AUDIO"
        } else {
            "android.permission.READ_EXTERNAL_STORAGE"
        }
        device.executeShellCommand("pm grant $PACKAGE $permission")

        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text("Songs")), 10_000)

        // Scroll the song list down and back up.
        device.findObject(By.scrollable(true))?.let { list ->
            list.setGestureMargin(device.displayWidth / 5)
            list.scroll(Direction.DOWN, 1f)
            device.waitForIdle()
            list.scroll(Direction.UP, 1f)
            device.waitForIdle()
        }

        // Visit each tab.
        for (tab in listOf("Albums", "Artists", "Playlists", "Settings", "Songs")) {
            device.findObject(By.text(tab))?.click()
            device.waitForIdle()
        }

        // Start a song, then open Now Playing from the mini player and close it again.
        device.findObject(By.desc("More options"))?.let {
            // The first song row: tap its title area (left of the ⋮ button).
            val bounds = it.visibleBounds
            device.click(device.displayWidth / 3, bounds.centerY())
            device.wait(Until.hasObject(By.desc("Next")), 5_000)
            device.waitForIdle()
            device.click(device.displayWidth / 3, bounds.centerY())
            device.wait(Until.hasObject(By.desc("Close player")), 5_000)
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
        }
    }

    private companion object {
        const val PACKAGE = "com.twilight.music"
    }
}
