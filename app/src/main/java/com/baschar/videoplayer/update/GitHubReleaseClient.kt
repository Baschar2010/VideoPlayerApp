package com.baschar.videoplayer.update

import com.baschar.videoplayer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Reads only the official GitHub Releases API of this repository. It is the sole network request
 * of the app; no analytics, no user account, no third-party servers.
 */
class GitHubReleaseClient {

    suspend fun fetchLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/" +
            "${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"
        val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "VideoPlayerApp/${BuildConfig.VERSION_NAME}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }

        try {
            val code = connection.responseCode
            when {
                code == HttpURLConnection.HTTP_NOT_FOUND -> null // repository has no published release yet
                code == 403 || code == 429 -> throw UpdateException(
                    "GitHub begrenzt gerade die Anzahl der Update-Abfragen. Bitte später erneut versuchen.",
                )
                code !in 200..299 -> throw UpdateException(
                    "GitHub antwortete mit HTTP $code. Bitte später erneut versuchen.",
                )
                else -> parseRelease(readLimitedText(connection, MAX_RESPONSE_BYTES))
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRelease(body: String): ReleaseInfo? {
        val json = runCatching { JSONObject(body) }.getOrElse {
            throw UpdateException("Die GitHub-Antwort war kein gültiges JSON.")
        }
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) return null

        val tag = json.optString("tag_name").trim()
        if (tag.isEmpty()) throw UpdateException("Das Release enthält keine Versionsnummer.")
        val version = AppVersion.parse(tag)
            ?: throw UpdateException("Ungültige Versionsnummer im Release: $tag")

        val htmlUrl = json.optString("html_url").takeIf { isOfficialReleasePage(it) }
            ?: throw UpdateException("Das Release enthält keine gültige GitHub-Seite.")

        val notes = json.optString("body").orEmpty()
        val name = json.optString("name").takeIf { it.isNotBlank() } ?: tag
        val publishedAtMillis = parseIsoDate(json.optString("published_at"))

        val assets = mutableListOf<ReleaseAsset>()
        val assetsJson = json.optJSONArray("assets")
        if (assetsJson != null) {
            for (index in 0 until assetsJson.length()) {
                val asset = assetsJson.optJSONObject(index) ?: continue
                val assetName = asset.optString("name")
                val assetUrl = asset.optString("browser_download_url")
                if (assetName.isNotBlank() && isOfficialAssetUrl(assetUrl)) {
                    assets += ReleaseAsset(
                        name = assetName,
                        url = assetUrl,
                        sizeBytes = asset.optLong("size", 0L),
                    )
                }
            }
        }

        val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        val preferredApk = apkAssets.firstOrNull {
            it.name.contains(version.toString(), ignoreCase = true)
        } ?: apkAssets.firstOrNull()

        val checksumAsset = preferredApk?.let { apk ->
            assets.firstOrNull { it.name.equals("${apk.name}.sha256", ignoreCase = true) }
                ?: assets.firstOrNull {
                    it.name.endsWith(".sha256", ignoreCase = true) &&
                        it.name.contains(apk.name.substringBeforeLast('.'), ignoreCase = true)
                }
        }

        val critical = CRITICAL_PATTERN.containsMatchIn(name) ||
            CRITICAL_PATTERN.containsMatchIn(notes)

        return ReleaseInfo(
            tag = tag,
            version = version,
            name = name,
            notes = notes,
            publishedAtMillis = publishedAtMillis,
            htmlUrl = htmlUrl,
            apkUrl = preferredApk?.url,
            checksumUrl = checksumAsset?.url,
            expectedSha256 = extractSha256FromReleaseBody(notes),
            critical = critical,
        )
    }

    private fun readLimitedText(connection: HttpURLConnection, maxBytes: Int): String {
        val builder = StringBuilder()
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(8_192)
            var total = 0
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw UpdateException("Die GitHub-Antwort war unerwartet groß.")
                }
                builder.append(buffer, 0, read)
            }
        }
        return builder.toString()
    }

    private fun parseIsoDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        )
        for (pattern in patterns) {
            val result = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(raw)?.time
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    internal fun extractSha256FromReleaseBody(notes: String): String? {
        // Documented release format: a line such as
        // SHA256: 0123456789abcdef...
        val match = SHA256_LINE_PATTERN.find(notes) ?: return null
        return match.groupValues[1].lowercase()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

        private val CRITICAL_PATTERN = Regex(
            """\[\s*(critical|security|sicherheit|sicherheitsupdate)\s*\]""",
            RegexOption.IGNORE_CASE,
        )
        private val SHA256_LINE_PATTERN = Regex(
            """(?im)^\s*(?:sha-?256|prüfsumme)\s*[:=]\s*([a-f0-9]{64})\s*$""",
        )

        val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com",
        )

        fun isOfficialReleasePage(url: String): Boolean {
            val parsed = runCatching { URL(url) }.getOrNull() ?: return false
            if (parsed.protocol != "https" || parsed.host != "github.com") return false
            return parsed.path.startsWith("/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/")
        }

        fun isOfficialAssetUrl(url: String): Boolean {
            val parsed = runCatching { URL(url) }.getOrNull() ?: return false
            if (parsed.protocol != "https" || parsed.host !in ALLOWED_DOWNLOAD_HOSTS) return false
            if (parsed.host == "github.com") {
                return parsed.path.startsWith(
                    "/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/download/",
                )
            }
            return true
        }

        fun isAllowedRedirectHost(host: String): Boolean = host in ALLOWED_DOWNLOAD_HOSTS
    }

    data class ReleaseAsset(
        val name: String,
        val url: String,
        val sizeBytes: Long,
    )
}

class UpdateException(message: String) : Exception(message)
