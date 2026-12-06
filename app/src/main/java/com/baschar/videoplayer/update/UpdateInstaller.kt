package com.baschar.videoplayer.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Downloads only the official APK asset of this repository, verifies SHA-256, package name,
 * version and signing certificate, and then hands the file to Android's normal installer.
 * Nothing is installed silently and no unknown download server is contacted.
 */
class UpdateInstaller(private val context: Context) {

    suspend fun downloadAndVerify(
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): InstallResult = withContext(Dispatchers.IO) {
        val apkUrl = release.apkUrl ?: return@withContext InstallResult.Failure(
            "Für dieses Release ist keine APK veröffentlicht. Bitte die GitHub-Release-Seite öffnen.",
        )
        if (!GitHubReleaseClient.isOfficialAssetUrl(apkUrl)) {
            return@withContext InstallResult.Failure(
                "Die Download-Adresse ist keine offizielle GitHub-Adresse dieser App.",
            )
        }
        if (release.checksumUrl != null &&
            !GitHubReleaseClient.isOfficialAssetUrl(release.checksumUrl)
        ) {
            return@withContext InstallResult.Failure(
                "Die Prüfsummen-Adresse ist keine offizielle GitHub-Adresse dieser App.",
            )
        }

        val expectedFromAsset = release.checksumUrl?.let { checksumUrl ->
            runCatching { downloadChecksum(checksumUrl) }.getOrNull()
        }
        val expectedHash = when {
            expectedFromAsset != null && release.expectedSha256 != null &&
                expectedFromAsset != release.expectedSha256 -> {
                return@withContext InstallResult.Failure(
                    "Die veröffentlichten Prüfsummen widersprechen sich. Aus Sicherheitsgründen " +
                        "wurde der Download abgebrochen.",
                )
            }
            expectedFromAsset != null -> expectedFromAsset
            release.expectedSha256 != null -> release.expectedSha256
            else -> return@withContext InstallResult.Failure(
                "Für dieses Release ist keine SHA-256-Prüfsumme verfügbar. Bitte die offizielle " +
                    "GitHub-Release-Seite öffnen.",
            )
        }

        val updateDirectory = updateDirectory(context)
        if (!updateDirectory.exists() && !updateDirectory.mkdirs()) {
            return@withContext InstallResult.Failure(
                "Der Update-Cache konnte nicht angelegt werden.",
            )
        }
        val safeVersion = release.version.toString().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val partialFile = File(updateDirectory, "VideoPlayerApp-$safeVersion.apk.part")
        val finalFile = File(updateDirectory, "VideoPlayerApp-$safeVersion.apk")
        runCatching { partialFile.delete() }
        runCatching { finalFile.delete() }

        try {
            val actualHash = downloadApk(apkUrl, partialFile, onProgress)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                partialFile.delete()
                return@withContext InstallResult.Failure(
                    "Die SHA-256-Prüfsumme stimmt nicht. Die heruntergeladene Datei wurde verworfen.",
                )
            }

            val verification = ApkVerifier.verify(context, partialFile, release)
            if (!verification.valid) {
                partialFile.delete()
                return@withContext InstallResult.Failure(verification.message)
            }

            if (!partialFile.renameTo(finalFile)) {
                partialFile.copyTo(finalFile, overwrite = true)
                partialFile.delete()
            }
            InstallResult.Ready(finalFile)
        } catch (exception: Exception) {
            runCatching { partialFile.delete() }
            InstallResult.Failure(
                exception.message?.takeIf { it.isNotBlank() }
                    ?: "Der Download ist fehlgeschlagen. Bitte später erneut versuchen.",
            )
        }
    }

    fun cleanupOldDownloads() {
        val directory = updateDirectory(context)
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        runCatching {
            directory.listFiles()?.forEach { file ->
                if (file.lastModified() < cutoff) file.delete()
            }
        }
    }

    private fun downloadChecksum(url: String): String {
        val connection = openFollowingRedirects(url)
        try {
            checkResponse(connection)
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val builder = StringBuilder()
                val buffer = CharArray(4_096)
                var total = 0
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_CHECKSUM_BYTES) {
                        throw UpdateException("Die Prüfsummendatei ist unerwartet groß.")
                    }
                    builder.append(buffer, 0, read)
                }
                builder.toString()
            }
            val match = SHA256_PATTERN.find(text)
                ?: throw UpdateException("Die Prüfsummendatei enthält keine gültige SHA-256.")
            return match.groupValues[1].lowercase()
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadApk(
        url: String,
        target: File,
        onProgress: (Long, Long) -> Unit,
    ): String {
        val connection = openFollowingRedirects(url)
        try {
            checkResponse(connection)
            val total = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            if (total > MAX_APK_BYTES) {
                throw UpdateException("Die APK ist unerwartet groß und wurde nicht heruntergeladen.")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            target.outputStream().buffered().use { output ->
                connection.inputStream.buffered().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw UpdateException(
                                "Die APK ist größer als das erlaubte Sicherheitslimit.",
                            )
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        onProgress(downloaded, total)
                    }
                }
            }
            return digest.digest().joinToString(separator = "") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openFollowingRedirects(rawUrl: String): HttpURLConnection {
        var current = URL(rawUrl)
        repeat(MAX_REDIRECTS) {
            if (current.protocol != "https") {
                throw UpdateException("Unsichere Download-Adresse abgelehnt.")
            }
            if (!GitHubReleaseClient.isAllowedRedirectHost(current.host)) {
                throw UpdateException("Unbekannter Downloadserver abgelehnt: ${current.host}")
            }
            if (current.host == "github.com" &&
                !GitHubReleaseClient.isOfficialAssetUrl(current.toString())
            ) {
                throw UpdateException("Download außerhalb der offiziellen Release-Dateien abgelehnt.")
            }

            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "VideoPlayerApp-Update")
                setRequestProperty("Accept", "application/octet-stream")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw UpdateException("GitHub sendete eine ungültige Weiterleitung.")
                }
                current = URL(current, location)
                return@repeat
            }
            return connection
        }
        throw UpdateException("Zu viele Weiterleitungen beim Download.")
    }

    private fun checkResponse(connection: HttpURLConnection) {
        val code = connection.responseCode
        if (code !in 200..299) {
            throw UpdateException("Der Download wurde von GitHub abgelehnt (HTTP $code).")
        }
    }

    sealed interface InstallResult {
        data class Ready(val file: File) : InstallResult
        data class Failure(val message: String) : InstallResult
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val MAX_REDIRECTS = 6
        private const val MAX_CHECKSUM_BYTES = 64 * 1024
        private const val MAX_APK_BYTES = 200L * 1024L * 1024L
        private val SHA256_PATTERN = Regex("([a-fA-F0-9]{64})")

        fun updateDirectory(context: Context): File =
            File(context.cacheDir, "updates")
    }
}

/** Launches the Android package installer only after an explicit user tap. */
object ApkInstallLauncher {

    fun canInstall(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallPermissionSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }.getOrDefault(false)
        }
    }

    fun install(context: Context, apkFile: File): InstallLaunchResult {
        if (!canInstall(context)) return InstallLaunchResult.PermissionRequired
        if (!apkFile.exists()) return InstallLaunchResult.Failed

        val allowedRoot = UpdateInstaller.updateDirectory(context).canonicalFile
        val canonicalApk = runCatching { apkFile.canonicalFile }.getOrNull()
            ?: return InstallLaunchResult.Failed
        if (!canonicalApk.path.startsWith(allowedRoot.path + File.separator)) {
            return InstallLaunchResult.Failed
        }

        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalApk,
            )
        }.getOrNull() ?: return InstallLaunchResult.Failed

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrDefault(InstallLaunchResult.Failed)
    }

    enum class InstallLaunchResult {
        Launched,
        PermissionRequired,
        Failed,
    }
}
