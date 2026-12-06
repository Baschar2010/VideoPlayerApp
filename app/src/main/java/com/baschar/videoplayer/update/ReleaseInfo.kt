package com.baschar.videoplayer.update

import org.json.JSONObject

/** Verified data derived from an official GitHub release response. */
data class ReleaseInfo(
    val tag: String,
    val version: AppVersion,
    val name: String,
    val notes: String,
    val publishedAtMillis: Long?,
    val htmlUrl: String,
    val apkUrl: String?,
    val checksumUrl: String?,
    val expectedSha256: String?,
    val critical: Boolean,
) {

    fun toJson(): String = JSONObject().apply {
        put(KEY_TAG, tag)
        put(KEY_VERSION, version.toString())
        put(KEY_NAME, name)
        put(KEY_NOTES, notes)
        put(KEY_PUBLISHED_AT, publishedAtMillis ?: JSONObject.NULL)
        put(KEY_HTML_URL, htmlUrl)
        put(KEY_APK_URL, apkUrl ?: JSONObject.NULL)
        put(KEY_CHECKSUM_URL, checksumUrl ?: JSONObject.NULL)
        put(KEY_SHA256, expectedSha256 ?: JSONObject.NULL)
        put(KEY_CRITICAL, critical)
    }.toString()

    companion object {
        private const val KEY_TAG = "tag"
        private const val KEY_VERSION = "version"
        private const val KEY_NAME = "name"
        private const val KEY_NOTES = "notes"
        private const val KEY_PUBLISHED_AT = "published_at"
        private const val KEY_HTML_URL = "html_url"
        private const val KEY_APK_URL = "apk_url"
        private const val KEY_CHECKSUM_URL = "checksum_url"
        private const val KEY_SHA256 = "sha256"
        private const val KEY_CRITICAL = "critical"

        fun fromJson(raw: String?): ReleaseInfo? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val json = JSONObject(raw)
                val version = AppVersion.parse(json.optString(KEY_VERSION)) ?: return null
                ReleaseInfo(
                    tag = json.getString(KEY_TAG),
                    version = version,
                    name = json.optString(KEY_NAME),
                    notes = json.optString(KEY_NOTES),
                    publishedAtMillis = json.optLong(KEY_PUBLISHED_AT).takeIf {
                        !json.isNull(KEY_PUBLISHED_AT) && it > 0L
                    },
                    htmlUrl = json.getString(KEY_HTML_URL),
                    apkUrl = json.optString(KEY_APK_URL).takeIf { it.isNotBlank() },
                    checksumUrl = json.optString(KEY_CHECKSUM_URL).takeIf { it.isNotBlank() },
                    expectedSha256 = json.optString(KEY_SHA256)
                        .takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }
                        ?.lowercase(),
                    critical = json.optBoolean(KEY_CRITICAL, false),
                )
            }.getOrNull()
        }
    }
}
