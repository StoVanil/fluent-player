package io.github.zennmn.fluentplayer.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    SIGNATURE_MISMATCH,
    FILE_MISSING,
    FAILED,
}

fun doSignatureDigestsMatch(
    installedDigests: Set<String>,
    archiveDigests: Set<String>,
): Boolean {
    if (installedDigests.isEmpty() || archiveDigests.isEmpty()) return true
    val normInstalled = installedDigests.map { it.lowercase() }.toSet()
    val normArchive = archiveDigests.map { it.lowercase() }.toSet()
    return normInstalled.intersect(normArchive).isNotEmpty()
}

fun shouldBlockForSignatureMismatch(
    installedPackageName: String,
    archivePackageName: String?,
    installedDigests: Set<String>,
    archiveDigests: Set<String>,
): Boolean {
    if (!archivePackageName.isNullOrBlank() && archivePackageName != installedPackageName) {
        return false
    }
    return !doSignatureDigestsMatch(installedDigests, archiveDigests)
}

object ApkUpdateInstaller {

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Suppress("DEPRECATION")
    private fun extractCertDigests(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pkgInfo.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            pkgInfo.signatures
        } ?: return emptySet()
        return sigs.map { sha256Hex(it.toByteArray()) }.toSet()
    }

    @Suppress("DEPRECATION")
    fun readInstalledSigningDigests(context: Context): Set<String> = runCatching {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(context.packageName, flags)
        }
        extractCertDigests(pkgInfo)
    }.getOrDefault(emptySet())

    @Suppress("DEPRECATION")
    fun readArchiveSigningDigests(context: Context, apkPath: String): Set<String> = runCatching {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageArchiveInfo(apkPath, flags)
        }
        extractCertDigests(pkgInfo)
    }.getOrDefault(emptySet())

    @Suppress("DEPRECATION")
    fun readArchivePackageName(context: Context, apkPath: String): String? = runCatching {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            pm.getPackageArchiveInfo(apkPath, 0)
        }
        pkgInfo?.packageName
    }.getOrNull()

    fun launchApkInstall(context: Context, apkPath: String): InstallLaunchResult {
        val file = File(apkPath)
        if (!file.exists() || !file.isFile) {
            return InstallLaunchResult.FILE_MISSING
        }

        val installedDigests = readInstalledSigningDigests(context)
        val archiveDigests = readArchiveSigningDigests(context, file.absolutePath)
        val archivePackageName = readArchivePackageName(context, file.absolutePath)
        if (
            shouldBlockForSignatureMismatch(
                installedPackageName = context.packageName,
                archivePackageName = archivePackageName,
                installedDigests = installedDigests,
                archiveDigests = archiveDigests,
            )
        ) {
            return InstallLaunchResult.SIGNATURE_MISMATCH
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return runCatching {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
            }.getOrElse { InstallLaunchResult.FAILED }
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse { InstallLaunchResult.FAILED }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
