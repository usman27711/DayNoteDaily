package com.daynotedaily.app

import java.time.LocalDate
import java.util.UUID

enum class LifeKind { HABIT, GOAL, NOTE, WELLNESS, BUDGET, CHECKLIST }
data class LifeItem(
    val id: String = UUID.randomUUID().toString(), val kind: LifeKind,
    val title: String = "", val category: String = "", val note: String = "",
    val date: String = today(), val value: Long = 0, val target: Long = 0
) {
    fun checked(): LifeItem {
        require(UUID.fromString(id).toString() == id)
        require(title.isNotBlank() && title.length <= 150 && category.length <= 100 && note.length <= 10000)
        require(date.length == 10 && LocalDate.parse(date).year in 1..9999)
        require(value >= 0 && target >= 0)
        when(kind) {
            LifeKind.GOAL -> require(target in 1..1000000 && value <= target)
            LifeKind.WELLNESS -> require(value <= 100 && target <= 1440 && category in listOf("Low","Okay","Good","Great"))
            LifeKind.BUDGET -> require(target in 1..999999999999L && date.endsWith("-01"))
            LifeKind.CHECKLIST -> require(value in 0..1)
            else -> Unit
        }
        return this
    }
}
data class HabitDay(val id: String, val date: String)
data class LifeData(val items: List<LifeItem> = emptyList(), val days: List<HabitDay> = emptyList()) {
    fun of(kind: LifeKind) = items.filter { it.kind == kind }
    fun completed(id: String, date: String) = days.any { it.id == id && it.date == date }
    fun streak(id: String, date: String): Int {
        val marked = days.filter { it.id == id }.map { it.date }.toHashSet()
        var d = LocalDate.parse(date)
        if(d.toString() !in marked) d = d.minusDays(1)
        var count = 0
        while(d.toString() in marked) { count++; d = d.minusDays(1) }
        return count
    }
    fun checked(): LifeData {
        items.forEach { it.checked() }
        require(items.map { it.id }.distinct().size == items.size)
        require(of(LifeKind.WELLNESS).map { it.date }.distinct().size == of(LifeKind.WELLNESS).size)
        val habits = of(LifeKind.HABIT).associateBy { it.id }
        require(days.distinct().size == days.size)
        days.forEach { d ->
            require(d.date.length == 10 && LocalDate.parse(d.date).year in 1..9999 && habits.containsKey(d.id))
            require(d.date >= habits.getValue(d.id).date)
        }
        return this
    }
}
fun LifeItem.budgetSpent(expenses: List<Expense>): Long = expenses.filter {
    it.kind == "Expense" && it.date.startsWith(date.take(7)) &&
        (category.isBlank() || it.category.equals(category, ignoreCase = true))
}.sumOf { it.amount }
