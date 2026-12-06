package com.comp3074.foodquest.ui

import com.comp3074.foodquest.R

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.graphics.Rect
import android.widget.EditText
import android.widget.Spinner
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import com.comp3074.foodquest.data.Quest
import com.comp3074.foodquest.domain.QuestRules

class QuestFormFragment : ScreenFragment() {
    private val fields = mutableMapOf<String, EditText>()
    private var difficultyField: Spinner? = null
    private var pendingDraft: Bundle? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val questId = arguments?.getLong("questId") ?: 0L
        pendingDraft = savedInstanceState?.let { Bundle(it) } ?: pendingDraft
        back(body)
        heading(body, if (questId == 0L) "Add quest" else "Edit quest")
        val loading = label(body, getString(R.string.quest_loading))
        var rendered = false
        var saveButton: android.widget.Button? = null
        model.busy.observe(viewLifecycleOwner) { busy ->
            saveButton?.isEnabled = !busy
            if (busy || rendered) return@observe
            rendered = true
            loading.visibility = View.GONE
            saveButton = renderForm(questId)
        }
    }

    private fun renderForm(questId: Long): android.widget.Button? {
        val existing = model.quests.value.orEmpty().find { it.id == questId }
        if (questId != 0L && existing == null) {
            label(body, getString(R.string.quest_unavailable))
            return null
        }
        fun input(key: String, title: String, initial: String, resourceId: Int,
                  type: Int = InputType.TYPE_CLASS_TEXT): EditText =
            field(body, title, pendingDraft?.getString("draft_$key") ?: initial, resourceId, type).also { input ->
                fields[key] = input
                input.doAfterTextChanged { input.error = null }
            }
        val name = input("name", "Quest name", existing?.name.orEmpty(), R.id.quest_name)
        val place = input("place", "Food place", existing?.place.orEmpty(), R.id.quest_place)
        val address = input("address", "Street, city, province, postal code", existing?.address.orEmpty(), R.id.quest_address, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS)
        val task = input("task", "Challenge", existing?.task.orEmpty(), R.id.quest_task, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        val tags = input("tags", "Tags (comma separated)", existing?.tags?.joinToString(", ").orEmpty(), R.id.quest_tags)
        val points = input("points", "Points (1-10000)", existing?.points?.toString() ?: "50", R.id.quest_points, InputType.TYPE_CLASS_NUMBER)
        val difficulties = listOf("Easy", "Medium", "Hard")
        label(body, "Difficulty")
        val difficulty = android.widget.Spinner(requireContext()).apply {
            id = R.id.quest_difficulty
            adapter = android.widget.ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, difficulties)
            val restored = pendingDraft?.getString("draft_difficulty") ?: existing?.difficulty ?: "Easy"
            setSelection(difficulties.indexOf(restored).coerceAtLeast(0))
        }
        difficultyField = difficulty
        body.addView(difficulty)
        return action(body, getString(R.string.save_quest)) {
            listOf(name, place, address, task).forEach {
                it.error = if (it.text.toString().trim().isEmpty()) getString(R.string.required_field) else null
            }
            val value = points.text.toString().trim().toIntOrNull()
            points.error = if (value == null || value !in 1..10000) getString(R.string.quest_points_error) else null
            val invalid = listOf(name, place, address, task, points).firstOrNull { it.error != null }
            if (invalid != null) {
                invalid.requestFocus()
                invalid.post { if (invalid.isAttachedToWindow) invalid.requestRectangleOnScreen(Rect(0, 0, invalid.width, invalid.height), false) }
            } else {
                // Read current saved state so editing never resets earned points or a rating.
                val current = model.quests.value.orEmpty().find { it.id == questId }
                if (questId != 0L && current == null) {
                    name.error = getString(R.string.quest_unavailable)
                    return@action
                }
                model.save(Quest(questId, name.text.toString().trim(), place.text.toString().trim(), address.text.toString().trim(),
                    task.text.toString().trim(), QuestRules.tags(tags.text.toString()), value!!,
                    current?.rating ?: 0, current?.completed ?: false, difficulty.selectedItem.toString(),
                    current?.takeIf { it.address == address.text.toString().trim() }?.latitude,
                    current?.takeIf { it.address == address.text.toString().trim() }?.longitude)) {
                    if (isAdded) parentFragmentManager.popBackStack()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingDraft?.let { outState.putAll(it) }
        fields.forEach { (key, field) -> outState.putString("draft_$key", field.text.toString()) }
        difficultyField?.selectedItem?.toString()?.let { outState.putString("draft_difficulty", it) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        fields.clear()
        difficultyField = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(id: Long) = QuestFormFragment().apply { arguments = bundleOf("questId" to id) }
    }
}
