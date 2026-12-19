package io.github.andru1001.centi.data

data class CourseRef(
    val id: Long,
    val name: String,
    val shortName: String = "",
    val code: String = "",
    val credits: Int = 3,
    val scheduleName: String = "",
)
