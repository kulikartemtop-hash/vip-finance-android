package com.example.vipfinance

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AutoBackupEntry(
    val file: File,
    val displayName: String,
    val sizeKb: Long,
    val timestamp: Long
)

object AutoBackupManager {
    private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_KEEP = 8

    private fun backupDir(context: Context): File {
        val dir = File(context.cacheDir, "auto_backups")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun runIfDue(context: Context, store: FinanceStore) {
        if (!store.loadAutoBackupEnabled()) return
        val now = System.currentTimeMillis()
        val last = store.loadLastAutoBackupTime()
        if (now - last >= WEEK_MS) {
            createSnapshot(context, store)
        }
    }

    fun createSnapshot(context: Context, store: FinanceStore): AutoBackupEntry? = runCatching {
        val dir = backupDir(context)
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
        val file = File(dir, "vip_backup_$stamp.json")
        file.writeText(store.exportBackupJson(), Charsets.UTF_8)
        store.saveLastAutoBackupTime(System.currentTimeMillis())

        val all = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        all.drop(MAX_KEEP).forEach { runCatching { it.delete() } }

        AutoBackupEntry(
            file = file,
            displayName = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(file.lastModified())),
            sizeKb = (file.length() / 1024L).coerceAtLeast(1L),
            timestamp = file.lastModified()
        )
    }.getOrNull()

    fun listSnapshots(context: Context): List<AutoBackupEntry> {
        val dir = backupDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                AutoBackupEntry(
                    file = f,
                    displayName = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(f.lastModified())),
                    sizeKb = (f.length() / 1024L).coerceAtLeast(1L),
                    timestamp = f.lastModified()
                )
            }
            .orEmpty()
    }

    fun shareSnapshot(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Поделиться автобэкапом"))
        }
    }
}
