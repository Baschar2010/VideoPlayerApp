package com.baschar.videoplayer.update

/**
 * Semantic version used for GitHub release tags. Accepts an optional leading "v", one to four
 * numeric components and an ignored pre-release/build suffix. Returns null for invalid input;
 * update checks then fail safely instead of pretending an update exists.
 */
data class AppVersion(
    val major: Int,
    val minor: Int = 0,
    val patch: Int = 0,
    val build: Int = 0,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        major.compareTo(other.major).let { if (it != 0) return it }
        minor.compareTo(other.minor).let { if (it != 0) return it }
        patch.compareTo(other.patch).let { if (it != 0) return it }
        return build.compareTo(other.build)
    }

    override fun toString(): String = "$major.$minor.$patch" +
        if (build > 0) ".$build" else ""

    companion object {
        private val VERSION_REGEX = Regex(
            """^[vV]?(\d{1,9})(?:\.(\d{1,9}))?(?:\.(\d{1,9}))?(?:\.(\d{1,9}))?(?:[-+][0-9A-Za-z][0-9A-Za-z.-]*)?$""",
        )

        fun parse(raw: String?): AppVersion? {
            val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val match = VERSION_REGEX.matchEntire(text) ?: return null
            val parts = match.groupValues.drop(1).map { group ->
                if (group.isEmpty()) 0 else group.toIntOrNull() ?: return null
            }
            return AppVersion(
                major = parts[0],
                minor = parts[1],
                patch = parts[2],
                build = parts[3],
            )
        }
    }
}
