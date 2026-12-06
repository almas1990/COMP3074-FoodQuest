package com.comp3074.foodquest.data

import com.comp3074.foodquest.domain.MemberValidation

class QuestRepository(private val database: FoodQuestDatabase) {
    private val dao = database.questDao()

    fun quests(): List<Quest> = dao.quests()

    fun save(quest: Quest): Long {
        require(quest.name.isNotBlank() && quest.place.isNotBlank() && quest.address.isNotBlank() && quest.task.isNotBlank())
        require(quest.points in 1..10000 && quest.rating in 0..5)
        require(quest.difficulty in listOf("Easy", "Medium", "Hard"))
        require((quest.latitude == null) == (quest.longitude == null))
        if (quest.latitude != null && quest.longitude != null) validateLocation(quest.latitude, quest.longitude)
        val clean = quest.copy(name = quest.name.trim(), place = quest.place.trim(),
            address = quest.address.trim(), task = quest.task.trim())
        return if (quest.id == 0L) dao.insert(clean) else {
            check(dao.update(clean) == 1)
            quest.id
        }
    }

    fun delete(id: Long) = dao.delete(id)
    fun complete(id: Long) = dao.complete(id)
    fun rate(id: Long, rating: Int) {
        require(rating in 1..5)
        dao.rate(id, rating)
    }

    fun members(): List<TeamMember> = dao.members()

    fun setLocation(id: Long, latitude: Double, longitude: Double) {
        validateLocation(latitude, longitude)
        check(dao.setLocation(id, latitude, longitude) == 1)
    }

    private fun validateLocation(latitude: Double, longitude: Double) {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }

    fun saveMember(member: TeamMember) {
        val clean = MemberValidation.clean(member)
        require(MemberValidation.errors(clean).valid) { "Check the member name, email and phone." }
        if (clean.id == 0L) dao.insertMember(clean)
        else check(dao.updateMember(clean) == 1)
    }

    fun close() = database.close()
}
