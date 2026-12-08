package fulguris.utils

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import fulguris.BuildConfig
import fulguris.R
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/** Private, offline reports. No storage permission and no dependency on logging preferences. */
object LocalCrashReporter {
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val directory = File(context.filesDir, "crash-reports")
        runCatching {
            directory.mkdirs()
            directory.listFiles()?.filter { it.extension == "txt" }
                ?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach {
                    File(it.path + ".ack").delete()
                    it.delete()
                }
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                directory.mkdirs()
                val timestamp = System.currentTimeMillis()
                val stack = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val report = buildString {
                    appendLine("Fulguris ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Package: ${context.packageName}")
                    appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(timestamp))}")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("Android: ${Build.VERSION.RELEASE}; SDK ${Build.VERSION.SDK_INT}")
                    appendLine("Process: ${Process.myPid()}; thread: ${thread.name}")
                    appendLine()
                    append(stack.take(256 * 1024))
                }
                FileOutputStream(File(directory, "pending-$timestamp-${Process.myPid()}.txt")).use {
                    it.write(report.toByteArray(Charsets.UTF_8))
                    it.fd.sync()
                }
            } catch (_: Throwable) {
                // Even full storage / memory exhaustion must still reach Android's crash handler.
            } finally {
                if (previous != null) previous.uncaughtException(thread, error)
                else {
                    Process.killProcess(Process.myPid())
                    exitProcess(2)
                }
            }
        }
    }

    fun showPreviousCrash(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val file = File(activity.filesDir, "crash-reports").listFiles()
            ?.filter { it.name.startsWith("pending-") && it.extension == "txt" && it.length() > 0 && !File(it.path + ".ack").exists() }
            ?.maxByOrNull { it.lastModified() } ?: return
        val report = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return
        fun acknowledge() {
            // Keep the local file for sharing while avoiding the same alert on every launch.
            runCatching { File(file.path + ".ack").writeText("") }
        }
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.personal_crash_title)
            .setMessage(activity.getString(R.string.personal_crash_message) + "\n\n" + report.take(12000))
            .setPositiveButton(android.R.string.ok) { _, _ -> acknowledge() }
            .setNeutralButton(android.R.string.copy, null)
            .setNegativeButton(R.string.action_share, null)
            .setOnCancelListener { acknowledge() }
            .create()
        dialog.setOnShowListener {
            // Copy/share keep the dialog open, allowing both actions and retry after a cancelled share.
            dialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL).setOnClickListener {
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(activity.getString(R.string.personal_crash_title), report))
                Toast.makeText(activity, R.string.personal_crash_copied, Toast.LENGTH_SHORT).show()
            }
            dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setOnClickListener {
                runCatching {
                    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, activity.getString(R.string.personal_crash_title))
                        putExtra(Intent.EXTRA_TEXT, report)
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("crash report", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(send, activity.getString(R.string.action_share)))
                }.onFailure {
                    Toast.makeText(activity, R.string.personal_crash_share_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
        dialog.show()
    }
}
