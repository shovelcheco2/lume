package io.github.shovelcheco2.lume.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/**
 * benchmarkRelease and nonMinifiedRelease inherit the release applicationId (no suffix).
 * Override with `-Pandroid.testInstrumentationRunnerArguments.targetAppId=...` if that changes.
 */
val TARGET_PACKAGE: String
    get() = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "io.github.shovelcheco2.lume"

object Tags {
    const val LIBRARY_GRID = "library_grid"
    const val TAB_LIBRARY = "tab_library"
    const val TAB_COLLECTIONS = "tab_collections"
    const val SEGMENT_YEARS = "segment_years"
    const val SEGMENT_MONTHS = "segment_months"
    const val SEGMENT_ALL = "segment_all"
}

private const val UI_TIMEOUT_MS = 15_000L
private const val SHORT_TIMEOUT_MS = 3_000L

fun MacrobenchmarkScope.grantMediaPermissions() {
    for (permission in listOf("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO")) {
        device.executeShellCommand("pm grant $packageName android.permission.$permission")
    }
}

fun MacrobenchmarkScope.waitForLibraryGrid(): UiObject2? {
    device.wait(Until.hasObject(By.res(Tags.LIBRARY_GRID)), UI_TIMEOUT_MS)
    return device.findObject(By.res(Tags.LIBRARY_GRID))
}

fun MacrobenchmarkScope.flingLibraryGrid(rounds: Int = 3) {
    repeat(rounds) { flingGridOnce(Direction.UP) }
    repeat(rounds) { flingGridOnce(Direction.DOWN) }
}

// The grid's accessibility node is replaced while the chrome reacts to scrolling, so it is looked up per fling.
private fun MacrobenchmarkScope.flingGridOnce(direction: Direction) {
    val grid = waitForLibraryGrid() ?: error("resource-id '${Tags.LIBRARY_GRID}' not found")
    grid.setGestureMargins(
        device.displayWidth / 5,
        device.displayHeight / 6,
        device.displayWidth / 5,
        device.displayHeight / 4,
    )
    try {
        grid.fling(direction)
    } catch (_: StaleObjectException) {
        waitForLibraryGrid()?.fling(direction)
    }
    device.waitForIdle()
}

fun MacrobenchmarkScope.switchLibrarySegments(): Int {
    var tapped = 0
    for (tag in listOf(Tags.SEGMENT_YEARS, Tags.SEGMENT_MONTHS, Tags.SEGMENT_ALL)) {
        if (tapSegment(tag)) tapped++
    }
    return tapped
}

fun MacrobenchmarkScope.ensureAllView(): UiObject2? {
    device.findObject(By.res(Tags.LIBRARY_GRID))?.let { return it }
    tapSegment(Tags.SEGMENT_ALL)
    return waitForLibraryGrid()
}

// The segmented control replaces the tab bar only while content scrolls, so nudge the content to reveal it.
private fun MacrobenchmarkScope.tapSegment(tag: String): Boolean {
    var segment = device.findObject(By.res(tag))
    var attempts = 0
    while (segment == null && attempts < 3) {
        val x = device.displayWidth / 2
        val y = device.displayHeight / 2
        device.swipe(x, y - device.displayHeight / 10, x, y + device.displayHeight / 10, 20)
        segment = device.wait(Until.findObject(By.res(tag)), SHORT_TIMEOUT_MS)
        attempts++
    }
    segment ?: return false
    try {
        segment.click()
    } catch (_: StaleObjectException) {
        device.findObject(By.res(tag))?.click() ?: return false
    }
    device.waitForIdle()
    return true
}

/** A cold start opens on Coleções, so the tab bar shows up before the grid does. */
fun MacrobenchmarkScope.openLibraryTabIfPresent() {
    device.wait(Until.findObject(By.res(Tags.TAB_LIBRARY)), UI_TIMEOUT_MS)?.click()
    device.waitForIdle()
}
