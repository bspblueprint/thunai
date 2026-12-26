package com.bspblueprint.aihelper.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.BuildConfig
import com.bspblueprint.aihelper.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Newest : UpdateState
    data class Found(val release: Release) : UpdateState
    data class Getting(val release: Release, val percent: Int) : UpdateState
    /** The file is on the phone. [note] says why it isn't installed yet, or null when nothing has been tried. */
    data class Ready(val release: Release, val note: String? = null) : UpdateState
    /** Android's own question is on the screen. */
    data class Asking(val release: Release) : UpdateState
    data class Problem(val message: String, val release: Release? = null) : UpdateState
}

/** Where new versions come from. The tests put their own in its place. */
interface UpdateSource {
    /** The newest version there is. */
    suspend fun newest(): Release
    /** Its file, and how long that is, or -1. */
    fun open(r: Release): Pair<InputStream, Long>
}

/**
 * Finds a newer version among this project's public releases on GitHub, downloads it, and hands it to Android, which asks before it installs.
 * A version that was downloaded stays on the phone until it is installed, so that missing Android's question costs no second download.
 * It sends nothing about the phone or its owner.
 */
class Updater(private val context: Context, private val scope: CoroutineScope, private val store: Store, private val source: UpdateSource = GitHub, private val mine: Int = BuildConfig.VERSION_CODE, private val kept: KeptUpdate = KeptUpdate(context.noBackupFilesDir)) {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle); private set
    private var job: Job? = null
    /** Android's number for the question that is on the screen. Answers to earlier ones no longer count. */
    @Volatile private var session = -1

    /** Puts what is left of the last time in place: a version that waits to be installed, or nothing once it is installed. */
    fun begin() {
        // where versions up to 1.0.133 put it
        File(context.cacheDir, "update.apk").delete()
        val r = kept.release()
        if (r != null && r.number > mine) state = UpdateState.Ready(r) else kept.delete()
    }

    /** The app is back on the screen. If Android's question was left without an answer, it can be asked for again. */
    fun back() {
        returns++
        (state as? UpdateState.Asking)?.let { if (job?.isActive != true) state = UpdateState.Ready(it.release) }
        checkQuietly()
    }

    /** Not again within [wait]: once a day, or once an hour while a version waits to be installed, as there may be a newer one by then. Silent when there is nothing new or no internet. */
    fun checkQuietly(wait: Long = if (state is UpdateState.Ready) HOUR else DAY) {
        val now = System.currentTimeMillis()
        if (BuildConfig.TRIAL || !store.updateCheck || job?.isActive == true || now - store.updateCheckedAt in 0..wait) return
        job = scope.launch { runCatching { source.newest() }.onSuccess { r -> store.updateCheckedAt = now; if (r.number > mine) found(r) } }
    }

    fun check() = start {
        state = UpdateState.Checking
        val r = try { source.newest() } catch (e: IOException) {
            val waiting = kept.release()?.takeIf { it.number > mine } ?: throw e
            Log.w("AiHelper", "no answer from GitHub", e)
            state = UpdateState.Ready(waiting, "Downloaded. Couldn’t check for a newer one."); return@start
        }
        store.updateCheckedAt = System.currentTimeMillis()
        if (r.number > mine) found(r) else state = UpdateState.Newest
    }

    /** The one that is on the phone already is offered for installing, unless [r] is newer. */
    private fun found(r: Release) {
        val here = kept.release()
        state = if (here != null && here.number >= r.number) UpdateState.Ready(here, (state as? UpdateState.Ready)?.note) else UpdateState.Found(r)
    }

    /** Counts how often the app came back to the screen, so that a page that shows [allowed] looks again: it can change in Android's settings meanwhile. */
    private var returns by mutableStateOf(0)
    fun allowed(): Boolean { returns; return context.packageManager.canRequestPackageInstalls() }
    fun allowIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Has Android ask to install [r]. It is downloaded first, unless it is on the phone and still whole. */
    fun install(r: Release) = start(r) {
        if (!withContext(Dispatchers.IO) { kept.whole(r) }) {
            state = UpdateState.Getting(r, 0)
            withContext(Dispatchers.IO) { download(r) { p -> scope.launch { if (state is UpdateState.Getting) state = UpdateState.Getting(r, p) } } }
        }
        withContext(Dispatchers.IO) { inspect(kept.file) }?.let { withContext(Dispatchers.IO) { kept.delete() }; state = UpdateState.Problem(it, r); return@start }
        // Android ends an app at the moment it is allowed to install others. The file is on the phone by then, and waits
        if (!allowed()) { state = UpdateState.Ready(r); return@start }
        state = UpdateState.Asking(r)
        withContext(Dispatchers.IO) { hand(kept.file) }
    }

    private fun start(r: Release? = null, block: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            try { block() } catch (e: IOException) { Log.w("AiHelper", "update", e); state = UpdateState.Problem("Couldn’t reach GitHub. Check the internet and try again.", r) } catch (e: org.json.JSONException) { state = UpdateState.Problem("GitHub’s answer couldn’t be read. Try again later.", r) }
        }
    }

    /** Android's answer to question [id]. */
    fun result(id: Int, ok: Boolean, message: String) {
        if (id != session) return
        session = -1
        val r = kept.release()
        state = if (ok) { kept.delete(); UpdateState.Newest } else if (r != null) UpdateState.Ready(r, message) else UpdateState.Problem(message)
    }

    private suspend fun download(r: Release, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val (input, length) = source.open(r)
        val size = if (r.size > 0) r.size else length
        val hash = MessageDigest.getInstance("SHA-256")
        kept.keep(r) { file ->
            var done = 0L; var shown = 0
            file.outputStream().use { out ->
                input.use {
                    val part = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(part)
                        if (n < 0) break
                        out.write(part, 0, n); hash.update(part, 0, n); done += n
                        val p = (done * 100 / size.coerceAtLeast(1)).toInt().coerceAtMost(100)
                        if (p != shown) { shown = p; progress(p) }
                    }
                }
            }
            if ((size > 0 && done != size) || (r.sha256 != null && hash.digest().joinToString("") { "%02x".format(it) } != r.sha256)) throw IOException("incomplete download")
        }
    }

    /** Null if Android will accept the file as an update of this app, or why not. */
    private fun inspect(file: File): String? {
        val pm = context.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val new = pm.getPackageArchiveInfo(file.path, flag)
        if (new == null || new.packageName != context.packageName) return "The downloaded file isn’t this app. Try again."
        // some phones don't read the signer of a file; Android checks it again when it installs
        val theirs = signers(new)
        if (theirs.isNotEmpty() && theirs != signers(pm.getPackageInfo(context.packageName, flag)))
            return "This version was signed with a different key, so Android can’t install it over this one. Uninstall the app once, then install the new version from GitHub. That removes its chats, notes and downloaded models."
        return null
    }

    private fun signers(p: PackageInfo): Set<String> =
        ((if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else @Suppress("DEPRECATION") p.signatures) ?: emptyArray()).map { it.toCharsString() }.toSet()

    private fun hand(file: File) {
        val installer = context.packageManager.packageInstaller
        // earlier questions that were left without an answer each hold a copy of the file
        session = -1
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(context.packageName) }
        val id = installer.createSession(params); session = id
        installer.openSession(id).use { s ->
            s.openWrite("aihelper", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; s.fsync(out) }
            val back = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(back.intentSender)
        }
    }

    companion object {
        private const val HOUR = 60 * 60 * 1000L
        private const val DAY = 24 * HOUR
        /** The open app’s updater, for the installer's answer. */
        @Volatile var current: Updater? = null

        /** From an address like https://github.com/owner/project/releases/tag/v1.0.40, whose file is always named the same way. */
        fun parsePage(location: String): Release {
            val tag = Regex("/releases/tag/(v\\d+\\.\\d+\\.\\d+)$").find(location)?.groupValues?.get(1) ?: throw IOException("no version in the address")
            val name = tag.removePrefix("v")
            return Release(name.substringAfterLast('.').toInt(), name, "https://github.com/${BuildConfig.REPO}/releases/download/$tag/Thunai-$name.apk", 0, null)
        }

        fun parse(json: String): Release {
            val o = JSONObject(json)
            val tag = o.getString("tag_name")
            val files = o.getJSONArray("assets")
            val apk = (0 until files.length()).map { files.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") } ?: throw IOException("no APK in $tag")
            val number = tag.substringAfterLast('.').toIntOrNull() ?: throw IOException("unknown version $tag")
            return Release(number, tag.removePrefix("v"), apk.getString("browser_download_url"), apk.getLong("size"), apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }
    }
}

object GitHub : UpdateSource {
    override suspend fun newest(): Release = withContext(Dispatchers.IO) {
        val c = open("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            when (c.responseCode) {
                200 -> Updater.parse(c.inputStream.bufferedReader().readText())
                403, 429 -> fromPage() // phones on one mobile network share an address, and GitHub counts them together
                else -> throw IOException("GitHub answered ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    /** The newest version by where the project's "latest release" page leads. It isn't limited, but tells neither size nor checksum. */
    private fun fromPage(): Release {
        val c = open("https://github.com/${BuildConfig.REPO}/releases/latest")
        c.instanceFollowRedirects = false
        try { return Updater.parsePage(c.getHeaderField("Location") ?: throw IOException("GitHub answered ${c.responseCode}")) } finally { c.disconnect() }
    }

    override fun open(r: Release): Pair<InputStream, Long> {
        val c = open(r.url)
        if (c.responseCode != 200) { c.disconnect(); throw IOException("GitHub answered ${c.responseCode}") }
        return c.inputStream to c.contentLengthLong
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000; readTimeout = 20_000
        setRequestProperty("User-Agent", "Thunai-app")
    }
}

/** Android's answers while it installs. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                // without CLEAR_TASK, Android 11 brings back an earlier question that was left open, whose file is no longer there
                context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.current?.result(id, true, "")
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.current?.result(id, false, "Downloaded, but not installed yet.")
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> Updater.current?.result(id, false, "Android can’t install it over this version. Uninstall the app once, then install the new version from GitHub.")
            else -> Updater.current?.result(id, false, "Android couldn’t install it: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "no reason given"}")
        }
    }
}
