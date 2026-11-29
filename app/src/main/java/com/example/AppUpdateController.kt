package com.example

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val APPSHUB_DOWNLOAD_PAGE =
    "https://xubilasappshub.xubilaswebdevcorp.shop/app/folio-pdf#download"
private const val UPDATE_API =
    "https://xubilasappshub.xubilaswebdevcorp.shop/api/v1/check-update"

private data class FolioUpdate(
    val versionName: String,
    val apkUrl: String,
    val force: Boolean,
    val notes: String
)

@Composable
fun FolioAppUpdateController() {
    val context = LocalContext.current
    var update by remember { mutableStateOf<FolioUpdate?>(null) }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    var downloaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) {
            runCatching {
                val packageName = context.packageName
                val info = context.packageManager.getPackageInfo(packageName, 0)
                val installedCode = PackageInfoCompat.getLongVersionCode(info)
                val url = URL("$UPDATE_API?package_name=$packageName")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("X-App-Version", installedCode.toString())
                }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    if (!json.optBoolean("success", false) ||
                        !json.optBoolean("update_available", false)
                    ) return@runCatching null

                    val apk = sequenceOf("apk_download_url", "update_url", "download_url")
                        .map { json.optString(it) }
                        .firstOrNull { it.startsWith("https://") }
                        ?: return@runCatching null

                    FolioUpdate(
                        versionName = json.optString("latest_version_name", "Latest"),
                        apkUrl = apk,
                        force = json.optBoolean("force_update", false),
                        notes = json.optString("release_notes", "")
                    )
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
    }

    fun installDownloaded(id: Long) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val apkUri = manager.getUriForDownloadedFile(id)
        if (apkUri == null) {
            error = "The APK download could not be opened. Please download it again."
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            error = "Allow Folio PDF to install unknown apps, then return and tap Install."
            downloaded = true
            downloadId = id
            return
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                    if (completedId > 0L && completedId == downloadId) {
                        downloaded = true
                        installDownloaded(completedId)
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val currentUpdate = update
    if (currentUpdate != null) {
        AlertDialog(
            onDismissRequest = { if (!currentUpdate.force) update = null },
            title = { Text("Folio PDF update available") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("Version ${currentUpdate.versionName} is ready to install.")
                    if (currentUpdate.notes.isNotBlank()) {
                        Text(currentUpdate.notes)
                    }
                    error?.let { Text(it) }
                    if (downloaded) Text("APK downloaded. Tap Install to continue.")
                }
            },
            confirmButton = {
                Button(onClick = {
                    error = null
                    if (downloaded && downloadId != null) {
                        installDownloaded(downloadId!!)
                    } else {
                        runCatching {
                            val request = DownloadManager.Request(Uri.parse(currentUpdate.apkUrl))
                                .setTitle("Folio PDF update")
                                .setDescription("Downloading version ${currentUpdate.versionName}")
                                .setMimeType("application/vnd.android.package-archive")
                                .setNotificationVisibility(
                                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                                )
                                .setAllowedOverMetered(true)
                                .setAllowedOverRoaming(false)
                                .setDestinationInExternalFilesDir(
                                    context,
                                    android.os.Environment.DIRECTORY_DOWNLOADS,
                                    "FolioPDF-update.apk"
                                )
                            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                            downloadId = manager.enqueue(request)
                        }.onFailure { error = it.message ?: "Unable to start the download." }
                    }
                }) {
                    Text(if (downloaded) "Install" else "Download update")
                }
            },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    if (error != null) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(APPSHUB_DOWNLOAD_PAGE))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }) { Text("Open AppsHub") }
                    }
                    if (!currentUpdate.force) {
                        TextButton(onClick = { update = null }) { Text("Later") }
                    }
                }
            }
        )
    }
}
