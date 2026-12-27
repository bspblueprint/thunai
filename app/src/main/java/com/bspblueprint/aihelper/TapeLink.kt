package com.bspblueprint.aihelper

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.web.Begun
import com.bspblueprint.aihelper.web.LockedFile
import com.bspblueprint.aihelper.web.SignIn
import com.bspblueprint.aihelper.web.Tickertape
import com.bspblueprint.aihelper.web.TokenBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.BindException
import java.net.ConnectException
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface TapeState {
    data object Off : TapeState
    /** Tickertape's page is open in the browser. */
    data object Signing : TapeState
    /** Android ended the app meanwhile. It waits for the browser again, whose page has to be loaded once more. */
    data object Interrupted : TapeState
    data object On : TapeState
    data class Problem(val message: String) : TapeState
}

/**
 * The owner's Tickertape account, and the sign-in there: from the tap on "Connect" until the key is here. The browser is in front for all of that time, so [TapeService] keeps the
 * app alive and online. If Android ends it all the same, what is needed to go on is in a locked file, and the sign-in goes on when the app is back. It is apart from [Hub], so that
 * no model is loaded for it.
 */
class TapeLink(private val app: Application) {
    private val scope = MainScope()
    private val begun = LockedFile(app, "tickertape-sign-in")
    val account = home().let { home ->
        // only in builds for the test phones, which sign in at a server of their own
        val test = if (BuildConfig.DEBUG) File(app.filesDir, "tape-server").takeIf { it.isFile }?.readText()?.trim() else null
        if (test != null) Tickertape(TokenBox(app), "$test/mcp", home) { it.host == Uri.parse(test).host } else Tickertape(TokenBox(app), home = home)
    }
    var state by mutableStateOf<TapeState>(if (account.connected) TapeState.On else TapeState.Off); private set
    val waiting get() = state == TapeState.Signing || state == TapeState.Interrupted
    /** True when the app was ended during a sign-in: its page is then the first to be shown, once. */
    var goesOn = false

    @Volatile private var turn = 0
    @Volatile private var door: ServerSocket? = null
    private var mine = false

    init {
        if (begun.there) {
            val b = begun.load()?.let { runCatching { Begun.fromJson(JSONObject(it)) }.getOrNull() }?.takeIf { it.until > System.currentTimeMillis() + 5000 }
            if (b != null) { goesOn = true; mine = Tickertape.PORTFOLIO in b.scope; go(TapeState.Interrupted) { my -> open(my, b.port) { account.finish(it, b) } } }
            else { begun.save(null); if (!account.connected) { goesOn = true; state = TapeState.Problem(ENDED) } }
        }
    }

    /** Opens Tickertape's own sign-in page in the browser, and waits for it to come back. Thunai never sees the password. */
    fun connect(mine: Boolean) {
        if (waiting) return
        this.mine = mine
        go(TapeState.Signing) { my ->
            open(my, 0) { d ->
                val (b, page) = account.begin(d.localPort, mine)
                begun.save(b.toJson().toString())
                if (d.isClosed) { begun.save(null); throw SocketException("closed") }
                app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                account.finish(d, b)
            }
        }
    }
    /** From the beginning, for someone who closed the browser's page. */
    fun again() { stop(); connect(mine) }
    fun stop() { turn++; runCatching { door?.close() }; begun.save(null); state = if (account.connected) TapeState.On else TapeState.Off; TapeService.stop(app) }
    fun disconnect() { stop(); account.disconnect(); state = TapeState.Off }
    /** After something was read from the account. */
    fun look() { if (!waiting) state = if (account.connected) TapeState.On else if (state == TapeState.On) TapeState.Problem("The sign-in at Tickertape has ended. Connect it again.") else state }

    private fun open(my: Int, port: Int, work: (ServerSocket) -> Unit) = SignIn.door(port).use { d -> door = d; if (my != turn) throw SocketException("closed"); work(d) }

    private fun go(shows: TapeState, work: (turn: Int) -> Unit) {
        val my = ++turn
        state = shows; TapeService.start(app)
        scope.launch {
            val problem = withContext(Dispatchers.IO) { try { work(my); null } catch (e: Exception) { why(e) } }
            // stopped, or begun again
            if (my != turn) return@launch
            Log.i("AiHelper", if (problem == null) "tickertape: connected" else "tickertape: not connected")
            begun.save(null)
            // what was allowed before stays, also when more was asked for and wasn't given
            state = if (problem == null || account.connected) TapeState.On else TapeState.Problem(problem)
            TapeService.stop(app)
        }
    }

    /** What went wrong can be shown and holds no key; the error itself isn't written down. */
    private fun why(e: Exception): String = when (e) {
        is BindException -> ENDED
        is SocketTimeoutException -> "Nobody signed in, or Tickertape didn't answer in time. Tap Connect to try again."
        is ConnectException, is UnknownHostException, is SocketException, is javax.net.ssl.SSLException -> "Thunai couldn't reach Tickertape. If the internet works, tap Connect and try again."
        is ActivityNotFoundException -> "This phone has no browser to sign in with."
        is IOException -> "Tickertape wasn't connected: ${e.message ?: "something went wrong"}."
        else -> "Tickertape wasn't connected: its answer couldn't be read."
    }

    /** A link for the browser's last page: it opens this app and nothing else. */
    private fun home() = "intent://open#Intent;scheme=thunai;package=${app.packageName};end"

    private companion object { const val ENDED = "Android closed Thunai while you were signing in. Tap Connect and sign in once more." }
}

/**
 * Its notification keeps the app alive and online while the browser is in front. Without one, Android 15 and later cut an app off from the internet soon after another one covers
 * it, and any Android may end it. If the app is ended all the same, Android starts this again, and with it the wait for the browser.
 */
class TapeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val link = (application as AiApp).tape
        if (intent?.action == CANCEL) link.stop()
        if (!link.waiting) { stopSelf(); return START_NOT_STICKY }
        try { startForeground(ID, note(link.state == TapeState.Interrupted)) } catch (e: Exception) { Log.w("AiHelper", "sign-in notice", e) }
        return START_STICKY
    }

    private fun note(again: Boolean): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Signing in", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val cancel = PendingIntent.getService(this, 1, Intent(this, TapeService::class.java).setAction(CANCEL), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_shares)
            .setContentTitle("Waiting for your sign-in at Tickertape")
            .setContentText(if (again) "Reload the page in your browser." else "Finish it in your browser.")
            .setOngoing(true).setShowWhen(false).setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Cancel", cancel).build())
            .build()
    }

    companion object {
        private const val ID = 6
        private const val CHANNEL = "sign-in"
        private const val CANCEL = "cancel"

        /** Android allows this only while the app is on the screen. It isn't startForegroundService: that one ends the app when the sign-in is over before the notification shows. */
        fun start(context: Context) { runCatching { context.startService(Intent(context, TapeService::class.java)) }.onFailure { Log.w("AiHelper", "sign-in service", it) } }
        fun stop(context: Context) { context.stopService(Intent(context, TapeService::class.java)) }
    }
}
