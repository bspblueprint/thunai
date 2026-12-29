package com.bspblueprint.aihelper

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.bspblueprint.aihelper.phone.TaskCalendar
import com.bspblueprint.aihelper.ui.AppScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class AiApp : Application() {
    /** Made when a screen or a service first needs it, on the main thread, and not with the process: Android also starts the app for the morning brief, and the models have no part in that. */
    val hub: Hub get() = made ?: if (Looper.getMainLooper().isCurrentThread) Hub(this).also { made = it } else runBlocking(Dispatchers.Main) { hub }
    @Volatile private var made: Hub? = null
    /** The Tickertape account. Its sign-in goes on without the hub and its models. */
    val tape by lazy(LazyThreadSafetyMode.NONE) { TapeLink(this) }
}

class MainActivity : ComponentActivity() {
    private val hub get() = (application as AiApp).hub

    private val pickNotes = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> hub.addNotes(uris) }
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { hub.addPhoto(it) }
    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { hub.addShot(it) }
    private var afterMic: (() -> Unit)? = null
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) afterMic?.invoke(); afterMic = null; if (asksForTalk) { asksForTalk = false; hub.assistant.talk() } }

    private var afterCalendar: ((Boolean) -> Unit)? = null
    private val askCalendar = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ok -> afterCalendar?.invoke(ok.isNotEmpty() && ok.values.all { it }); afterCalendar = null }

    private var afterContacts: ((Boolean) -> Unit)? = null
    private val askContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> afterContacts?.invoke(ok); afterContacts = null }

    private fun withMic(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else { afterMic = action; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // the volume button sets the volume of Thunai's voice, also while it is quiet
        volumeControlStream = AudioManager.STREAM_MUSIC
        hub.askForCalendar = { then -> afterCalendar?.invoke(false); afterCalendar = then; askCalendar.launch(TaskCalendar.NEEDED) }
        hub.askForContacts = { then -> afterContacts?.invoke(false); afterContacts = then; askContacts.launch(Manifest.permission.READ_CONTACTS) }
        if (savedInstanceState == null) hub.opened()
        setContent {
            AppScreen(
                hub,
                onPickNotes = { hub.errand(); pickNotes.launch(arrayOf("text/*", "application/pdf", "application/octet-stream", "application/x-sh", "application/json", "application/xml")) },
                onMic = { withMic { hub.listen() } },
                onCall = { withMic { hub.startCall() } },
                onGallery = { if (hub.mayAddPhoto()) { hub.errand(); pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
                // a phone without a camera app
                onCamera = { if (hub.mayAddPhoto()) { hub.errand(); runCatching { takePhoto.launch(hub.photos.forCamera()) } } },
            )
        }
    }

    // a question that is still open can't be answered any more
    override fun onDestroy() {
        hub.askForCalendar = null; afterCalendar?.invoke(false); afterCalendar = null
        hub.askForContacts = null; afterContacts?.invoke(false); afterContacts = null; hub.answerContactsWhy(false)
        super.onDestroy()
    }
    override fun onStart() { super.onStart(); OnScreen.begin(this, hub) }
    override fun onStop() { OnScreen.end(this, hub); super.onStop() }
    override fun onResume() {
        super.onResume(); hub.updater.back(); hub.keepDownloading()
        val a = hub.assistant
        a.look(); hub.unlocked()
        // called with the assistant button, or the microphone was allowed meanwhile in Android's settings
        if (a.called || a.hurdle == Hurdle.Microphone && a.mayHear()) talk()
    }

    /** The live chat for the assistant button. Asks for the microphone the first time, and says so when it isn't allowed. */
    private fun talk() {
        hub.assistant.called = false
        if (hub.assistant.mayHear()) hub.assistant.talk() else { asksForTalk = true; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }
    private var asksForTalk = false
}
