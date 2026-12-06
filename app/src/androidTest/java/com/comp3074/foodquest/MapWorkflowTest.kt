package com.comp3074.foodquest

import android.Manifest
import android.graphics.Bitmap
import android.view.View
import android.widget.Button
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.IdlingRegistry
import androidx.test.espresso.IdlingResource
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.platform.app.InstrumentationRegistry
import com.comp3074.foodquest.data.FoodQuestDatabase
import com.comp3074.foodquest.data.Quest
import com.comp3074.foodquest.data.QuestRepository
import com.comp3074.foodquest.ui.MapFragment
import com.comp3074.foodquest.ui.FullScreenMapFragment
import com.comp3074.foodquest.ui.QuestViewModel
import com.comp3074.foodquest.ui.QuestListFragment
import com.google.android.gms.maps.SupportMapFragment
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.hamcrest.Matchers.allOf
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class MapWorkflowTest {
    @Test fun savedQuestPinAndFullScreenMapRenderAcrossRecreation() {
        assumeTrue("A locally configured Maps key is required", BuildConfig.MAPS_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = QuestRepository(FoodQuestDatabase.open(context))
        val name = "Map verification ${System.nanoTime()}"
        val questId = repository.save(Quest(name = name, place = "Campus food challenge",
            address = "200 King Street East, Toronto, ON", task = "Find a lunch option near campus",
            tags = listOf("Lunch"), points = 50))
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val idle = DatabaseIdle()
        IdlingRegistry.getInstance().register(idle)
        try {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                val model = ViewModelProvider(activity)[QuestViewModel::class.java]
                model.busy.observe(activity) { idle.busy = it }
                model.refresh()
                activity.openRoot(QuestListFragment())
            }
            onView(allOf(withId(R.id.row_name), withText(name))).perform(click())
            onView(withText("Map and directions")).perform(scrollTo(), click())
            assertTrue("Map controls must become ready", waitForPinEditor(scenario))
            onView(withText("Set quest location")).perform(scrollTo(), click())
            onView(withId(R.id.location_latitude)).perform(replaceText("43.6517"), closeSoftKeyboard())
            onView(withId(R.id.location_longitude)).perform(replaceText("-79.3705"), closeSoftKeyboard())
            onView(withText("Save location")).perform(click())
            assertTrue("Embedded map must load tiles at the quest address", waitForMap(scenario, false, "map-embedded.png"))
            scenario.recreate()
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertTrue("The map must restore after activity recreation", waitForMap(scenario, false, "map-restored.png"))
            onView(withText("Full-screen map")).perform(scrollTo(), click())
            assertTrue("Full-screen map must load tiles at the quest address", waitForMap(scenario, true, "map-fullscreen.png"))
            onView(withText("Close map")).perform(click())
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
            automation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_FINE_LOCATION)
            onView(withText("Show my location")).perform(scrollTo(), click())
            val locationEnabled = CountDownLatch(1)
            scenario.onActivity { activity ->
                val screen = activity.supportFragmentManager.findFragmentById(R.id.screen_container) as MapFragment
                val sdk = screen.childFragmentManager.findFragmentByTag("map") as SupportMapFragment
                sdk.getMapAsync { map -> if (map.isMyLocationEnabled) locationEnabled.countDown() }
            }
            assertTrue("Granted location permission must enable the map location layer", locationEnabled.await(10, TimeUnit.SECONDS))
        } finally {
            IdlingRegistry.getInstance().unregister(idle)
            scenario.close()
            repository.delete(questId)
            repository.close()
        }
    }

    private fun waitForPinEditor(scenario: ActivityScenario<MainActivity>): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45)
        while (System.nanoTime() < deadline) {
            val ready = CountDownLatch(1)
            scenario.onActivity { activity ->
                val controls = arrayListOf<View>()
                activity.window.decorView.findViewsWithText(controls, "Set quest location", View.FIND_VIEWS_WITH_TEXT)
                if (controls.any { it is Button && it.isEnabled }) ready.countDown()
            }
            if (ready.await(1, TimeUnit.SECONDS)) return true
        }
        return false
    }

    private class DatabaseIdle : IdlingResource {
        private var callback: IdlingResource.ResourceCallback? = null
        @Volatile var busy = true
            set(value) { field = value; if (!value) callback?.onTransitionToIdle() }
        override fun getName() = "Map quest database"
        override fun isIdleNow() = !busy
        override fun registerIdleTransitionCallback(callback: IdlingResource.ResourceCallback) { this.callback = callback }
    }

    private fun waitForMap(scenario: ActivityScenario<MainActivity>, fullscreen: Boolean, filename: String): Boolean {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45)
        var retries = 0
        while (System.nanoTime() < deadline) {
            val captured = CountDownLatch(1)
            scenario.onActivity { activity ->
                val screen = activity.supportFragmentManager.findFragmentById(R.id.screen_container) as? MapFragment
                val full = screen?.childFragmentManager?.findFragmentByTag("fullscreen") as? FullScreenMapFragment
                val root = if (fullscreen) full?.dialog?.window?.decorView else screen?.view
                val buttons = arrayListOf<View>()
                root?.findViewsWithText(buttons, "Retry address lookup", View.FIND_VIEWS_WITH_TEXT)
                val retry = buttons.filterIsInstance<Button>().firstOrNull { it.isShown && it.isEnabled }
                if (retry != null && retries < 2) { retries++; retry.performClick() }
                val sdk = if (fullscreen) full?.childFragmentManager?.findFragmentByTag("fullmap") as? SupportMapFragment
                    else screen?.childFragmentManager?.findFragmentByTag("map") as? SupportMapFragment
                sdk?.getMapAsync { map ->
                    val target = map.cameraPosition.target
                    if (target.latitude in 43.5..43.9 && target.longitude in -79.8..-79.0) {
                        map.snapshot { bitmap ->
                            if (bitmap != null && hasMapDetail(bitmap)) {
                                File(context.getExternalFilesDir(null), filename).outputStream().use {
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                                }
                                captured.countDown()
                            }
                        }
                    }
                }
            }
            if (captured.await(1, TimeUnit.SECONDS)) return true
        }
        return false
    }

    private fun hasMapDetail(bitmap: Bitmap): Boolean {
        val colors = mutableSetOf<Int>()
        for (y in bitmap.height / 10 until bitmap.height * 9 / 10 step 12) {
            for (x in bitmap.width / 10 until bitmap.width * 9 / 10 step 12) {
                // Exclude the center marker and the SDK logo/border controls:
                // a pin on unloaded gray tiles is not a rendered street map.
                if (kotlin.math.abs(x - bitmap.width / 2) > bitmap.width / 8 ||
                    kotlin.math.abs(y - bitmap.height / 2) > bitmap.height / 8) colors.add(bitmap.getPixel(x, y))
            }
        }
        return colors.size > 60
    }
}
