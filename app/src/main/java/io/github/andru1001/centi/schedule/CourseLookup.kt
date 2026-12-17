package io.github.andru1001.centi.schedule

import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.CourseRef

object CourseLookup {
    const val SYLLABUS_MIN = 0.75

    fun similarity(a: String, b: String): Double? =
        listOfNotNull(CourseMatcher.score(a, b), CourseMatcher.score(b, a)).maxOrNull()

    fun forSyllabus(name: String, code: String, courses: List<CourseRef>): Long? {
        val c = code.trim()
        if (c.isNotEmpty()) courses.firstOrNull { it.code.trim() == c }?.let { return it.id }
        if (name.isBlank()) return null
        val key = CourseNames.key(name)
        courses.firstOrNull { CourseNames.key(it.name) == key }?.let { return it.id }
        val scored = courses
            .filter { c.isEmpty() || it.code.isBlank() }
            .mapNotNull { course ->
                listOf(course.name, course.scheduleName, course.shortName)
                    .filter { it.isNotBlank() }
                    .mapNotNull { similarity(it, name) }
                    .maxOrNull()
                    ?.let { course.id to it }
            }
            .filter { it.second >= SYLLABUS_MIN }
            .sortedByDescending { it.second }
        if (scored.isEmpty()) return null
        if (scored.size > 1 && scored[0].second - scored[1].second < 0.01) return null
        return scored[0].first
    }

    fun forSchedule(rawName: String, courses: List<CourseRef>): Long? {
        val key = CourseMatcher.key(rawName)
        if (key.isEmpty()) return null
        courses.firstOrNull { it.scheduleName.isNotEmpty() && CourseMatcher.key(it.scheduleName) == key }
            ?.let { return it.id }
        return CourseMatcher.best(rawName, courses.map { it.id to it.name })
    }
}
