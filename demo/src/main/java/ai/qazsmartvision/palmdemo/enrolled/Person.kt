package ai.qazsmartvision.palmdemo.enrolled

/** An enrolled person. Immutable snapshot; PalmStore returns fresh copies after changes. */
internal data class Person(
    val id: String,
    val name: String,
    val enrolledAt: Long,
    val photoCount: Int,
)
