package io.github.andru1001.centi.data

data class MergedCourse(
    val name: String,
    val shortName: String,
    val code: String,
    val credits: Int,
    val scheduleName: String,
)

object CourseMerge {
    fun merge(keep: CourseRef, other: CourseRef): MergedCourse {
        val source = if (other.name.trim().length > keep.name.trim().length) other else keep
        val name = source.name.trim()
        return MergedCourse(
            name = name,
            shortName = source.shortName.ifBlank { CourseNames.shortName(name) },
            code = keep.code.ifBlank { other.code },
            credits = if (keep.code.isBlank() && other.code.isNotBlank()) other.credits else keep.credits,
            scheduleName = keep.scheduleName.ifBlank { other.scheduleName },
        )
    }

    fun shortNameAfterRename(oldName: String, oldShort: String, newName: String): String =
        if (oldShort.isBlank() || oldShort == CourseNames.shortName(oldName)) CourseNames.shortName(newName) else oldShort
}
