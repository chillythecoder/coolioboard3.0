package com.coolioboard.app.root

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Everything Coolio Board does with root lives in this single, isolated
 * class, by design:
 *
 *  - It never attempts to obtain root itself. No exploit code, no bundled
 *    kernel payloads, no automatic flashing of anything. If the headset
 *    isn't already rooted through a root manager the user installed
 *    themselves (Magisk, APatch, KernelSU, SukiSU Nova, ...), every method
 *    here safely reports [RootOperationResult.NotAvailable] and nothing else
 *    in the app changes behavior.
 *  - Every command it runs through `su` is narrow, logged, and has a defined
 *    undo step. [disableAndUndo] replays the log in reverse.
 *  - See /docs/ROOT.md for exactly what this can and can't do, including why
 *    most devices will refuse the one system change this class attempts.
 */
class RootManager(context: Context) {

    private val appContext = context.applicationContext
    private val auditLogFile = File(appContext.filesDir, "root_audit_log.json")

    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("which", "su").redirectErrorStream(true).start()
            val finished = process.waitFor(3, TimeUnit.SECONDS)
            val path = if (finished) process.inputStream.bufferedReader().readLine()?.trim() else null
            finished && process.exitValue() == 0 && !path.isNullOrEmpty()
        }.getOrDefault(false) || COMMON_SU_PATHS.any { File(it).exists() }
    }

    /**
     * Requests exactly one thing from the root manager: granting this app's
     * own CAPTURE_AUDIO_OUTPUT permission, so [com.coolioboard.app.audio.SharedAudioManager]
     * can attempt to use the platform's standard remote-submix audio path.
     * Nothing about the device's shared system state is touched.
     */
    suspend fun enableAudioBridge(): RootOperationResult = withContext(Dispatchers.IO) {
        if (!isRootAvailable()) return@withContext RootOperationResult.NotAvailable

        val packageName = appContext.packageName
        val grantCommand = "pm grant $packageName android.permission.CAPTURE_AUDIO_OUTPUT"
        val undoCommand = "pm revoke $packageName android.permission.CAPTURE_AUDIO_OUTPUT"

        val (succeeded, output) = runSuCommand(grantCommand)
        val entry = RootAuditEntry(
            command = grantCommand,
            undoCommand = undoCommand,
            succeeded = succeeded,
            output = output,
            timestampMillis = System.currentTimeMillis()
        )
        appendAuditEntry(entry)

        val granted = appContext.checkSelfPermission(CAPTURE_AUDIO_OUTPUT_PERMISSION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

        return@withContext when {
            granted -> RootOperationResult.Granted(readAuditLog())
            else -> RootOperationResult.Refused(
                reason = output.ifBlank {
                    "The platform did not grant a signature-level permission to a " +
                        "non-system app, even as root."
                },
                log = readAuditLog()
            )
        }
    }

    suspend fun disableAndUndo(): Boolean = withContext(Dispatchers.IO) {
        val log = readAuditLog()
        if (log.isEmpty()) return@withContext true
        if (!isRootAvailable()) {
            // Nothing we can reverse without su, but there is also nothing
            // granted to worry about in that case. Clear our own record.
            auditLogFile.delete()
            return@withContext true
        }
        log.asReversed().forEach { entry ->
            entry.undoCommand?.let { runSuCommand(it) }
        }
        auditLogFile.delete()
        true
    }

    fun readAuditLog(): List<RootAuditEntry> {
        if (!auditLogFile.exists()) return emptyList()
        return try {
            val array = JSONArray(auditLogFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        RootAuditEntry(
                            command = obj.optString("command"),
                            undoCommand = obj.optString("undoCommand").ifEmpty { null },
                            succeeded = obj.optBoolean("succeeded"),
                            output = obj.optString("output"),
                            timestampMillis = obj.optLong("timestampMillis")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read root audit log", e)
            emptyList()
        }
    }

    private fun appendAuditEntry(entry: RootAuditEntry) {
        val updated = readAuditLog() + entry
        val array = JSONArray()
        updated.forEach { e ->
            array.put(
                JSONObject().apply {
                    put("command", e.command)
                    put("undoCommand", e.undoCommand ?: "")
                    put("succeeded", e.succeeded)
                    put("output", e.output)
                    put("timestampMillis", e.timestampMillis)
                }
            )
        }
        auditLogFile.writeText(array.toString())
    }

    /** Runs one command through `su -c`, waiting at most [COMMAND_TIMEOUT_SECONDS]. */
    private fun runSuCommand(command: String): Pair<Boolean, String> = try {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val output = BufferedReader(InputStreamReader(process.inputStream)).readText().trim()
        val finished = process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            false to "Timed out waiting for the root manager to respond."
        } else {
            (process.exitValue() == 0) to output
        }
    } catch (e: Exception) {
        Log.e(TAG, "su command failed: $command", e)
        false to (e.message ?: "Unknown error running su")
    }

    companion object {
        private const val TAG = "RootManager"
        private const val COMMAND_TIMEOUT_SECONDS = 30L
        const val CAPTURE_AUDIO_OUTPUT_PERMISSION = "android.permission.CAPTURE_AUDIO_OUTPUT"
        private val COMMON_SU_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/su",
            "/su/bin/su"
        )
    }
}
