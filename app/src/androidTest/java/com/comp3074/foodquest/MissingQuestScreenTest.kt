package com.comp3074.foodquest

import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.IdlingRegistry
import androidx.test.espresso.IdlingResource
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.comp3074.foodquest.ui.MapFragment
import com.comp3074.foodquest.ui.QuestDetailFragment
import com.comp3074.foodquest.ui.QuestViewModel
import org.junit.Test

class MissingQuestScreenTest {
    @Test fun missingMapQuestFinishesLoadingWithUnavailableMessage() = checkScreen(MapFragment.newInstance(Long.MAX_VALUE))
    @Test fun missingDetailQuestFinishesLoadingWithUnavailableMessage() = checkScreen(QuestDetailFragment.newInstance(Long.MAX_VALUE))

    private fun checkScreen(screen: Fragment) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val idle = LoadingIdle()
        IdlingRegistry.getInstance().register(idle)
        try {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                ViewModelProvider(activity)[QuestViewModel::class.java].busy.observe(activity) { idle.busy = it }
                activity.openRoot(screen)
            }
            onView(withText("Quest is no longer available.")).check(matches(isDisplayed()))
        } finally {
            IdlingRegistry.getInstance().unregister(idle)
            scenario.close()
        }
    }

    private class LoadingIdle : IdlingResource {
        private var callback: IdlingResource.ResourceCallback? = null
        @Volatile var busy = true
            set(value) { field = value; if (!value) callback?.onTransitionToIdle() }
        override fun getName() = "Quest loading"
        override fun isIdleNow() = !busy
        override fun registerIdleTransitionCallback(callback: IdlingResource.ResourceCallback) { this.callback = callback }
    }
}
