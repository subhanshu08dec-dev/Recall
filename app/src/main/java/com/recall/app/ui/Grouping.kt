package com.recall.app.ui

import com.recall.app.data.TopicEntity

/*
 * One place that decides how topics are organised: Subject → Chapter → Topic / lecture.
 * Names are compared ignoring case and extra spaces, so "history", "History " and "HISTORY"
 * are always the same subject, and "Lecture 10" sorts after "Lecture 2".
 */

const val NO_SUBJECT = "General"
const val NO_CHAPTER = "General"

private val spaces = Regex("\\s+")
private val chunks = Regex("\\d+|\\D+")
private val trailingNumber = Regex("^(.*?)(\\d+)\\s*$")

fun normKey(s: String): String = s.trim().replace(spaces, " ").lowercase()

/** Natural order: "Lecture 2" < "Lecture 10". */
val NaturalOrder: Comparator<String> = Comparator { a, b ->
    val x = chunks.findAll(a.lowercase()).map { it.value }.toList()
    val y = chunks.findAll(b.lowercase()).map { it.value }.toList()
    var i = 0
    var result = 0
    while (result == 0 && i < x.size && i < y.size) {
        val p = x[i]
        val q = y[i]
        result = if (p[0].isDigit() && q[0].isDigit()) {
            val n1 = p.trimStart('0')
            val n2 = q.trimStart('0')
            if (n1.length != n2.length) n1.length.compareTo(n2.length) else n1.compareTo(n2)
        } else {
            p.compareTo(q)
        }
        i++
    }
    if (result != 0) result else x.size.compareTo(y.size)
}

class Group<T>(val key: String, val name: String, val items: List<T>)

/** Groups by a label, ignoring case and spacing; the most-used spelling becomes the title. */
fun <T> groupByLabel(items: List<T>, fallback: String, label: (T) -> String): List<Group<T>> =
    items.groupBy { normKey(label(it)).ifEmpty { normKey(fallback) } }
        .map { (key, list) ->
            val spelling = list.map { label(it).trim().replace(spaces, " ") }.filter { it.isNotEmpty() }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: fallback
            Group(key, spelling, list)
        }
        .sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }

fun subjectName(t: TopicEntity) = t.subject.trim().ifEmpty { NO_SUBJECT }
fun chapterName(t: TopicEntity) = t.chapter.trim().ifEmpty { NO_CHAPTER }

/** "Lecture 2, 3, 4, 5" from ["Lecture 2", "Lecture 3", …]; falls back to the plain names. */
fun lectureTitle(names: List<String>): String {
    val sorted = names.map { it.trim() }.filter { it.isNotEmpty() }.sortedWith(NaturalOrder)
    if (sorted.isEmpty()) return "Topic"
    val numbered = LinkedHashMap<Pair<String, String>, MutableList<String>>()
    val plain = mutableListOf<String>()
    for (n in sorted) {
        val m = trailingNumber.matchEntire(n)
        val prefix = m?.groupValues?.get(1)?.trim()
        if (m != null && !prefix.isNullOrEmpty()) {
            numbered.getOrPut(prefix.lowercase() to prefix) { mutableListOf() }
                .add(m.groupValues[2].trimStart('0').ifEmpty { "0" })
        } else {
            plain.add(n)
        }
    }
    val parts = numbered.map { (k, nums) -> "${k.second} ${nums.joinToString(", ")}" } + plain
    return parts.joinToString(" · ")
}

/** A home-screen revision card: everything due in one chapter of one subject. */
class RevisionGroup(val key: String, val subject: String, val chapter: String, val topics: List<TopicEntity>)

fun buildRevisionGroups(active: List<TopicEntity>, today: Long): List<RevisionGroup> {
    val due = active.filter { !it.archived && it.nextDue <= today }
    val groups = ArrayList<RevisionGroup>()
    for (s in groupByLabel(due, NO_SUBJECT) { it.subject }) {
        for (c in groupByLabel(s.items, NO_CHAPTER) { it.chapter }) {
            groups.add(RevisionGroup("${s.key}/${c.key}", s.name, c.name, c.items.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }))
        }
    }
    // Most overdue first, then alphabetical.
    return groups.sortedWith(compareBy<RevisionGroup> { g -> g.topics.minOf { it.nextDue } }.thenBy { it.subject.lowercase() }.thenBy { it.chapter.lowercase() })
}
