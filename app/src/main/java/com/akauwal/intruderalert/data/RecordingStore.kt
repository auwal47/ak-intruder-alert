package com.akauwal.intruderalert.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Videos live in app-private storage (filesDir/recordings): no other app can read them. */
class RecordingStore(context: Context) {
    private val appContext = context.applicationContext
    val dir: File = File(appContext.filesDir, "recordings").apply { mkdirs() }

    fun newFile(): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir, "INTRUDER_$stamp.mp4")
    }

    fun list(): List<File> =
        dir.listFiles { f -> f.isFile && f.extension == "mp4" && f.length() > 0 }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun totalBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun saveAppName(videoFile: File, appName: String) {
        if (!isInside(videoFile)) return
        val metadata = File(dir, "${videoFile.nameWithoutExtension}.app.txt")
        metadata.writeText(appName)
    }

    fun appName(videoFile: File): String {
        if (!isInside(videoFile)) return "Unknown app"
        val metadata = File(dir, "${videoFile.nameWithoutExtension}.app.txt")
        return try {
            metadata.readText().trim().takeIf { it.isNotBlank() } ?: "Unknown app"
        } catch (_: Exception) {
            "Unknown app"
        }
    }

    fun delete(file: File): Boolean {
        if (!isInside(file) || !file.delete()) return false
        File(dir, "${file.nameWithoutExtension}.app.txt").delete()
        return true
    }

    fun deleteAll() { dir.listFiles()?.forEach { it.delete() } }

    fun isInside(file: File): Boolean =
        file.canonicalPath.startsWith(dir.canonicalPath + File.separator)

    /** Copies every recording into a folder chosen by the user (Storage Access Framework). */
    fun exportAll(treeUri: Uri): Int {
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        var count = 0
        for (f in list()) {
            try {
                val doc = DocumentsContract.createDocument(
                    appContext.contentResolver, parent, "video/mp4", f.name) ?: continue
                appContext.contentResolver.openOutputStream(doc)?.use { out ->
                    f.inputStream().use { it.copyTo(out) }
                    count++
                }
            } catch (e: Exception) { /* skip this file, continue with others */ }
        }
        return count
    }
}
