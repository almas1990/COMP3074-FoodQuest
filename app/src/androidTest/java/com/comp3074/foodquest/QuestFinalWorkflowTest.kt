package com.comp3074.foodquest

import android.widget.EditText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.IdlingRegistry
import androidx.test.espresso.IdlingResource
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.platform.app.InstrumentationRegistry
import com.comp3074.foodquest.data.FoodQuestDatabase
import com.comp3074.foodquest.data.Quest
import com.comp3074.foodquest.data.QuestRepository
import com.comp3074.foodquest.domain.QuestRules
import com.comp3074.foodquest.ui.QuestDetailFragment
import com.comp3074.foodquest.ui.QuestFormFragment
import com.comp3074.foodquest.ui.QuestListFragment
import com.comp3074.foodquest.ui.QuestViewModel
import org.hamcrest.Matchers.*
import org.junit.Assert.*
import org.junit.Test

class QuestFinalWorkflowTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun enter(id: Int, text: String) {
        onView(withId(id)).perform(scrollTo(), replaceText(text), closeSoftKeyboard())
    }

    private fun observe(scenario: ActivityScenario<MainActivity>, idle: DatabaseIdle) {
        scenario.moveToState(Lifecycle.State.RESUMED)
        scenario.onActivity { activity ->
            ViewModelProvider(activity)[QuestViewModel::class.java].busy.observe(activity) { idle.busy = it }
        }
    }

    @Test fun validationErrorsClearAndAllDraftFieldsSurviveRecreation() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val idle = DatabaseIdle()
        IdlingRegistry.getInstance().register(idle)
        try {
            observe(scenario, idle)
            scenario.onActivity { it.openRoot(QuestFormFragment()) }
            enter(R.id.quest_name, "   ")
            onView(withText("Save quest")).perform(scrollTo(), click())
            onView(withId(R.id.quest_name)).check(matches(hasErrorText("Required")))
            onView(withId(R.id.quest_name)).check(matches(hasFocus()))
            enter(R.id.quest_name, " Draft lunch ")
            onView(withId(R.id.quest_name)).check { view, _ -> assertNull((view as EditText).error) }
            enter(R.id.quest_place, " Campus cafe ")
            enter(R.id.quest_address, " 200 King Street East, Toronto, ON ")
            enter(R.id.quest_task, "Find lunch\nRecord the price")
            enter(R.id.quest_tags, "Budget, Lunch")
            enter(R.id.quest_points, "0")
            onView(withText("Save quest")).perform(scrollTo(), click())
            onView(withId(R.id.quest_points)).check(matches(hasErrorText("Enter 1 to 10000")))
            enter(R.id.quest_points, "10001")
            onView(withText("Save quest")).perform(scrollTo(), click())
            onView(withId(R.id.quest_points)).check(matches(hasErrorText("Enter 1 to 10000")))
            enter(R.id.quest_points, "75")
            onView(withId(R.id.quest_difficulty)).perform(scrollTo(), click())
            onData(allOf(`is`(instanceOf(String::class.java)), `is`("Hard"))).perform(click())
            scenario.recreate()
            observe(scenario, idle)
            listOf(R.id.quest_name to " Draft lunch ", R.id.quest_place to " Campus cafe ",
                R.id.quest_address to " 200 King Street East, Toronto, ON ",
                R.id.quest_task to "Find lunch\nRecord the price", R.id.quest_tags to "Budget, Lunch",
                R.id.quest_points to "75").forEach { (id, value) ->
                onView(withId(id)).perform(scrollTo()).check(matches(withText(value)))
            }
            onView(withId(R.id.quest_difficulty)).perform(scrollTo()).check(matches(withSpinnerText("Hard")))
            // Draft-only test: no records are inserted into the app database.
        } finally {
            IdlingRegistry.getInstance().unregister(idle)
            scenario.close()
        }
    }

    @Test fun editingCompletedQuestPreservesRatingCompletionAndTrimmedData() = withSavedQuest { scenario, idle, original, repository ->
        scenario.onActivity { it.openRoot(QuestDetailFragment.newInstance(original.id)) }
        onView(withText("Edit quest")).perform(scrollTo(), click())
        enter(R.id.quest_name, " ${original.name} edited ")
        enter(R.id.quest_place, " New cafe ")
        enter(R.id.quest_address, " ${original.address} ")
        enter(R.id.quest_task, " Updated challenge ")
        scenario.recreate()
        observe(scenario, idle)
        onView(withId(R.id.quest_name)).perform(scrollTo()).check(matches(withText(" ${original.name} edited ")))
        onView(withText("Save quest")).perform(scrollTo(), click())
        onView(withId(R.id.complete_quest)).perform(scrollTo()).check(matches(not(isEnabled())))
        val saved = repository.quests().single { it.id == original.id }
        assertEquals("${original.name} edited", saved.name)
        assertEquals("New cafe", saved.place)
        assertEquals("Updated challenge", saved.task)
        assertEquals(original.rating, saved.rating)
        assertTrue(saved.completed)
        assertEquals(original.points, saved.points)
        assertEquals(original.latitude, saved.latitude)
        assertEquals(original.longitude, saved.longitude)
        QuestRepository(FoodQuestDatabase.open(context)).useRepository { reopened ->
            assertEquals(saved, reopened.quests().single { it.id == original.id })
        }
        onView(withText("Edit quest")).perform(scrollTo(), click())
        enter(R.id.quest_address, "200 King Street East, Toronto, ON")
        onView(withText("Save quest")).perform(scrollTo(), click())
        onView(withId(R.id.complete_quest)).perform(scrollTo()).check(matches(not(isEnabled())))
        val moved = repository.quests().single { it.id == original.id }
        assertNull(moved.latitude)
        assertNull(moved.longitude)
    }

    @Test fun cancelledDeletionKeepsQuestAndConfirmedDeletionUpdatesSearchAndPoints() = withSavedQuest { scenario, _, original, repository ->
        val before = QuestRules.points(repository.quests())
        scenario.onActivity { it.openRoot(QuestDetailFragment.newInstance(original.id)) }
        onView(withText("Delete quest")).perform(scrollTo(), click())
        onView(withText("Cancel")).perform(click())
        assertTrue(repository.quests().any { it.id == original.id })
        assertEquals(before, QuestRules.points(repository.quests()))
        onView(withText("Delete quest")).perform(scrollTo(), click())
        onView(withText("Delete")).perform(click())
        onView(withId(R.id.search_query)).perform(replaceText(original.name), closeSoftKeyboard())
        onView(withId(R.id.empty_quests)).check(matches(isDisplayed()))
        onView(withId(R.id.row_name)).check(doesNotExist())
        onView(withId(R.id.clear_quest_filters)).perform(click())
        onView(withId(R.id.search_query)).check(matches(withText("")))
        assertEquals(before - original.points, QuestRules.points(repository.quests()))
        assertFalse(repository.quests().flatMap { it.tags }.contains(original.tags.single()))
        onView(withText("Points")).perform(click())
        onView(withText("${before - original.points} points")).check(matches(isDisplayed()))
        QuestRepository(FoodQuestDatabase.open(context)).useRepository { reopened ->
            assertFalse(reopened.quests().any { it.id == original.id })
        }
    }

    @Test fun searchAndSelectedTagSurviveActivityRecreation() = withSavedQuest { scenario, idle, original, _ ->
        scenario.onActivity { it.openRoot(QuestListFragment()) }
        onView(withId(R.id.search_query)).perform(replaceText(original.name), closeSoftKeyboard())
        onView(withId(R.id.tag_filter)).perform(click())
        onData(allOf(`is`(instanceOf(String::class.java)), `is`(original.tags.single()))).perform(click())
        scenario.recreate()
        observe(scenario, idle)
        onView(withId(R.id.search_query)).check(matches(withText(original.name)))
        onView(withId(R.id.tag_filter)).check(matches(withSpinnerText(original.tags.single())))
        onView(allOf(withId(R.id.row_name), withText(original.name))).check(matches(isDisplayed()))
    }

    private fun withSavedQuest(block: (ActivityScenario<MainActivity>, DatabaseIdle, Quest, QuestRepository) -> Unit) {
        val repository = QuestRepository(FoodQuestDatabase.open(context))
        val token = System.nanoTime().toString()
        val id = repository.save(Quest(name = "Final workflow $token", place = "Temporary test cafe", address = "Toronto",
            task = "Test editing", tags = listOf("Unique-$token"), points = 75, rating = 4, completed = true,
            latitude = 43.6517, longitude = -79.3705))
        val original = repository.quests().single { it.id == id }
        var scenario: ActivityScenario<MainActivity>? = null
        val idle = DatabaseIdle()
        IdlingRegistry.getInstance().register(idle)
        try {
            val activity = ActivityScenario.launch(MainActivity::class.java)
            scenario = activity
            observe(activity, idle)
            block(activity, idle, original, repository)
        } finally {
            IdlingRegistry.getInstance().unregister(idle)
            scenario?.close()
            try { repository.delete(id) } finally { repository.close() }
        }
    }

    private fun QuestRepository.useRepository(block: (QuestRepository) -> Unit) {
        try { block(this) } finally { close() }
    }

    private class DatabaseIdle : IdlingResource {
        private var callback: IdlingResource.ResourceCallback? = null
        @Volatile var busy = true
            set(value) { field = value; if (!value) callback?.onTransitionToIdle() }
        override fun getName() = "Final quest database"
        override fun isIdleNow() = !busy
        override fun registerIdleTransitionCallback(callback: IdlingResource.ResourceCallback) { this.callback = callback }
    }
}
