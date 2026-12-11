package io.github.shovelcheco2.lume.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
    ) {
        grantMediaPermissions()
        pressHome()
        startActivityAndWait()
        openLibraryTabIfPresent()
        if (ensureAllView() != null) {
            flingLibraryGrid(rounds = 2)
            switchLibrarySegments()
            ensureAllView()?.let { flingLibraryGrid(rounds = 1) }
        }
    }
}
