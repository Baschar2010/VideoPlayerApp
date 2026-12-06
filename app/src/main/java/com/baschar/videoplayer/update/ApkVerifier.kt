package com.baschar.videoplayer.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * Authenticity check before handing an update to Android's package installer.
 *
 * A matching SHA-256 proves integrity. Comparing the APK signing certificate with the installed
 * app proves that the file was signed by the same key; Android would also enforce this during
 * installation, but checking first gives the user a clear error and avoids pointless installs.
 */
object ApkVerifier {

    fun verify(context: Context, apkFile: File, release: ReleaseInfo): VerificationResult {
        val packageManager = context.packageManager
        val flags = signingFlags()
        val archiveInfo = packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: return VerificationResult(false, "Die heruntergeladene Datei ist keine gültige APK.")

        if (archiveInfo.packageName != context.packageName) {
            return VerificationResult(
                false,
                "Die APK gehört nicht zu dieser App (Paket: ${archiveInfo.packageName}).",
            )
        }

        val archiveVersion = AppVersion.parse(archiveInfo.versionName)
        if (archiveVersion != release.version) {
            return VerificationResult(
                false,
                "Die APK-Version (${archiveInfo.versionName ?: "unbekannt"}) passt nicht zum Release " +
                    "(${release.version}).",
            )
        }

        val installedInfo = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(context.packageName, flags)
        }.getOrNull() ?: return VerificationResult(
            false,
            "Die installierte App konnte nicht geprüft werden.",
        )

        val archiveCode = versionCode(archiveInfo)
        val installedCode = versionCode(installedInfo)
        if (archiveCode <= installedCode) {
            return VerificationResult(
                false,
                "Die angebotene APK ist nicht neuer als die installierte Version.",
            )
        }

        val installedSignatures = certificateHashes(installedInfo)
        val archiveSignatures = certificateHashes(archiveInfo)
        if (installedSignatures.isEmpty() || archiveSignatures.isEmpty()) {
            return VerificationResult(false, "Die Signatur der APK konnte nicht gelesen werden.")
        }
        if (installedSignatures != archiveSignatures) {
            return VerificationResult(
                false,
                "Die Signatur der heruntergeladenen APK stimmt nicht mit der installierten App überein. " +
                    "Die Datei wurde aus Sicherheitsgründen verworfen.",
            )
        }

        return VerificationResult(true, "Signatur und Version sind gültig.")
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    private fun certificateHashes(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures
            ?.filterNotNull()
            ?.map { signature ->
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .toHex()
            }
            ?.toSet()
            .orEmpty()
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte.toInt() and 0xff)
    }

    data class VerificationResult(
        val valid: Boolean,
        val message: String,
    )
}
