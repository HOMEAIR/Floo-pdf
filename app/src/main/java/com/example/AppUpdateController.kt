package com.example

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var downloadStatus by remember { mutableStateOf("Preparing download…") }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val packageName = context.packageName
                val info = context.packageManager.getPackageInfo(packageName, 0)
                val installedCode = PackageInfoCompat.getLongVersionCode(info)
                val connection = (URL("$UPDATE_API?package_name=$packageName")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("X-App-Version", installedCode.toString())
                }
                try {
                    val responseCode = connection.responseCode
                    val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (responseCode !in 200..299) {
                        error = "Update service returned HTTP $responseCode. Please try again."
                        return@runCatching null
                    }
                    val root = JSONObject(body)
                    val data = root.optJSONObject("data")
                        ?: root.optJSONObject("result")
                        ?: root
                    val success = data.optBoolean("success", root.optBoolean("success", true))
                    val hasUpdate = data.optBoolean("update_available",
                        data.optBoolean("updateAvailable", false))
                    if (!success || !hasUpdate) return@runCatching null

                    val apk = sequenceOf("apk_download_url", "apk_url", "update_url", "download_url")
                        .map { data.optString(it, "").trim() }
                        .firstOrNull { it.startsWith("https://") || it.startsWith("http://") }
                        ?: run {
                            error = "An update is available, but the APK download link is missing."
                            return@runCatching null
                        }
                    val force = sequenceOf("force_update", "forceUpdate", "is_force_update", "mandatory_update")
                        .any { key -> data.optBoolean(key, false) }
                    FolioUpdate(
                        versionName = data.optString("latest_version_name",
                            data.optString("version_name", "Latest")),
                        apkUrl = apk,
                        force = force,
                        notes = data.optString("release_notes", data.optString("whats_new", ""))
                    )
                } finally {
                    connection.disconnect()
                }
            }.onFailure {
                error = it.message ?: "Unable to contact the update service."
            }.getOrNull()
        }
        update = result
    }

    fun installDownloaded(id: Long) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val apkUri = manager.getUriForDownloadedFile(id)
        if (apkUri == null) {
            error = "The APK file is not available. Please download it again."
            downloaded = false
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            error = "Allow Folio PDF to install unknown apps in Settings, then return and tap Install."
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        runCatching {
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        }.onFailure {
            error = it.message ?: "Android could not open the package installer."
        }
    }

    // DownloadManager broadcasts originate outside this app; EXPORTED is required to receive them.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                    if (completedId > 0L && completedId == downloadId) {
                        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        val query = DownloadManager.Query().setFilterById(completedId)
                        manager.query(query)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                    downloaded = true
                                    downloading = false
                                    progress = 1f
                                    downloadStatus = "Download complete. Ready to install."
                                } else {
                                    downloading = false
                                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                                    error = "Download failed (code $reason). Tap Retry to try again."
                                    downloadStatus = "Download failed"
                                }
                            }
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    // Poll DownloadManager so progress is visible even if a completion broadcast is delayed.
    LaunchedEffect(downloadId) {
        val id = downloadId ?: return@LaunchedEffect
        downloading = true
        while (downloading && !downloaded) {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    if (total > 0L) progress = (soFar.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    when (status) {
                        DownloadManager.STATUS_PENDING -> downloadStatus = "Waiting for network…"
                        DownloadManager.STATUS_RUNNING -> downloadStatus = if (total > 0L) {
                            "Downloading… ${(progress * 100).toInt()}%"
                        } else "Downloading…"
                        DownloadManager.STATUS_PAUSED -> downloadStatus = "Download paused. Waiting to resume…"
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            downloaded = true
                            downloading = false
                            progress = 1f
                            downloadStatus = "Download complete. Ready to install."
                        }
                        DownloadManager.STATUS_FAILED -> {
                            downloading = false
                            val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                            error = "Download failed (code $reason). Tap Retry to try again."
                            downloadStatus = "Download failed"
                        }
                    }
                } else {
                    downloading = false
                    error = "Download task was not found. Please retry."
                }
            }
            if (downloading && !downloaded) delay(500L)
        }
    }

    val currentUpdate = update
    if (currentUpdate != null) {
        Dialog(
            onDismissRequest = { if (!currentUpdate.force) update = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = !currentUpdate.force,
                dismissOnClickOutside = !currentUpdate.force
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (currentUpdate.force) "Update required" else "Folio PDF update available",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Version ${currentUpdate.versionName} is ready to install.")
                    if (currentUpdate.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(currentUpdate.notes)
                    }
                    if (downloading || downloaded) {
                        Spacer(Modifier.height(24.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(downloadStatus)
                    }
                    error?.let {
                        Spacer(Modifier.height(12.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(28.dp))
                    Button(
                        enabled = !downloading,
                        onClick = {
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
                                            context, android.os.Environment.DIRECTORY_DOWNLOADS,
                                            "FolioPDF-update.apk"
                                        )
                                    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    downloadId = manager.enqueue(request)
                                    downloaded = false
                                    downloading = true
                                    progress = 0f
                                    downloadStatus = "Starting download…"
                                }.onFailure {
                                    error = it.message ?: "Unable to start the download."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(when {
                            downloaded -> "Install update"
                            downloading -> "Downloading…"
                            error != null -> "Retry download"
                            else -> "Download update"
                        })
                    }
                    if (!currentUpdate.force) {
                        TextButton(
                            onClick = { update = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Later") }
                    }
                    if (error != null) {
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(APPSHUB_DOWNLOAD_PAGE))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open AppsHub instead") }
                    }
                }
            }
        }
    }
}
