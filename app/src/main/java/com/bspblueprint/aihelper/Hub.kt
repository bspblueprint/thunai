package com.bspblueprint.aihelper

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.ui.Puppet
import com.bspblueprint.aihelper.commands.CommandList
import com.bspblueprint.aihelper.commands.Boards
import com.bspblueprint.aihelper.commands.Relocation
import com.bspblueprint.aihelper.commands.Terms
import com.bspblueprint.aihelper.agent.Agent
import com.bspblueprint.aihelper.agent.Claims
import com.bspblueprint.aihelper.agent.Jobs
import com.bspblueprint.aihelper.daily.Daily
import com.bspblueprint.aihelper.daily.EventTalk
import com.bspblueprint.aihelper.daily.Honest
import com.bspblueprint.aihelper.daily.DailySums
import com.bspblueprint.aihelper.daily.DayTalk
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.daily.Skills
import com.bspblueprint.aihelper.daily.TableTalk
import com.bspblueprint.aihelper.daily.Unfinished
import com.bspblueprint.aihelper.english.Check
import com.bspblueprint.aihelper.english.Practice
import com.bspblueprint.aihelper.english.Reword
import com.bspblueprint.aihelper.llm.ChatResult
import com.bspblueprint.aihelper.llm.Cores
import com.bspblueprint.aihelper.llm.Measured
import com.bspblueprint.aihelper.llm.Speed
import com.bspblueprint.aihelper.llm.Team
import com.bspblueprint.aihelper.llm.Threads
import com.bspblueprint.aihelper.llm.Boost
import com.bspblueprint.aihelper.llm.Lite
import com.bspblueprint.aihelper.llm.Tensor
import com.bspblueprint.aihelper.llm.Tried
import com.bspblueprint.aihelper.llm.Turn
import com.bspblueprint.aihelper.llm.Way
import com.bspblueprint.aihelper.llm.Ways
import com.bspblueprint.aihelper.llm.GpuResult
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.ModelChoice
import com.bspblueprint.aihelper.llm.Models
import com.bspblueprint.aihelper.maths.MathCheck
import com.bspblueprint.aihelper.maths.MathLines
import com.bspblueprint.aihelper.maths.MathPrompt
import com.bspblueprint.aihelper.maths.MathText
import com.bspblueprint.aihelper.maths.Order
import com.bspblueprint.aihelper.maths.Readings
import com.bspblueprint.aihelper.maths.Sums
import com.bspblueprint.aihelper.maths.Tutor
import com.bspblueprint.aihelper.notes.FollowUp
import com.bspblueprint.aihelper.notes.Hit
import com.bspblueprint.aihelper.notes.NoteDoc
import com.bspblueprint.aihelper.notes.NoteKeeper
import com.bspblueprint.aihelper.notes.Notes
import com.bspblueprint.aihelper.notes.NoteTalk
import com.bspblueprint.aihelper.notes.Remembered
import com.bspblueprint.aihelper.phone.AppName
import com.bspblueprint.aihelper.phone.AppNames
import com.bspblueprint.aihelper.phone.Apps
import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.Clock
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.DayBrief
import com.bspblueprint.aihelper.phone.DayCalendar
import com.bspblueprint.aihelper.phone.DayRead
import com.bspblueprint.aihelper.phone.Phone
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.StatusCard
import com.bspblueprint.aihelper.phone.StatusTalk
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.CpuTest
import com.bspblueprint.aihelper.phone.ProcessorTalk
import com.bspblueprint.aihelper.phone.TaskCalendar
import com.bspblueprint.aihelper.phone.TamilPhrases
import com.bspblueprint.aihelper.phone.TamilTalk
import com.bspblueprint.aihelper.phone.WorldTime
import com.bspblueprint.aihelper.ui.Bubble
import com.bspblueprint.aihelper.update.Updater
import com.bspblueprint.aihelper.voice.Came
import com.bspblueprint.aihelper.voice.DamagedPack
import com.bspblueprint.aihelper.voice.Ears
import com.bspblueprint.aihelper.voice.GoogleSpeech
import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.HeardText
import com.bspblueprint.aihelper.voice.Hearing
import com.bspblueprint.aihelper.voice.Likely
import com.bspblueprint.aihelper.voice.Listener
import com.bspblueprint.aihelper.voice.Listens
import com.bspblueprint.aihelper.voice.Microphone
import com.bspblueprint.aihelper.voice.PhoneVoice
import com.bspblueprint.aihelper.voice.TamilVoice
import com.bspblueprint.aihelper.voice.TamilVoices
import com.bspblueprint.aihelper.voice.Recording
import com.bspblueprint.aihelper.voice.Speaks
import com.bspblueprint.aihelper.voice.Sound
import com.bspblueprint.aihelper.voice.SpeechFeed
import com.bspblueprint.aihelper.voice.SpokenMaths
import com.bspblueprint.aihelper.voice.SpokenText
import com.bspblueprint.aihelper.voice.TamilFiles
import com.bspblueprint.aihelper.voice.TamilListener
import com.bspblueprint.aihelper.voice.Tongue
import com.bspblueprint.aihelper.voice.TongueRule
import com.bspblueprint.aihelper.voice.TwoTongues
import com.bspblueprint.aihelper.voice.VoiceFailed
import com.bspblueprint.aihelper.voice.VoiceFiles
import com.bspblueprint.aihelper.voice.WhoHeard
import com.bspblueprint.aihelper.voice.VoicePack
import com.bspblueprint.aihelper.voice.WhichTongue
import com.bspblueprint.aihelper.web.Found
import com.bspblueprint.aihelper.web.Instrument
import com.bspblueprint.aihelper.web.Look
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Screen
import com.bspblueprint.aihelper.web.ScreenAnswers
import com.bspblueprint.aihelper.web.Yours
import com.bspblueprint.aihelper.web.PlanAnswers
import com.bspblueprint.aihelper.web.PlanCard
import com.bspblueprint.aihelper.web.LockedFile
import com.bspblueprint.aihelper.web.MineQuestion
import com.bspblueprint.aihelper.web.ReviewAnswers
import com.bspblueprint.aihelper.web.ReviewCard
import com.bspblueprint.aihelper.web.StockCard
import com.bspblueprint.aihelper.web.TableCard
import com.bspblueprint.aihelper.web.Web
import com.bspblueprint.aihelper.web.WebAnswers
import com.bspblueprint.aihelper.web.WebQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.time.LocalDate

sealed interface ModelState {
    data object Missing : ModelState
    data object Loading : ModelState
    data object Ready : ModelState
    data class Problem(val message: String) : ModelState
}

sealed interface VoiceState {
    data object Off : VoiceState
    data class Downloading(val percent: Int, val paused: Boolean) : VoiceState
    data class Unpacking(val percent: Int) : VoiceState
    data object Loading : VoiceState
    data object Ready : VoiceState
    data class Problem(val message: String) : VoiceState
}

/** Everything the screens show, kept for as long as the app runs. */
class Hub(private val app: Application) {
    val store = Store(app)
    val fetcher = Fetcher(app)
    val notes = Notes(app)
    val phone = Phone(app)
    val batteryWarning = BatteryWarning(app, store) { onScreen }
    val apps = Apps(app)
    private val clock = Clock(app)
    private val calendar = TaskCalendar(app)
    private val days = DayCalendar(app)
    val photos = Photos(app)
    /** The commands of assets/commands.tsv. Read when the first question comes, which takes a few milliseconds. */
    private val commands by lazy { app.assets.open("commands.tsv").bufferedReader().useLines { CommandList(it) } }
    val chats = Chats(app.filesDir)
    private val scope = MainScope()
    private val main = Handler(Looper.getMainLooper())
    val updater = Updater(app, scope, store).also { Updater.current = it; it.begin() }

    var model by mutableStateOf<ModelState>(ModelState.Missing); private set
    /** Speech to text: the part of the voice that has to be downloaded before someone can speak to the app. */
    var voice by mutableStateOf<VoiceState>(VoiceState.Off); private set
    val messages = mutableStateListOf<Msg>()
    /** Every start of the app begins a new chat; the earlier ones are in the list. */
    var chatId: String = chats.newId(); private set
    /** Counts up whenever the list of kept chats changes, so that the screen reads it again. */
    var chatsChanged by mutableStateOf(0); private set
    var busy by mutableStateOf(false); private set
    var listening by mutableStateOf(false); private set
    var transcribing by mutableStateOf(false); private set
    /** The words of a spoken question, as they are being said. */
    var hearingText by mutableStateOf(""); private set
    var speaking by mutableStateOf(false); private set
    var micLevel by mutableStateOf(0f); private set
    var docs by mutableStateOf<List<NoteDoc>>(emptyList()); private set
    var noteWork by mutableStateOf<String?>(null); private set
    var noteProblem by mutableStateOf<String?>(null); private set
    var theme by mutableStateOf(store.theme); private set
    fun chooseTheme(t: String) { store.theme = t; theme = t }
    var character by mutableStateOf(Puppet.of(store.character)); private set
    fun chooseCharacter(c: Puppet) { store.character = c.id; character = c }
    var lively by mutableStateOf(store.lively); private set
    fun chooseLively(on: Boolean) { store.lively = on; lively = on }

    private var modelJob: Job? = null
    private var voiceJob: Job? = null
    private var answerJob: Job? = null
    private var speakJob: Job? = null
    private var hearing: Listens? = null
    private var listener: Listener? = null

    // ---------- the models ----------
    // One model at a time, loaded once in the background when the app opens. It stays in memory for as long as the app runs, see ReadyService.

    /** The model that answers. */
    var big by mutableStateOf(Models.all.firstOrNull { it.id == store.bigModel } ?: Models.all.first()); private set
    /** The models that must be there to answer. */
    val inUse get() = listOf(big)
    /** Why another model than the picked one is in use. */
    var pickProblem by mutableStateOf<String?>(null); private set

    /** Lets [m] answer from now on. It takes the place of the other one in memory. */
    fun pick(m: ModelChoice) {
        if (m == big || m !in Models.all || m.id !in haveModels) { if (m == big && Tensor.here) store.bigModel = m.id; return }
        pickProblem = null; store.loadsCutShort = 0
        scope.launch {
            // not in the middle of an answer
            while (busy || model == ModelState.Loading || callOn) delay(200)
            if (m == big || m.id !in haveModels) return@launch
            big = m; store.bigModel = m.id
            if (haveAll()) startModels()
        }
    }

    private fun haveAll() = inUse.all { it.id in haveModels }

    /** Frees the space of a model that isn't needed to answer. */
    fun delete(m: ModelChoice) {
        if (busy || model == ModelState.Loading || m == big || m !in Models.all) return
        haveModels = haveModels - m.id; store.setMeasured(m.id, null)
        if (m == Models.GEMMA_LITE) { keepTried(tried.filter { it.way.engine != Way.LITE }); scope.launch(Dispatchers.IO) { WayTrial.cache(app).deleteRecursively() } }
        scope.launch(Dispatchers.IO) { File(fetcher.dir, m.file).delete() }
    }

    private fun fileOf(m: ModelChoice) = File(fetcher.dir, m.file)

    /** The downloads that are running, by model. */
    val downloads = mutableStateMapOf<String, Fetching>()
    /** What is on the phone. */
    var haveModels by mutableStateOf<Set<String>>(emptySet()); private set
    var downloadProblem by mutableStateOf<String?>(null); private set
    private val watchers = mutableMapOf<String, Job>()
    /** How much of the model has been loaded, 0 to 1, while [model] is Loading. Google's engine doesn't say: it stays 0. */
    var loadPart by mutableStateOf(0f); private set
    /** How long the last load took, until the model could answer, and the memory the app then used. */
    var loadedInMs by mutableStateOf<Long?>(null); private set
    var memoryUsed by mutableStateOf<Long?>(null); private set

    /** Downloads those of [models] that are missing. */
    fun download(models: List<ModelChoice> = inUse) {
        downloadProblem = null
        models.filter { it.id !in haveModels && downloads[it.id] == null }.forEach { m ->
            downloads[m.id] = Fetching(0, m.bytes, false, null, false)
            split(m)
        }
    }

    /** True while a model comes in parts. */
    val splitting get() = splits.isNotEmpty()
    private val splits = mutableStateMapOf<String, Job>()
    private fun splitFile(m: ModelChoice) = File(fetcher.dir, m.file + ".split")

    /** Downloads [m] over several connections at once, or goes on with that. */
    private fun split(m: ModelChoice) {
        val file = splitFile(m)
        splits[m.id] = scope.launch {
            try {
                leaving.remove(m.id)?.join()
                SplitDownload(m.url, file, if (m.bytes > 500_000_000) 8 else 4, fetcher::awaitNetwork) { p ->
                    main.post { if (splits[m.id]?.isActive == true) downloads[m.id] = Fetching(p.done, p.total, false, null, p.waiting && p.speed == 0L, p.speed, p.parts, p.checking) }
                }.run()
                arrived(m, file)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Log.w("AiHelper", "download ${m.id}", e)
                downloads.remove(m.id)
                downloadProblem = "${m.name}: " + ((e as? DownloadStopped)?.message ?: "The download stopped (${e.message}). Try again.")
            } finally { if (splits[m.id] === coroutineContext[Job]) splits.remove(m.id) }
        }
        keepDownloading()
    }

    /** Lets a running model download go on when the app isn't on the screen. Android allows that to begin only while it is. */
    fun keepDownloading() { if (splitting) DownloadService.start(app) }

    /** Takes a model that has come completely into use. */
    private suspend fun arrived(m: ModelChoice, file: File) {
        val ok = withContext(Dispatchers.IO) { (Fetcher.looksLikeModel(file, m.file) && file.renameTo(File(fetcher.dir, m.file))).also { if (!it) SplitDownload.delete(file) } }
        downloads.remove(m.id)
        if (ok) {
            haveModels = haveModels + m.id
            if (m == Models.GEMMA_LITE) { if (haveAll() && model == ModelState.Missing) startModels() }
            // whoever downloads another model wants to use it
            else if (m in Models.all && m != big) pick(m) else if (haveAll() && model != ModelState.Loading) startModels()
        }
        else downloadProblem = "The downloaded file of ${m.name} isn't a model. Download it again."
    }

    fun cancelDownload(models: List<ModelChoice> = Models.all) {
        models.filter { downloads[it.id] != null }.forEach { m ->
            watchers.remove(m.id)?.cancel(); downloads.remove(m.id)
            val id = store.downloadId(m.id); store.setDownloadId(m.id, -1)
            val job = splits.remove(m.id)
            job?.cancel()
            // not before it has stopped writing
            leaving[m.id] = scope.launch(Dispatchers.IO) { job?.join(); fetcher.cancel(id); File(fetcher.dir, m.file + ".part").delete(); SplitDownload.delete(splitFile(m)) }
        }
    }

    /** Cancelled downloads that are still being cleaned up. */
    private val leaving = mutableMapOf<String, Job>()

    /** A download that an older version of the app began with Android's download service. */
    private fun watch(m: ModelChoice, id: Long) {
        watchers[m.id]?.cancel()
        watchers[m.id] = scope.launch {
            while (true) {
                val st = withContext(Dispatchers.IO) { fetcher.state(id) }
                if (st == null || st.failed != null) {
                    store.setDownloadId(m.id, -1); downloads.remove(m.id)
                    downloadProblem = "${m.name}: " + (st?.failed ?: "The download was cancelled.")
                    return@launch
                }
                if (st.finished) break
                downloads[m.id] = st
                delay(700)
            }
            store.setDownloadId(m.id, -1)
            arrived(m, File(fetcher.dir, m.file + ".part"))
        }
    }

    private fun startModels() {
        aheadJob?.cancel()
        model = ModelState.Loading; loadPart = 0f; loadedInMs = null; memoryUsed = null
        modelJob = scope.launch { load() }
        readAhead()
    }

    /** A model reads its instructions once, not at every start: what it made of them is kept in a small file. */
    private fun warm(m: ModelChoice, vararg starts: List<Pair<String, String>>) {
        val dir = File(app.cacheDir, "read").apply { mkdirs() }
        val end = "-${BuildConfig.VERSION_CODE}"
        // those of older versions of the app don't fit any more
        dir.listFiles()?.forEach { if (!it.name.endsWith(end)) it.delete() }
        starts.forEach { Llm.warm(m.slot, it, kept = readFile(m, it).path) }
    }
    private fun readFile(m: ModelChoice, start: List<Pair<String, String>>) = File(File(app.cacheDir, "read"), "${m.id}-${fileOf(m).length()}-${start.hashCode()}-${BuildConfig.VERSION_CODE}")

    /** Whether the model has read what [Agent] begins with. A slow phone reads that for half a minute, so it does so once, while nobody waits, and free wording waits for that. */
    private var agentRead = false
    /** True while the last thing that the model read was free wording and not the open chat. */
    private var agentLast = false
    private fun readForAgent() {
        val m = big
        measureJob = scope.launch {
            val r = withContext(Dispatchers.Default) { Llm.warm(m.slot, Agent.START, readFile(m, Agent.START).path) }
            if (r >= 0 && big == m) { agentRead = true; readAhead() }
        }
    }

    /**
     * Counts a load that never came to its end, once, if that was because of the memory or a crash. Closing the app meanwhile is nobody's fault.
     * With Google's engine every end counts: there it is the graphics chip's driver that may end the app.
     */
    private fun countCutShort(): LoadEnd {
        val began = store.loadBegan
        if (began == 0L) return LoadEnd.Memory
        store.loadBegan = 0
        val end = LoadEnd.since(app, began)
        if (end != LoadEnd.Fine || big == Models.GEMMA_LITE) store.loadsCutShort++
        return end
    }

    private suspend fun load(): Unit = coroutineScope {
        stopMeasuring()
        val end = withContext(Dispatchers.IO) { countCutShort() }
        // the app ended twice while it was loading this model: another try would end it again
        if (store.loadsCutShort >= 2) {
            store.loadsCutShort = 0
            if (big != Models.GEMMA_LITE) { val why = LoadEnd.tell(end, big.name); Log.w("AiHelper", "not loaded again: $why"); model = ModelState.Problem(why); return@coroutineScope }
            wayFailed("Thunai ended twice while it was being loaded")
        }
        if (!haveAll()) { model = ModelState.Missing; return@coroutineScope }
        val began = SystemClock.elapsedRealtime()
        val m = big
        val r = withContext(Dispatchers.Default) {
            Llm.init(app.applicationInfo.nativeLibraryDir)
            store.loadBegan = System.currentTimeMillis()
            // first the room that the model before it took
            Llm.unload(m.slot)
            if (Tensor.here) Lite.unload()
            if (m == Models.GEMMA_LITE) {
                if (Lite.load(fileOf(m).path, WayTrial.cache(app), way(), CONTEXT, photosOnGpu = false) == null) { agentRead = true; 0 } else 2
            } else {
                // what was loaded before says 1 until this one begins
                val showing = launch { delay(60); while (true) { val p = Llm.progress(); main.post { if (p > loadPart) loadPart = p }; delay(100) } }
                val bad = Llm.load(m.slot, fileOf(m).path, CONTEXT, threads(), noThink = m.noThink, lean = m == Models.GEMMA && !Tensor.here)
                if (bad == 0) {
                    warm(m, listOf("system" to Prompt.SYSTEM))
                    agentRead = readFile(m, Agent.START).exists().also { if (it) warm(m, Agent.START) }
                }
                showing.cancel()
                bad
            }
        }
        store.loadsCutShort = 0; store.loadBegan = 0
        if (r != 0 && big == Models.GEMMA_LITE) { wayFailed("it couldn't be loaded"); return@coroutineScope load() }
        loadedInMs = SystemClock.elapsedRealtime() - began
        memoryUsed = withContext(Dispatchers.Default) { android.os.Debug.getPss() * 1024 }
        Log.i("AiHelper", "models loaded ($r) in $loadedInMs ms, the app uses ${memoryUsed!! / 1_000_000} MB")
        model = when (r) {
            0 -> ModelState.Ready
            1 -> ModelState.Problem("The model's file couldn't be read. Delete the model and download it again.")
            else -> ModelState.Problem("There wasn't enough memory for the model. Close other apps, then tap Try again.")
        }
        if (onScreen) stayReady()
    }

    /** After "Close other apps": loads the model once more. */
    fun tryAgain() { if (model is ModelState.Problem && haveAll()) startModels() }

    /** Google's engine doesn't work on this phone: Gemma then answers with llama.cpp, for which it is another file. */
    private fun useOtherForm() {
        big = Models.GEMMA; store.bigModel = null; store.loadsCutShort = 0
        pickProblem = "Google's engine for this Pixel doesn't work here, so ${big.name} answers in another form, without photos."
        Log.w("AiHelper", pickProblem!!)
        if (big.id !in haveModels) model = ModelState.Missing
    }

    // ---------- the fastest way on a Pixel 9 phone ----------
    // It is fixed, see Ways.LITE, and nothing is tried by itself. Settings picks the graphics chip or the processor.
    // On other phones nothing here is used: the processor answers there.

    /** What failed on this phone, or what the test APK's comparison gave. */
    var tried by mutableStateOf(if (Tensor.here) Tried.listOf(store.tried) else emptyList()); private set
    private fun keepTried(l: List<Tried>) { tried = l; store.tried = Tried.text(l) }

    /** How [big] works now. */
    fun way(m: ModelChoice = big): Way =
        if (m == Models.GEMMA_LITE) liteWay() ?: Ways.LITE.last()
        else Way(Way.LLAMA, team = threads().write, boost = Tensor.here && Ways.usable(tried, Way.LLAMA).firstOrNull()?.way?.boost == true)
    /** The best way of Google's engine that hasn't failed here. Null when none is left. */
    private fun liteWay(): Way? = Ways.next(tried, useChip, forPhoto)
    /** Picked in Settings: Gemma answers on the graphics chip, or on the processor only. */
    var useChip by mutableStateOf(store.useChip); private set
    /** True while the open chat has a photo: a chip that failed with one then leaves it to the processor, and goes on with everything else. */
    private var forPhoto = false

    /** Takes [on] into use at once. The graphics chip gets a new chance with it, also after it failed here. */
    fun chooseChip(on: Boolean) {
        if (busy || model == ModelState.Loading || callOn || testing) return
        store.useChip = on; useChip = on
        if (on) keepTried(tried.filter { !it.way.gpu })
        if (Models.GEMMA_LITE.id !in haveModels) return
        pickProblem = null; big = usual()
        if (haveAll()) startModels()
    }
    /** Why the graphics chip doesn't answer although it was picked, or null. */
    val chipProblem: String? get() = if (useChip && liteWay()?.gpu != true) tried.firstOrNull { it.way == Ways.LITE.first() }?.let { it.problem.ifEmpty { "it gave wrong answers" } } else null

    /** The model that answers: the one picked in Settings, or else the usual one, if it works here. */
    private fun usual(): ModelChoice {
        store.bigModel?.let { id -> Models.all.firstOrNull { it.id == id }?.let { return it } }
        return if (Tensor.here && liteWay() == null) Models.GEMMA else Models.all.first()
    }

    /** The way at work can't be used on this phone: the next one takes its place, in the end llama.cpp. */
    private fun wayFailed(why: String, photo: Boolean = false) {
        val w = asUsed(way(), photo)
        Log.w("AiHelper", "way ${w.id} no longer used: $why")
        keepTried(if (tried.any { it.way == w }) tried.map { if (it.way == w) it.copy(problem = why) else it } else tried + Tried(w, problem = why))
        store.wayCutShort = 0; store.wayAtWork = null
        if (liteWay() == null) useOtherForm()
    }

    /** One answer of the model, on whatever it works. */
    private fun bigChat(turns: List<Turn>, max: Int, temp: Float = TEMPERATURE, onText: (String) -> Boolean): ChatResult {
        val w = way()
        if (big != Models.GEMMA_LITE) {
            fun go() = Llm.chat(big.slot, turns.map { it.role to it.text }, max, temp, onText)
            return if (w.boost) boost.during(Llm.tids(big.slot), work = ::go) else go()
        }
        return liteAtWork(w, turns) { boost.during(Lite.tids, w.gpu) { Lite.chat(turns, max, temp, onText) } }.also { if (it.done) store.wayCutShort = 0 }
    }
    private val working = java.util.concurrent.atomic.AtomicInteger()
    /** Lets Google's engine work. If it ends the app meanwhile, the next start knows what was at work. An answer can begin before reading ahead has ended. */
    private fun <T> liteAtWork(w: Way, turns: List<Turn>, work: () -> T): T {
        synchronized(working) { working.incrementAndGet(); store.wayAtWork = asUsed(w, turns.any { it.photo != null }).id }
        try { return work() } finally { synchronized(working) { if (working.decrementAndGet() == 0) store.wayAtWork = null } }
    }
    private val boost by lazy { Boost(app) }
    /** What a failure of the graphics chip is written down for: with a photo it says nothing about answers without one. */
    private fun asUsed(w: Way, photo: Boolean) = if (photo && w.gpu) w.copy(build = Way.PHOTO_CPU) else w

    /** How far trying is: the step, how many there are, and what is being tried. */
    data class Trying(val step: Int, val of: Int, val name: String)
    var tryingWay by mutableStateOf<Trying?>(null); private set

    /** The test APK's comparison, only when it is asked for there: tries every way by itself, each in a process of its own, and all that shows why this phone is as fast as it is. */
    fun tryWays() {
        if (!Tensor.here || trialJob?.isActive == true || !idle(true) || store.threads > 0) return
        val lite = fileOf(Models.GEMMA_LITE).takeIf { it.isFile } ?: return; val other = fileOf(Models.GEMMA).takeIf { it.isFile }
        val now = if (other != null) way(Models.GEMMA) else null
        val had = if (store.comparison == 0) emptyList() else tried
        store.comparison = 1
        trying = true; model = ModelState.Loading; loadPart = 0f
        trialJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(Dispatchers.Default) { inUse.forEach { Llm.unload(it.slot) }; Lite.unload() }
                keepTried(had)
                val steps = WayTrial.fullPlan(cores, now, true)
                val more = 2; val vulkan = other != null
                suspend fun step(i: Int, w: Way) {
                    if (tried.any { it.way == w }) return
                    tryingWay = Trying(i, steps.size + more + if (vulkan) 1 else 0, w.name)
                    if (i > 1) WayTrial.rest(app)
                    keepTried(tried + WayTrial.run(app, w, if (w.engine == Way.LITE) lite else other ?: lite))
                }
                steps.forEachIndexed { i, w -> step(i + 1, w) }
                // the photo part, with the way that will answer
                WayTrial.photoWays(tried).forEachIndexed { i, w -> if (i == 0 || tried.none { it.way.build == Way.PHOTO_GPU && it.problem.isEmpty() && it.right.isNotEmpty() }) step(steps.size + 1 + i, w) }
                if (other != null && GpuTrial.possible(app) && store.gpu(Models.GEMMA.id) == null) {
                    tryingWay = Trying(steps.size + more + 1, steps.size + more + 1, "Gemma 4 with llama.cpp, graphics chip (Vulkan)")
                    WayTrial.rest(app)
                    store.setGpu(Models.GEMMA.id, GpuTrial.run(app, other, threads(), noThink = Models.GEMMA.noThink, careful = true).toString()); measuredNow++
                }
                store.comparison = 2
                pickProblem = null
            } finally {
                trying = false; tryingWay = null
                big = usual()
                startModels()
            }
        }
    }

    // ---------- photos ----------

    /** The photo that goes with the next question. */
    var photo by mutableStateOf<String?>(null); private set
    var photoProblem by mutableStateOf<String?>(null); private set
    fun photoFile(name: String): String = photos.file(name).path
    /** False when the model that reads photos isn't here. The chat offers its download then. */
    fun mayAddPhoto(): Boolean { val here = Models.GEMMA_LITE.id in haveModels; photoProblem = if (here) null else "Photos need ${Models.GEMMA_LITE.name}. Download it first."; return here }

    fun addPhoto(uri: Uri?) { if (uri != null) take { photos.add(uri) } }
    fun addShot(taken: Boolean) { if (taken) take { photos.fromCamera() } }
    private fun take(make: () -> String?) {
        photoProblem = null
        scope.launch {
            val name = withContext(Dispatchers.IO) { make() }
            if (name == null) photoProblem = "That picture couldn't be opened." else { removePhoto(); photo = name }
        }
    }
    fun removePhoto() { photo?.let { old -> scope.launch(Dispatchers.IO) { photos.delete(listOf(old)) } }; photo = null }

    /** Photos need Gemma in Google's form. When another model answers here, it takes over for the chat that has the photo. */
    private suspend fun rightModelFor(withPhoto: Boolean) {
        if (!Tensor.here) return
        val had = way()
        forPhoto = withPhoto
        val works = Models.GEMMA_LITE.id in haveModels && liteWay() != null
        val want = if (withPhoto && works) Models.GEMMA_LITE else usual()
        if (want == big && way() == had || want.id !in haveModels) return
        big = want
        loadNow()
    }

    /** Loads the model in the middle of an answer. That goes on when the answer or the self-test is stopped meanwhile, or no model would be there afterwards. */
    private suspend fun loadNow() {
        model = ModelState.Loading; loadPart = 0f
        scope.launch { load() }.also { modelJob = it }.join()
    }

    // ---------- the test APK's comparison ----------

    /** What llama.cpp did on the graphics chip there. It never answers with it. */
    val gpuResult: GpuResult? get() { measuredNow; return GpuResult.of(store.gpu(big.id)) }
    /** True while something is being tried. The model is out of memory for that time. */
    var trying by mutableStateOf(false); private set
    private var trialJob: Job? = null

    // ---------- another app in front ----------

    var onScreen = false; private set
    /** True while the model has been put out of memory until the app is opened again. */
    private var resting = false

    /** Called when the app comes to the screen, and when it leaves it. */
    fun shown(yes: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!yes) away.left(now, messages.size, atWork())
        else if (away.back(now, messages.size, atWork())) newChat()
        onScreen = yes
        TalkService.now?.behind(!yes)
        if (yes) bubbleAllowed = Bubble.allowed(app)
        // in the background it would be measured slower than it is
        if (!yes) { trialJob?.cancel(); if (!store.keepReady) stopSelfTest(); return }
        // a voice may have been installed meanwhile
        if (tamilMissing || lookAgain) { lookAgain = false; startVoice() }
        google.look()
        if (resting) { resting = false; startModels() }
        stayReady()
        measureWhenIdle()
    }

    /** Android ends apps that aren't on the screen when it needs memory, the biggest first. This asks it not to; it is allowed only from the screen. */
    private fun stayReady() { if (store.keepReady && model == ModelState.Ready) ReadyService.start(app) }

    fun chooseKeepReady(on: Boolean) { store.keepReady = on; if (on) stayReady() else ReadyService.stop(app) }

    /** Gives the memory back until the app is opened again. */
    fun rest() {
        ReadyService.stop(app)
        if (onScreen || busy || callOn || testing || model != ModelState.Ready) return
        resting = true; model = ModelState.Loading; loadPart = 0f
        aheadJob?.cancel(); leaveTamil(0)
        scope.launch(Dispatchers.Default) { stopMeasuring(); if (resting) { inUse.forEach { Llm.unload(it.slot) }; if (Tensor.here) Lite.unload() } }
    }

    fun deleteModels() {
        if (busy || model == ModelState.Loading) return
        model = ModelState.Missing; loadedInMs = null; memoryUsed = null; haveModels = emptySet()
        store.bigModel = null; big = Models.all.first(); pickProblem = null
        ReadyService.stop(app)
        aheadJob?.cancel(); modelJob?.cancel()
        scope.launch(Dispatchers.Default) { stopMeasuring(); Models.all.forEach { Llm.unload(it.slot); File(fetcher.dir, it.file).delete() }; if (Tensor.here) { Lite.unload(); WayTrial.cache(app).deleteRecursively() } }
    }

    // ---------- models of older versions ----------

    /** How much room the models take that older versions downloaded and this one doesn't use. */
    var oldModelBytes by mutableStateOf(0L); private set
    /** True when Qwen3.5, which answered until version 1.0.96, is still on the phone. */
    var oldQwen by mutableStateOf(false); private set
    /** The models themselves, and what is left of downloads that were begun. */
    private fun filesOf(name: String) = listOf(name, "$name.part", "$name.split", "$name.split.parts").map { File(fetcher.dir, it) }.filter { it.isFile }
    private fun oldFiles() = Models.OLD.values.flatMap(::filesOf)

    private suspend fun lookForOldModels() {
        val old = withContext(Dispatchers.IO) {
            // LFM2.5 goes by itself, with what it had read
            filesOf(Models.LFM.second).forEach { it.delete() }
            File(app.cacheDir, "read").listFiles()?.forEach { if (it.name.startsWith(Models.LFM.first)) it.delete() }
            // a download that an older version began is of no use any more
            (Models.OLD.keys + Models.LFM.first).forEach { id -> store.downloadId(id).takeIf { it >= 0 }?.let { fetcher.cancel(it); store.setDownloadId(id, -1) } }
            oldFiles().map { it.name to it.length() }
        }
        oldModelBytes = old.sumOf { it.second }
        oldQwen = old.any { "Qwen3.5" in it.first }
    }

    fun deleteOldModels() { scope.launch { withContext(Dispatchers.IO) { oldFiles().forEach { it.delete() } }; lookForOldModels() } }

    // ---------- processor cores ----------

    val cores = Cores.ofThisPhone()

    /** The threads that answer: the number picked in Settings, or what was fastest when it was measured, or else as many as the phone has fast cores. */
    private fun threads(): Threads = store.threads.takeIf { it > 0 }?.let { Threads(Team(it), Team(it)) }
        ?: (if (Tensor.here) Ways.usable(tried, Way.LLAMA).firstOrNull()?.way?.team else null)?.let { Threads(it, Measured.of(store.measured(Models.GEMMA.id))?.threads?.read ?: it) }
        ?: Measured.of(store.measured(big.id))?.threads ?: Threads(cores.usual, cores.usual)

    /** What was measured on this phone with the model in use. Read [measuredNow] with it, so that the screen follows. */
    val measured: Measured? get() { measuredNow; return Measured.of(store.measured(big.id)) }
    private var measuredNow by mutableStateOf(0)
    /** How far a measurement is, 0 to 1. */
    var measuring by mutableStateOf<Float?>(null); private set
    private var measureJob: Job? = null
    private var idleJob: Job? = null

    private fun idle(compares: Boolean = false) = (compares || !comparing) && model == ModelState.Ready && !busy && !checking && waiting == null && !listening && !transcribing && !speaking && !callOn && !testing && !splitting && noteWork == null && aheadJob?.isActive != true

    /** Measures once for each model, while the app is open and has nothing to do. A question ends it; it then begins again later. */
    private fun measureWhenIdle() {
        if (idleJob?.isActive == true) return
        idleJob = scope.launch {
            var quiet = 0
            while (onScreen && (store.threads > 0 || unmeasured() || !agentRead || unread())) {
                delay(1000)
                quiet = if (idle() && !phone.savesPower()) quiet + 1 else 0
                if (quiet >= 3 && !agentRead && !comparing && measureJob?.isActive != true) { readForAgent(); quiet = 0; continue }
                if (quiet >= 6 && unread()) { readMaths(); quiet = 0; continue }
                if (quiet >= 6 && store.threads == 0 && measureJob?.isActive != true) { if (unmeasured()) measureSpeed(); quiet = 0 }
            }
        }
    }

    /** What a maths problem begins with is long for a slow phone, so it is read once ahead of the first one, while nobody waits. It then lies in a small file. */
    private var mathsReadFor by mutableStateOf<Long?>(null)
    private fun unread() = big != Models.GEMMA_LITE && !(model == ModelState.Ready && mathsReadFor == loadedInMs)
    private suspend fun readMaths() {
        val m = big; val load = loadedInMs
        val job = scope.launch(Dispatchers.Default) { warm(m, MathPrompt.start(tamil = false), MathPrompt.signsStart, MathPrompt.start(tamil = true)) }
        measureJob = job
        job.join()
        if (job.isCancelled || model != ModelState.Ready) return
        mathsReadFor = load
        if (messages.isNotEmpty() && !busy) readAhead()
    }

    /** The thread counts are for llama.cpp. How Gemma works on a Pixel is fixed. */
    private fun unmeasured() = big != Models.GEMMA_LITE && store.measured(big.id) == null
    /** True while the test APK's comparison is open: it decides itself what runs when. */
    var comparing by mutableStateOf(false); private set
    fun leaveComparison() { store.comparison = 2; trialJob?.cancel(); comparing = false; if (onScreen) measureWhenIdle() }
    fun compareAgain() { store.comparison = 0; store.clearGpu(Models.GEMMA.id); comparing = true }

    /** Tries the thread counts that fit this phone, in turns, and keeps the fastest for writing and for reading. */
    fun measureSpeed() {
        if (big == Models.GEMMA_LITE || measureJob?.isActive == true || !idle() || store.threads > 0) return
        val m = big; val usual = cores.usual
        // begun at once, so that the screen shows it and its end is always reached
        measureJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var picked: Threads? = null
            try {
                measuring = 0f
                val steps = cores.teams.size * 2 + 4; var step = 0
                suspend fun speed(t: Threads): Speed {
                    if (big != m || model != ModelState.Ready) throw CancellationException()
                    val s = withContext(Dispatchers.Default) { Llm.use(m.slot, t); Llm.speed(m.slot, 48, 10) } ?: throw CancellationException()
                    measuring = ++step / steps.toFloat()
                    return s
                }
                val best = mutableMapOf<Team, Speed>()
                repeat(2) { for (t in cores.teams) { val s = speed(Threads(t, t)); val had = best[t]; best[t] = if (had == null) s else Speed(maxOf(s.read, had.read), maxOf(s.write, had.write)) } }
                var choice = Cores.best(usual, best)
                // the fastest of many can be so by chance: once more, in turns with what was used before
                val old = mutableListOf<Speed>(); val new = mutableListOf<Speed>()
                repeat(2) { old += speed(Threads(usual, usual)); new += speed(choice) }
                fun List<Speed>.mean() = Speed(sumOf { it.read } / size, sumOf { it.write } / size)
                val before = old.mean(); var now = new.mean()
                if (now.read < before.read || now.write < before.write) {
                    choice = Threads(if (now.write < before.write) usual else choice.write, if (now.read < before.read) usual else choice.read)
                    now = Speed(maxOf(now.read, before.read), maxOf(now.write, before.write))
                }
                if (choice == Threads(usual, usual)) now = before
                picked = choice
                store.setMeasured(m.id, Measured(choice, before, now).toString()); measuredNow++
                Log.i("AiHelper", "measured ${m.id}: $best; $choice; before $before, now $now")
            } finally {
                // one block for all: coming back from another thread, a cancelled job would not get to the last line
                withContext(NonCancellable) {
                    withContext(Dispatchers.Default) { if (big == m) { Llm.use(m.slot, picked ?: threads()) } }
                    measuring = null
                }
            }
        }
    }

    /** A question goes first. */
    private suspend fun stopMeasuring() {
        val job = measureJob?.takeIf { !it.isCompleted } ?: return
        job.cancel()
        while (!job.isCompleted) { Llm.stop(); delay(20) }
    }

    fun setThreads(n: Int) {
        if (n == store.threads) return
        store.threads = n
        if (model == ModelState.Ready && !busy) startModels()
        if (n == 0 && onScreen) measureWhenIdle()
    }

    fun systemInfo(): String = runCatching { Llm.systemInfo() }.getOrDefault("")

    // ---------- chatting ----------

    private var aheadJob: Job? = null

    /**
     * Lets the model read the open chat before the next question. After the app starts, or another chat or model is picked, the first
     * answer would otherwise wait until the whole chat has been read. A question that comes earlier uses what has been read so far.
     */
    private fun readAhead() {
        if (aheadJob?.isActive == true) { aheadJob?.cancel(); halt() }
        aheadJob = scope.launch {
            while (model == ModelState.Loading) delay(100)
            if (model != ModelState.Ready || busy) return@launch
            val history = messages.toList()
            val about = Practice.of(history)?.takeIf { it != Practice.WHICH }
            agentLast = false
            withContext(Dispatchers.Default) {
                if (about != null) { val turns = practiceTurns(about, history); if (big == Models.GEMMA_LITE) liteAtWork(way(), turns) { Lite.ready(turns, MAX_ANSWER, TEMPERATURE) } else Llm.chat(big.slot, turns.map { it.role to it.text }, 0, 0f) { false } }
                else if (big == Models.GEMMA_LITE) { val turns = Prompt.turns(history, "", photoFile = ::photoFile); liteAtWork(way(), turns) { Lite.ready(turns, MAX_ANSWER, TEMPERATURE) } }
                else Llm.chat(big.slot, Prompt.build(history, ""), 0, 0f) { false }
            }
        }
    }

    @Volatile private var halts = 0
    /** Ends what the model is writing. */
    private fun halt() { halts++; Llm.stop(); if (Tensor.here) Lite.stop() }

    fun send(text: String, spoken: Boolean = false) {
        val with = photo
        val q = text.trim().ifEmpty { if (with != null) "What is in this photo?" else "" }
        if (q.isEmpty() || busy || waiting != null || checking || testing) return
        stopSpeaking()
        askedAt = SystemClock.elapsedRealtime()
        val aloud = spoken || store.speak
        answerJob = scope.launch {
            opening?.join()
            val q = if (with == null) begin(q, aloud) { act(it, aloud) } ?: return@launch else q
            if (with != null) photo = null
            if (model == ModelState.Loading) {
                waiting = q
                trialJob?.cancel()
                try { while (model == ModelState.Loading) delay(100) } finally { waiting = null }
            }
            if (busy) return@launch
            if (model != ModelState.Ready) { if (with == null && unseen(q, aloud)) return@launch; reply(q, "I need the model for that, and it isn't ready. Opening apps, the time and live prices work without it.", aloud); return@launch }
            if (with == null && (agent(q, aloud) || unseen(q, aloud))) return@launch
            if (aloud) answerAloud(q, with = with) else answer(q, with = with)
        }
    }

    /** A question that was asked while the model was still being loaded. */
    var waiting by mutableStateOf<String?>(null); private set

    // ---------- things done without the model ----------

    /** The apps that were asked about: "Which one, Maps or Google Maps?" */
    private var whichApp: List<AppName>? = null

    /** [said] with the question that it answers: "2" picks the second way to read a sum, and "exam" ends "When is my". */
    private fun goesOn(said: String): String = messages.lastOrNull()?.takeIf { it.role == "assistant" && Practice.of(messages.toList()) == null }?.text?.let { Readings.chosen(said, it) ?: Unfinished.joined(said, it) } ?: said

    /** Hands [said] to [does], one wish at a time. What is left for the model, or null when all is done. */
    private suspend fun begin(said: String, aloud: Boolean, does: suspend (String) -> Boolean): String? {
        val q = goesOn(said)
        // "Remember that my exam is on 12 March. When is my exam?" is something to keep, and then a question
        val (first, second) = (if (Practice.of(messages.toList()) != null) null else NoteTalk.both(q)) ?: return if (does(q)) null else q
        if (!remember(first, aloud)) return if (does(q)) null else q
        speakJob?.join()
        return if (does(second)) null else second
    }

    /** "Why is that?" after the calendar was read out: the model never saw what "that" is. */
    private suspend fun unseen(q: String, aloud: Boolean): Boolean { reply(q, Skills.unseen(q, messages.lastOrNull()?.sent) ?: return false, aloud); return true }

    /** Does what [q] asks for, if the app can do that itself. False when it is a question for the model. */
    private suspend fun act(q: String, aloud: Boolean): Boolean {
        // in an English practice talk nothing else is done: "I set an alarm for 6" is a sentence there
        english(q, aloud)?.let { whichApp = null; whichTown = false; clockAsked = null; offered = null; return it }
        agreed(q, aloud)?.let { return it }
        // "Remember my stocks: ITC 10 at 400" is a list to go through, not a note
        val shares = MineQuestion.of(q)
        if (shares?.typed != null) { live(q, shares, aloud); return true }
        // lists of shares and what else Tickertape tells, before the other lists of the app: "show my watchlist"
        val tickerAsked = if (WebQuestion.isWriting(q)) null else ScreenAnswers.pointedAt(q, messages.lastOrNull { it.role == "assistant" }?.text) ?: WebQuestion.of(q, asked())?.takeIf { it is Screen || it is Look || it is Yours }
        if (tickerAsked != null) { live(q, tickerAsked, aloud); return true }
        if (remember(q, aloud)) return true
        // a loan month by month and other tables of figures, before anything can take a part of the question
        if (tables(q, aloud)) return true
        // two requests in one: both must be ones that the app knows
        // "how much battery and how much RAM is left" is one question
        if (Jobs.mayBe(q) && StatusTalk.asks(q, phone.names).isEmpty() && clockAsked?.takeIf { it.asked == messages.lastOrNull()?.text } == null && !WebQuestion.isWriting(q)) {
            val now = withContext(Dispatchers.IO) { phone.now() }
            // what still has to be asked comes last, so that the next words can answer it
            Jobs.split(q, now, daily.lists.names())?.sortedBy { ClockTalk.step(it, now) is ClockTalk.Step.Ask }?.let { (first, second) -> if (act(first, aloud)) { speakJob?.join(); act(second, aloud); return true } }
        }
        // "today's meeting" can be the answer to "What should I remind you about?"
        val asked = clockAsked != null
        if (!asked && tellDay(q, aloud) || setClock(q, aloud) || asked && tellDay(q, aloud)) return true
        // "correct this sentence: open the YouTube" is about the sentence
        // a set phrase is said as people say it, and not as the model would put it together
        TamilPhrases.answer(q)?.let { whichApp = null; whichTown = false; reply(q, it, aloud); return true }
        if (WebQuestion.isWriting(q) || Prompt.wantsTamil(q)) { whichApp = null; whichTown = false; return false }
        if (aboutPhone(q, aloud)) return true
        if (aboutProcessor(q, aloud)) return true
        val town = whichTown; whichTown = false
        Unfinished.of(q)?.let { reply(q, it, aloud); return true }
        // "x plus 2 by 4" has two readings: the app asks which one is meant
        Readings.of(q)?.let { reply(q, it.text, aloud, maths = true, says = it.aloud); return true }
        if (everyday(q, aloud)) return true
        // a sum whose numbers are all in the question
        val sum = Sums.direct(q) ?: Order.answer(q)
        // a maths problem of a common kind, explained step by step
        if ((sum == null || Tutor.wantsSteps(q)) && !TableTalk.wanted(q)) withContext(Dispatchers.Default) { Tutor.solve(q) }?.let { reply(q, it.text(), aloud, maths = true, says = if (callOn) it.aloud() else null); return true }
        if (sum != null) { reply(q, sum, aloud); return true }
        if (openApp(TamilTalk.app(q)?.let { "open $it app" } ?: q, aloud, said = q)) return true
        // before the notes: "Which of my stocks should I check?" asks for no note
        if (shares != null) { live(q, shares, aloud); return true }
        // before anything is looked up: what the user told Thunai stays on the phone, and so does a question about it
        if (recall(q, aloud)) return true
        // "When is my eye test?" can stand in the calendar
        if (tellEvent(q, aloud)) return true
        // before the web: "Do you need the internet?" is about Thunai
        Honest.answer(q)?.let { reply(q, it, aloud); return true }
        // what a short form stands for, and the time in other cities: the model makes both up
        Terms.answer(q)?.let { reply(q, it, aloud); return true }
        Boards.answer(q)?.let { reply(q, it, aloud); return true }
        WorldTime.answer(q, System.currentTimeMillis(), java.util.TimeZone.getDefault())?.let { reply(q, it, aloud); return true }
        val lookup = WebQuestion.of(q, asked()) ?: if (town && q.length < 40 && q.split(' ').size <= 3) Lookup.Weather(q.trimEnd('.', '?', '!')) else null
        // "Where did I keep the umbrella?" isn't about the weather
        if (lookup != null && noSuchNote(q, aloud)) return true
        if (lookup != null && lookup.live) { live(q, lookup, aloud); return true }
        Skills.answer(q)?.let { reply(q, it, aloud); return true }
        // typed Tamil. A live chat has its own way, because an English answer can't be said in Tamil
        if (!callOn && WhichTongue.isTamil(q)) TamilTalk.clock(q, withContext(Dispatchers.IO) { phone.now() })?.let { reply(q, it, aloud); return true }
        if (!callOn && WhichTongue.isTamil(q) && TamilTalk.wantsLive(q)) { val l = TamilTalk.inEnglish(q)?.let { WebQuestion.of(it) }; if (l != null) live(q, l, aloud) else reply(q, TamilTalk.NOT_LIVE, aloud); return true }
        if (q.length > 100) return false
        if (PhoneFacts.asks(q)) { reply(q, PhoneFacts.answer(q, withContext(Dispatchers.IO) { phone.now() }), aloud); return true }
        if (askForNotes.containsMatchIn(q) && store.useNotes && docs.isEmpty() && noteWork == null) {
            reply(q, "You haven't added any files yet. Add them under Notes in the side menu, and I can answer from them.", aloud); return true
        }
        return noSuchNote(q, aloud)
    }

    /** A loan that a table was asked for, with the question for what it lacks, and the loan behind the last table. Each counts only right after its answer. */
    private var tableAsked: Pair<String, TableTalk.Loan>? = null
    private var tabled: Pair<String, TableTalk.Loan>? = null

    /** A calculation that is shown as a table, see TableTalk. */
    private suspend fun tables(q: String, aloud: Boolean): Boolean {
        val last = messages.lastOrNull()
        val open = tableAsked?.takeIf { it.first == last?.text }?.second
        val behind = tabled?.takeIf { it.first == last?.text }?.second ?: daily.loanBehind(last?.text)?.let { TableTalk.Loan(it.amount, it.rate, months = listOfNotNull(it.months)) }
        // "show it in a table": what was asked before it, if that was answered from the question alone
        val previous = messages.getOrNull(messages.lastIndex - 1)?.takeIf { it.role == "user" && last?.role == "assistant" && !Daily.isPrivate(last.sent) }?.text
        val step = TableTalk.again(q, behind, previous) ?: TableTalk.step(q, open) ?: return false
        tableAsked = null; tabled = null
        when (step) {
            is TableTalk.Step.Ask -> { tableAsked = step.text to step.loan; reply(q, step.text, aloud) }
            is TableTalk.Step.Say -> reply(q, step.text, aloud)
            is TableTalk.Step.Show -> {
                tabled = step.loan?.let { step.text to it }
                // the model is told that there are rows, so that it doesn't make them up later
                reply(q, step.text, aloud, table = step.table, says = if (callOn) step.text + if (WhichTongue.isTamil(step.text)) " அட்டவணை சாட்டில் உள்ளது." else " The table is in the chat." else null,
                    sent = step.text + "\n(The rows of the table are on the screen. They aren't shown to me.)")
            }
        }
        return true
    }

    /** The processor of this phone: its name, its cores and their speed are read from the phone, and a short test measures it. A model would make them up. */
    private suspend fun aboutProcessor(q: String, aloud: Boolean): Boolean {
        val asks = ProcessorTalk.asks(q, messages.filter { it.role == "user" }.map { if (it.photo != null) ProcessorTalk.OF_A_PHOTO + it.text else it.text }, phone.names)
        if (asks.isEmpty()) return false
        val tamil = WhichTongue.isTamil(q)
        val p = withContext(Dispatchers.IO) { phone.processor }
        val text = if (ProcessorTalk.Ask.Test in asks) testProcessor(tamil)
            else ProcessorTalk.answer(asks, p, if (ProcessorTalk.Ask.Clock in asks) withContext(Dispatchers.IO) { phone.clocks() } else emptyList(), tamil)
        reply(q, text, aloud)
        return true
    }

    /** True while the processor is being tested. */
    var testingCpu by mutableStateOf(false); private set

    /** About four seconds: one core of each kind by itself, then all of them, then their real clock. Not while a model works, because each would slow the other. */
    private suspend fun testProcessor(tamil: Boolean): String {
        if (model == ModelState.Loading) return if (tamil) "இந்த போன் இப்போது மொழி மாதிரியை ஏற்றிக்கொண்டிருக்கிறது, அதனால் CPU சோதனை சரியாக வராது. ஒரு நிமிடம் கழித்து மீண்டும் கேளுங்கள்." else "This phone is busy loading my models, so a CPU test would come out too slow. Ask me again in a minute."
        checking = true; testingCpu = true
        val ahead = aheadJob?.takeIf { it.isActive }
        try {
            stopMeasuring()
            if (ahead != null) { ahead.cancel(); while (!ahead.isCompleted) { halt(); delay(20) } }
            return withContext(Dispatchers.Default) {
                val p = phone.processor; val all = (0 until p.count).toList()
                val one = p.kinds.map { Llm.sums(listOf(it.cores.last())).first() }
                val each = Llm.sums(all)
                val t = CpuTest(one, each.sum(), Llm.clocks(all, 500), phone.savesPower(), lent = each.count { it > 0 })
                Log.i("AiHelper", "processor: $p, $t")
                ProcessorTalk.result(p, t, tamil)
            }
        } finally { checking = false; testingCpu = false; if (ahead != null && !callOn && !testing) readAhead() }
    }

    /** What an alarm, a timer or a task still needs: "6 in the morning or 6 in the evening?" */
    private var clockAsked: ClockTalk.Pending? = null
    /** Shows Android's question about the calendar, and tells the answer. Set by the screen while there is one. */
    var askForCalendar: (((Boolean) -> Unit) -> Unit)? = null

    /** Alarms, timers and tasks. In a live chat the microphone stays on: the Clock app and the calendar take them without coming to the front. */
    private suspend fun setClock(q: String, aloud: Boolean, /** What the chat shows as the question. */ said: String = q): Boolean {
        // only right after the question: not in another chat, and not after something else was said
        val asked = clockAsked?.takeIf { it.asked == messages.lastOrNull()?.text }; clockAsked = null
        if (asked == null && !ClockTalk.mayBe(q)) return false
        val now = withContext(Dispatchers.IO) { phone.now() }
        when (val step = ClockTalk.step(q, now, asked) ?: return false) {
            is ClockTalk.Step.Ask -> { clockAsked = step.next; reply(said, step.text, aloud) }
            is ClockTalk.Step.Say -> reply(said, step.text, aloud)
            is ClockTalk.Step.Do -> { val how = doIt(step.act); val done = ClockTalk.done(step.act, how, now, step.tamil, clock.next()); clockAsked = ClockTalk.after(step, how, done); reply(said, done, aloud) }
        }
        return true
    }

    private suspend fun doIt(act: ClockTalk.Act): ClockTalk.Result = when {
        // the self-test only wants to know what it would be
        testing -> when (act) { is ClockTalk.Act.Timer -> ClockTalk.Result.Taken; is ClockTalk.Act.Off -> ClockTalk.Result.TurnedOff; else -> ClockTalk.Result.Set }
        // the microphone doesn't work behind another app
        act is ClockTalk.SyncPage || act is ClockTalk.CalendarApp -> (if (act is ClockTalk.SyncPage) calendar.openSync() else calendar.openApp()).also { if (it == ClockTalk.Result.Taken && callOn) endCall() }
        act !is ClockTalk.Act.Task -> clock.set(act, onScreen)
        calendar.allowed() -> withContext(Dispatchers.IO) { calendar.add(act) }
        // the first time, Android asks
        !onScreen || askForCalendar == null -> ClockTalk.Result.Behind
        else -> { val yes = CompletableDeferred<Boolean>(); askForCalendar?.invoke { yes.complete(it) }; if (yes.await()) withContext(Dispatchers.IO) { calendar.add(act) } else ClockTalk.Result.NotAllowed }
    }

    /** The battery, the storage and the memory of this phone, or all about it: read now, and put into words without a model. */
    private suspend fun aboutPhone(q: String, aloud: Boolean): Boolean {
        val asks = StatusTalk.asks(q, phone.names)
        if (asks.isEmpty()) return false
        val tamil = WhichTongue.isTamil(q)
        val now = withContext(Dispatchers.IO) { phone.status() }
        whichApp = null; whichTown = false
        reply(q, StatusTalk.text(asks, now, tamil), aloud, status = StatusTalk.card(asks, now, tamil))
        return true
    }

    // ---------- the small things of a day ----------

    val daily = Daily(app)
    /** Shows Android's question about the contacts, and tells the answer. Set by the screen while there is one. */
    var askForContacts: (((Boolean) -> Unit) -> Unit)? = null
    /** Why the contacts are needed, while that is shown before Android's own question. */
    var contactsWhy by mutableStateOf<String?>(null); private set
    private var contactsSaid: CompletableDeferred<Boolean>? = null
    fun answerContactsWhy(yes: Boolean) { contactsWhy = null; contactsSaid?.complete(yes) }

    private suspend fun mayReadContacts(why: String): Boolean {
        contactsSaid?.complete(false)
        val said = CompletableDeferred<Boolean>(); contactsSaid = said; contactsWhy = why
        val go = try { said.await() } finally { contactsWhy = null; contactsSaid = null }
        val ask = askForContacts
        if (!go || ask == null) return false
        val answered = CompletableDeferred<Boolean>(); ask { answered.complete(it) }
        return answered.await()
    }

    /** Lists, the sums of a day, the torch, the volume and the dialer. */
    private suspend fun everyday(q: String, aloud: Boolean): Boolean {
        daily.answer(q, here())?.let { tell(q, it, aloud); return true }
        val need = ListTalk.ranOut(q)?.let { Agent.Job.Listed(it) } ?: PhoneTalk.nearTorch(q)?.let { Agent.Job.Phone(PhoneTalk.Do.Torch(it, WhichTongue.isTamil(q))) } ?: return false
        offer(q, listOf(need), withContext(Dispatchers.IO) { phone.now() }, aloud)
        return true
    }
    private fun here() = messages.lastOrNull().let { last -> Daily.Here(testing, onScreen, last?.text, last?.sent, asked(), { withContext(Dispatchers.IO) { phone.now() } }, ::mayReadContacts) }
    private suspend fun tell(q: String, said: Daily.Said, aloud: Boolean) {
        messages += Msg("user", q); messages += Msg("assistant", said.text, sent = said.sent)
        keepChat()
        if (aloud) sayReply(said.text, onPhone = said.sent != null)
        // nobody wants to be listened to in a phone call
        if (said.leaves && callOn) endCall()
    }

    // ---------- free wording ----------

    /** What was offered: "Should I add milk to your shopping list?" It counts only right after that question. */
    private var offered: Pair<String, List<Agent.Job>>? = null

    private suspend fun offer(q: String, jobs: List<Agent.Job>, now: PhoneNow, aloud: Boolean) {
        val (new, there) = notThere(jobs)
        val all = together(there + if (new.isEmpty()) emptyList() else listOf(Daily.Said(Agent.offer(new, now))))
        if (new.isNotEmpty()) offered = all.text to new
        tell(q, all, aloud)
    }
    /** [jobs] without what is on the list already, and what to say about that: nobody wants to be asked for milk that is there. */
    private fun notThere(jobs: List<Agent.Job>): Pair<List<Agent.Job>, List<Daily.Said>> {
        val said = mutableListOf<Daily.Said>()
        return jobs.mapNotNull { j -> val add = (j as? Agent.Job.Listed)?.d as? ListTalk.Do.Add; if (add == null) j else daily.unlisted(add, here()).let { (left, there) -> there?.let(said::add); left?.let { Agent.Job.Listed(it) } } } to said
    }

    /** "Yes" or "no" to an offer. Null when there is none, or something else was said. */
    private suspend fun agreed(q: String, aloud: Boolean): Boolean? {
        val (asked, jobs) = offered ?: return null; offered = null
        if (messages.lastOrNull()?.text != asked) return null
        val yes = Agent.agreed(q) ?: return null
        tell(q, if (yes) together(jobs.map { run(it) }) else Daily.Said(Agent.left(WhichTongue.isTamil(asked))), aloud)
        return true
    }

    /**
     * For a sentence that no rule knows, but that sounds like something the app can do: the model picks one of the app's own actions, and the code checks and does it, see [Agent].
     * What only looks is done at once; before anything is changed, the app asks. False when it is an ordinary question after all.
     */
    private suspend fun agent(q: String, aloud: Boolean): Boolean {
        if (model != ModelState.Ready || busy || !agentRead || !Agent.mayBe(q) || Tutor.isProblem(q) || Tutor.askedStep(q) != null || Practice.wish(q, messages.toList()) != null) return false
        val began = SystemClock.elapsedRealtime()
        val now = withContext(Dispatchers.IO) { phone.now() }
        checking = true; checkingWhat = "Thinking\u2026"
        val jobs = try {
            stopMeasuring(); rightModelFor(withPhoto = messages.any { it.photo != null })
            val out = StringBuilder()
            // the open chat waits meanwhile. After another free wording it does so already
            if (big != Models.GEMMA_LITE && !agentLast) withContext(Dispatchers.Default) { Llm.aside(big.slot) }
            agentLast = true
            val how = withContext(Dispatchers.Default) { bigChat(Agent.turns(q).map { (role, words) -> Turn(role, words) }, Agent.MAX_TOKENS, temp = 0f) { out.append(it); !Agent.enough(out) } }
            // what it was about stays out of the log
            Log.i("AiHelper", "free wording: read ${how.promptTokens - how.reused} of ${how.promptTokens} tokens in ${SystemClock.elapsedRealtime() - began} ms")
            Agent.read(out.toString(), q, now)
        } finally { checking = false; checkingWhat = "" }
        if (jobs.isEmpty()) return false
        // "Should I open Facebook?" makes no sense where it isn't
        jobs.firstNotNullOfOrNull { it as? Agent.Job.Open }?.let { j -> if (withContext(Dispatchers.IO) { AppNames.find(j.app, apps.all()) } == AppNames.Found.None) { tell(q, Daily.Said("I can't find an app called ${j.app} on this phone."), aloud); return true } }
        val said = jobs.filter { it.reads }.map { run(it) }.toMutableList()
        val (changes, there) = notThere(jobs.filter { !it.reads })
        said += there
        val open = changes.firstNotNullOfOrNull { (it as? Agent.Job.Clock)?.step as? ClockTalk.Step.Ask }
        if (open != null) said += Daily.Said(Agent.ask(open)) else if (changes.isNotEmpty()) said += Daily.Said(Agent.offer(changes, now))
        val all = together(said)
        if (open != null) clockAsked = open.next.copy(asked = all.text) else if (changes.isNotEmpty()) offered = all.text to changes
        tell(q, all, aloud)
        // the model has read something else than the chat now: it goes back to that before the next question comes
        if (!callOn && !testing) readAhead()
        return true
    }

    private fun together(l: List<Daily.Said>) = l.singleOrNull() ?: Daily.Said(l.joinToString("\n") { it.text }, if (l.all { it.sent == null }) null else l.joinToString("\n") { it.sent ?: it.text }, l.any { it.leaves })

    /** Does one job, and says what became of it. */
    private suspend fun run(j: Agent.Job): Daily.Said = when (j) {
        is Agent.Job.Clock -> (j.step as ClockTalk.Step.Do).let { step -> val now = withContext(Dispatchers.IO) { phone.now() }; val how = doIt(step.act); val said = ClockTalk.done(step.act, how, now, step.tamil, clock.next()); clockAsked = ClockTalk.after(step, how, said); Daily.Said(said) }
        is Agent.Job.OnDay -> { val now = withContext(Dispatchers.IO) { phone.now() }; Daily.Said(DayBrief.say(readDays(j.ask.day, j.ask.day, now), j.ask.day, now, j.ask.tamil), CalendarTalk.UNSEEN) }
        is Agent.Job.More -> { val now = withContext(Dispatchers.IO) { phone.now() }; Daily.Said(DayTalk.say(readDays(j.ask.first, j.ask.last, now), j.ask, now), CalendarTalk.UNSEEN) }
        is Agent.Job.Listed -> daily.run(j.d, here())
        is Agent.Job.Call -> daily.run(j.who, here())
        is Agent.Job.Phone -> daily.run(j.d, here())
        is Agent.Job.Note -> withContext(Dispatchers.IO) { try { keeps.keep(j.text, day(), j.tamil).text } catch (e: IOException) { "The phone didn't let me save that. Is its storage full?" } }.let { Daily.Said(it) }
        is Agent.Job.Brief -> {
            val sees = testing || !j.on || mayReadCalendar(); val at = j.at ?: store.briefAt
            if (!testing) withContext(Dispatchers.IO) { Morning.choose(app, j.on, at) }
            Daily.Said(Agent.brief(j.on, at, testing || Morning.canShow(app), sees, withContext(Dispatchers.IO) { phone.now() }, j.tamil))
        }
        is Agent.Job.Open -> when (val found = withContext(Dispatchers.IO) { AppNames.find(j.app, apps.all()) }) {
            is AppNames.Found.One -> Daily.Said(if (!testing && callOn && !onScreen && !Bubble.allowed(app)) "I can open ${found.app.label} only while Thunai is on the screen." else if (testing || apps.open(found.app)) "Opening ${found.app.label}." else "Android didn't let me open ${found.app.label}.")
            is AppNames.Found.Ask -> { whichApp = found.apps; val names = found.apps.map { it.label }; Daily.Said(if (names.size == 1) "Do you mean ${names[0]}? Say yes to open it." else "Which one: ${names.dropLast(1).joinToString(", ")} or ${names.last()}?") }
            AppNames.Found.None -> Daily.Said("I can't find an app called ${j.app} on this phone.")
        }
    }

    // ---------- a day of the calendar ----------

    /** The last day that was read out. */
    private var lastDay: LocalDate? = null

    /** Reads out the day of the phone's calendar that [q] asks for. The model has no part in it, and doesn't get to see it afterwards. */
    private suspend fun tellDay(q: String, aloud: Boolean): Boolean {
        val after = messages.lastOrNull()?.sent == CalendarTalk.UNSEEN
        if (!CalendarTalk.mayBe(q, after) && !DayTalk.mayBe(q)) return false
        val now = withContext(Dispatchers.IO) { phone.now() }
        // "every morning" is the brief
        Agent.eachMorning(q, now)?.let { offer(q, listOf(it), now, aloud); return true }
        // "And the day after?" counts from the day that was read out
        val next = lastDay?.takeIf { after }?.let { DayTalk.dayAfter(q, it) }
        val more = if (next != null) null else DayTalk.asks(q, now, after, messages.lastOrNull()?.text)
        val day = next ?: if (more != null) null else when (val ask = CalendarTalk.asks(q, now, after) ?: return false) {
            // "When is my next meeting?" can stand in what the user asked to remember
            is CalendarTalk.Ask.NotOneDay -> { if (!recall(q, aloud)) reply(q, Skills.answer(q) ?: CalendarTalk.oneDay(ask.tamil), aloud); return true }
            is CalendarTalk.Ask.OnDay -> ask
        }
        lastDay = more?.last ?: day!!.day
        val read = readDays(more?.first ?: day!!.day, more?.last ?: day!!.day, now)
        messages += Msg("user", q); messages += Msg("assistant", if (more != null) DayTalk.say(read, more, now) else DayBrief.say(read, day!!.day, now, day.tamil), sent = CalendarTalk.UNSEEN)
        keepChat()
        if (aloud) sayReply(messages.last().text, onPhone = true)
        return true
    }

    /** "When is my eye test?", from the calendar. Android isn't asked for it here: the question may be about something else. */
    private suspend fun tellEvent(q: String, aloud: Boolean): Boolean {
        val ask = EventTalk.asks(q) ?: return false
        if (locked || !testing && !days.allowed()) return false
        val now = withContext(Dispatchers.IO) { phone.now() }; val today = DayBrief.today(now)
        val said = DayTalk.named(readDays(today, today.plusDays(EventTalk.AHEAD), now), ask, now)
        if (said == null) {
            // both places were looked at
            if (!ask.own || keeps.nothing(q, messages.map { it.text }) == null || store.useNotes && docs.isNotEmpty()) return false
            reply(q, if (ask.tamil) "அதைப் பற்றி என் குறிப்புகளிலும் இல்லை, அடுத்த ${EventTalk.AHEAD} நாட்களுக்கான உங்கள் காலண்டரிலும் அந்தப் பெயரில் எதுவும் இல்லை, அதனால் ஊகித்துச் சொல்ல மாட்டேன்." else "I have no note about that, and nothing with that name is in your calendar for the next ${EventTalk.AHEAD} days, so I won't guess. Say \u201cremember that\u2026\u201d and I'll keep it for the next time.", aloud)
            return true
        }
        messages += Msg("user", q); messages += Msg("assistant", said, sent = CalendarTalk.UNSEEN)
        keepChat()
        if (aloud) sayReply(said, onPhone = true)
        return true
    }

    /** The self-test has events of its own: its report is made to be shared. */
    private suspend fun readDays(first: LocalDate, last: LocalDate, now: PhoneNow): DayRead =
        if (testing) DayBrief.madeUp(now) else if (!mayReadCalendar()) (if (onScreen) DayRead.NotAllowed else DayRead.Behind) else withContext(Dispatchers.IO) { days.read(first, last, now.zone.toZoneId()) }

    /** The first time, Android asks. */
    private suspend fun mayReadCalendar(): Boolean {
        val ask = askForCalendar
        if (days.allowed() || !onScreen || ask == null) return days.allowed()
        val answered = CompletableDeferred<Boolean>(); ask { answered.complete(it) }; answered.await()
        return days.allowed()
    }

    /** The morning's notification was tapped: the same as asking for the day, aloud, with the calendar as it is now. */
    fun morning() {
        scope.launch {
            // the tap opens the app's screen, which Android may need for a question
            withTimeoutOrNull(10_000) { while (!onScreen) delay(50) }
            opening?.join()
            if (callOn) endCall() else if (busy || waiting != null || listening) stop()
            callJob?.join()
            while (busy || checking || listening || transcribing) delay(50)
            if (testing) return@launch
            stopSpeaking(); clockAsked = null
            askedAt = SystemClock.elapsedRealtime()
            tellDay(if (store.briefInTamil) "இன்று என் நாள் எப்படி இருக்கு?" else "What's my day?", aloud = true)
        }
    }

    /** The same for a question that was spoken in Tamil. */
    private suspend fun actInTamil(q: String, aloud: Boolean): Boolean {
        if (Practice.of(messages) != null) return act(q, aloud)
        TamilTalk.clock(q, withContext(Dispatchers.IO) { phone.now() })?.let { reply(q, it, aloud); return true }
        TamilTalk.app(q)?.let { if (openApp("open $it", aloud, said = q)) return true }
        if (act(q, aloud)) return true
        if (TamilTalk.wantsLive(q)) {
            // gold and silver can be told in Tamil, the other live numbers only in English
            val metal = (TamilTalk.inEnglish(q)?.let { WebQuestion.of(it) } as? Lookup.Prices)?.takeIf { l -> l.of.all { it == Instrument.Gold || it == Instrument.Silver } }
            if (metal != null) live(q, metal, aloud) else reply(q, TamilTalk.NOT_LIVE, aloud)
            return true
        }
        return false
    }

    /** The questions of a chat with their answers, and whether these came from the user's files. */
    private fun askedOfFiles(history: List<Msg>) = history.zipWithNext().filter { (a, b) -> a.role == "user" && b.role == "assistant" && !Daily.isPrivate(b.sent) }
        .map { (a, b) -> FollowUp.Asked(a.text, b.text, b.sources.any(ofFile::containsMatchIn)) }
    private val ofFile = Regex(", part \\d+$")

    /** What the user wrote in this chat, up to now, without what was about the calendar, lists and contacts: parts of it can go into a search. */
    private fun asked(history: List<Msg> = messages.toList()) = history.filterIndexed { i, m -> m.role == "user" && !Daily.isPrivate(history.getOrNull(i + 1)?.sent) }.map { it.text }

    /** A text that may need what a note says, unlike a sentence to correct. */
    private val drafts = Regex("^(?:(?:please|can you|could you|help me)[ ,]+)*(?:to )?(?:write|draft|prepare)\\b", RegexOption.IGNORE_CASE)
    private val askForNotes = Regex("\\b(?:my|the) (?:notes?|datasheet|data sheet|pdf|manual|document)\\b", RegexOption.IGNORE_CASE)

    /** True after "Which town?", so that the next message can be just its name. */
    private var whichTown = false
    /** True while a live number is being fetched. */
    var checking by mutableStateOf(false); private set
    /** What is being done for that, when it takes longer. */
    var checkingWhat by mutableStateOf(""); private set

    /** "Other stocks" are others than those of the plans in this chat, or of the last one that was given at all. */
    private fun notAgain(l: Lookup.Plan): Lookup.Plan {
        val last = messages.lastOrNull { it.plan != null }?.plan
        return if (l.other && last == null && !testing) store.lastPicks.let { if (it.isEmpty()) l else l.copy(left = it, deep = 1) } else l.leaving(last)
    }

    /** Weather and prices come straight from their source, with the time they were taken. When there is no source to ask, the app says so and gives no number. */
    private suspend fun live(q: String, asked: Lookup, aloud: Boolean) {
        val l = if (asked == Lookup.WhichPlace) store.town?.let { Lookup.Weather(it) } ?: asked else if (asked is Lookup.Plan) notAgain(asked) else asked
        val now = withContext(Dispatchers.IO) { phone.now() }
        val tamil = WhichTongue.isTamil(q)
        val problem = when {
            // needs no numbers: such money shouldn't go into shares at all
            l is Lookup.Plan && PlanAnswers.tooSoon(l) -> PlanAnswers.soon(tamil)
            l is Lookup.Mine && l.typed == null && !Web.knowsShares -> if (tamil) ReviewAnswers.NOTHING_TAMIL else ReviewAnswers.NOTHING
            l is Lookup.NoSource && tamil -> "இதன் விலையைச் சொல்லும் இலவச ஆதாரம் என்னிடம் இல்லை, அதனால் ஊகித்துச் சொல்ல மாட்டேன்."
            l is Lookup.NoSource -> "I have no free source for ${l.what} prices, so I can't tell you, and I won't guess."
            !store.useWeb -> if (tamil) "இதற்கு இணையம் தேவை. அமைப்புகளில், Internet பக்கத்தில், இணையத்தில் தேடுவது அணைக்கப்பட்டுள்ளது." else "Live numbers need the internet, and looking things up is switched off in Settings, under Internet."
            now.network == null -> if (tamil) "இப்போது இணையம் இல்லை. இணைத்த பிறகு மீண்டும் கேளுங்கள்." else "That is not available offline. Connect to the internet and ask me again."
            l == Lookup.WhichPlace -> { whichTown = true; "Which town? I will remember it for next time." }
            else -> null
        }
        if (problem != null) return reply(q, problem, aloud)
        // a list in the chat is kept for the next time, unless Tickertape tells what there is
        if (l is Lookup.Mine && l.typed != null && !tickertape.seesMine && !testing) keepShares(l.typed)
        checking = true
        val long = l is Lookup.Plan || l is Lookup.Mine
        // many companies are looked at, which takes longer than anyone likes to wait in silence
        val wait = if (long && aloud) scope.launch { sayAloud(PhoneVoice.sentences(if (l is Lookup.Mine) (if (tamil) "உங்கள் பங்குகள் ஒவ்வொன்றையும் பார்க்கிறேன். கொஞ்சம் நேரம் ஆகும்." else "I'm looking at each share you own. This takes a moment.") else if (tamil) "நிறுவனங்களின் கணக்குகளைப் பார்க்கிறேன். கொஞ்சம் நேரம் ஆகும்." else "I'm looking at the companies' numbers and today's prices. This takes a moment.")) }.also { speakJob = it } else null
        Web.planStep = { main.post { if (checking) checkingWhat = it } }
        val f = try { Web.find(l, brief = long && callOn, zone = now.zone, clock24 = now.clock24) } finally { checking = false; checkingWhat = "" }
        val onTape = l is Screen || l is Look || l is Yours
        if (long || onTape || l is Lookup.Share || l is Lookup.Etfs) tapeLink.look()
        wait?.join()
        if (f != null && l is Lookup.Weather) store.town = l.place
        f?.plan?.takeIf { it.picks.isNotEmpty() && !testing }?.let { store.lastPicks = it.left + it.picked }
        if (f == null) reply(q, if (tamil) "அந்த எண்களை இப்போது பெற முடியவில்லை, அதனால் ஊகித்துச் சொல்ல மாட்டேன். சிறிது நேரம் கழித்து மீண்டும் கேளுங்கள்." else "I couldn't get that from ${if (l is Lookup.Weather) "the weather service" else if (l is Lookup.Share) "the stock price services for \u201c${l.words}\u201d" else if (onTape) "Tickertape" else if (long) "the services with the companies' numbers" else if (l is Lookup.Fund) "the mutual fund service for \u201c${l.name}\u201d" else "the price service"} just now, so I won't guess. Please try again in a moment.", aloud)
        else reply(q, f.tamil?.takeIf { tamil } ?: f.text, aloud, web = if (f.from.isEmpty()) "" else from(f), cards = f.cards, plan = f.plan, review = f.review, says = f.says, table = f.table)
    }

    // ---------- the owner's Tickertape account ----------

    val tapeLink = (app as AiApp).tape
    private val tickertape = tapeLink.account.also { Web.tickertape = it }
    val tape get() = tapeLink.state
    /** Whether Tickertape may tell which shares the user owns. */
    val tapeSeesMine get() = tape == TapeState.On && tickertape.seesMine
    private val sharesFile = LockedFile(app, "shares")
    /** The shares that the user typed, as they typed them. Kept locked, on this phone only. */
    var typedShares by mutableStateOf(sharesFile.load().orEmpty()); private set
    init { Web.typedShares = { typedShares } }
    fun keepShares(text: String) { typedShares = text.trim(); val t = typedShares; scope.launch(Dispatchers.IO) { runCatching { sharesFile.save(t.ifEmpty { null }) } } }

    private fun from(f: Found) = f.from.joinToString(", ") + ". Sent: \u201c${f.sent}\u201d"

    /** [said] is what the chat shows as the question. */
    private suspend fun open(q: String, a: AppName, aloud: Boolean, said: String) {
        // from behind another app, Android lets only an app open one that may show over others
        if (!testing && callOn && !onScreen && !Bubble.allowed(app)) return reply(said, if (WhichTongue.isTamil(said)) "துணை திரையில் இருக்கும்போது மட்டுமே என்னால் ${a.label} திறக்க முடியும்." else "I can open ${a.label} only while Thunai is on the screen.", aloud)
        // the self-test only wants to know which app it would be
        val opened = testing || apps.open(a)
        // the live chat goes on behind the other app. Without its service the microphone gives nothing there
        if (opened && callOn && TalkService.now == null) endCall()
        reply(said, if (opened && WhichTongue.isTamil(said)) "${a.label} திறக்கிறேன்." else if (opened) "Opening ${a.label}." else "Android didn't let me open ${a.label}.", aloud)
    }

    private suspend fun openApp(q: String, aloud: Boolean, said: String = q): Boolean {
        val asked = whichApp; whichApp = null
        val chosen = asked?.let { AppNames.answer(q, it) }
        val request = AppNames.request(q)
        if (chosen == null && request == null) return false
        val found = chosen?.let { AppNames.Found.One(it) } ?: withContext(Dispatchers.IO) { AppNames.find(request!!.name, apps.all()) }
        when (found) {
            is AppNames.Found.One -> open(q, found.app, aloud, said)
            is AppNames.Found.Ask -> {
                whichApp = found.apps
                val names = found.apps.map { it.label }
                reply(said, if (names.size == 1) "Do you mean ${names[0]}? Say yes to open it." else "Which one: ${names.dropLast(1).joinToString(", ")} or ${names.last()}?", aloud)
            }
            AppNames.Found.None -> if (request?.sure == true) reply(said, "I can't find an app called ${request.name} on this phone.", aloud) else return false
        }
        return true
    }

    /** Puts an answer that didn't need the model in the chat, and says it. In a live chat it waits until it has been said. */
    private suspend fun reply(q: String, text: String, aloud: Boolean, web: String = "", cards: List<StockCard> = emptyList(), plan: PlanCard? = null, review: ReviewCard? = null, maths: Boolean = false, says: String? = null, practice: String? = null, status: StatusCard? = null, table: TableCard? = null, sent: String? = null) {
        messages += Msg("user", q); messages += Msg("assistant", text, sent = sent, web = web, cards = cards, plan = plan, review = review, maths = maths, status = status, table = table).also { it.practice = practice }
        keepChat()
        if (aloud) sayReply(says ?: text, maths = maths)
    }

    /** With [onPhone], a voice that would send the text to its maker isn't used. */
    private suspend fun sayReply(text: String, onPhone: Boolean = false, maths: Boolean = false) {
        speakJob = scope.launch { sayAloud(PhoneVoice.sentences(if (maths) SpokenMaths.words(text) else text), answers = true, onPhone = onPhone) }
        if (callOn) { callReply = text; callPhase = CallPhase.Speaking; speakJob?.join() }
    }

    /** Saves the open chat. What the self-test asks isn't one. */
    private suspend fun keepChat() {
        if (testing) return
        val saved = messages.toList()
        val id = chatId
        withContext(NonCancellable + Dispatchers.IO) { chats.save(id, saved) }
        chatsChanged++
    }

    /** Asks the model and says the answer while it is being written, starting with its first words. */
    private suspend fun answerAloud(q: String, inCall: Boolean = false, with: String? = null, tamil: Boolean = false, onPiece: (String) -> Unit = {}, onFirst: () -> Unit = {}) = coroutineScope {
        val feed = SpeechFeed()
        val said = Channel<String>(Channel.UNLIMITED)
        speakJob = launch { sayAloud(said, answers = true, onFirst = onFirst) }
        try {
            val (_, ok) = answer(q, inCall, with, tamil) { piece -> onPiece(piece); feed.feed(piece).forEach { said.trySend(it) } }
            if (ok) feed.finish().forEach { said.trySend(it) }
        } finally { said.close() }
    }

    /** Asks the model, shows the answer as it is written, and keeps the chat. [onPiece] gets each new piece, off the main thread. */
    private suspend fun answer(q: String, inCall: Boolean = false, with: String? = null, tamil: Boolean = false, onPiece: ((String) -> Unit)? = null): Pair<String, Boolean> {
        val asked = SystemClock.uptimeMillis()
        val system = Prompt.SYSTEM
        val history = messages.toList()
        val user = Msg("user", q, photo = with)
        val reply = Msg("assistant", "")
        // first, so that nobody sees the empty answer and takes it for a finished one
        busy = true; agentLast = false
        messages += user
        messages += reply
        try {
            stopMeasuring()
            rightModelFor(withPhoto = with != null || history.any { it.photo != null })
            if (with == null) when (val w = Practice.wish(q, history)) {
                is Practice.Wish.Check -> if (w.said != null && w.stored == null) return checkEnglish(w.said, w, history, user, reply, asked, onPiece)
                is Practice.Wish.Talk -> return talk(w.about, history, user, reply, asked, inCall, onPiece)
                else -> {}
            }
            if (with != null && (big != Models.GEMMA_LITE || model != ModelState.Ready)) {
                reply.text = "The photo couldn't be read on this phone just now."
                return reply.text to false
            }
            reply.model = big.short
            // what is to be reworded or translated is a text, not something to look up or to work out
            val rewording = with == null && !tamil && Reword.asked(q)
            val toTamil = !rewording && !tamil && Prompt.wantsTamil(q)
            // a maths problem is explained in steps, in a chat of its own; nothing is looked up for it
            val before = history.takeLast(2).takeIf { it.size == 2 && it[1].maths }
            // a table is drawn from what the model writes, and the maths steps make none
            val asTable = !rewording && !toTamil && with == null && TableTalk.wanted(q)
            if (!rewording && !toTamil && !asTable && with == null && !WebQuestion.isWriting(q) && Tutor.askedStep(q) == null && (Tutor.isProblem(q) || before != null && Tutor.changes(q))) return explain(q, reply, inCall, asked, before, onPiece)
            // "why step 2?"
            val step = if (rewording || with != null) null else history.lastOrNull { it.maths }?.let { m -> Tutor.askedStep(q)?.let { n -> Tutor.stepOf(m.text, n)?.let { MathPrompt.aboutStep(q, n, it) } } }
            val found: List<Hit> = if (step == null && store.useNotes && !testing && !locked && !rewording && !toTamil && with == null && !WebQuestion.isWriting(q)) withContext(Dispatchers.IO) { runCatching { notes.search(q, carried = FollowUp.carried(q, askedOfFiles(history))) }.getOrDefault(emptyList()) } else emptyList()
            // someone who is waiting in a live chat gets the best part of the notes; reading three takes the model three times as long
            val hits = if (inCall) found.take(1) else found
            // "How should I prepare for my exam?" comes with the note about that exam
            val told = if (step != null || locked || rewording || toTamil || with != null || WebQuestion.isWriting(q) && !drafts.containsMatchIn(q)) null else withContext(Dispatchers.IO) { keeps.forModel(q, day()) }
            // what is added goes with the question, and stays with it: a changed earlier text would have to be read again
            val added = if (rewording) "" else (if (toTamil || WebQuestion.isWriting(q)) "" else withContext(Dispatchers.IO) { PhoneFacts.forQuestion(q, phone.now(), if (ProcessorTalk.concerns(q)) ProcessorTalk.fact(phone.processor) else null) }) + (if (toTamil || WebQuestion.isWriting(q)) "" else Terms.note(q)) + (if (tamil || inCall || toTamil || WebQuestion.isWriting(q)) "" else Prompt.typedIn(q, history.lastOrNull()?.text)) + if (tamil) Prompt.spokenTamil(q) else if (inCall) Prompt.spoken(q, lite = big == Models.GEMMA_LITE) else ""
            val listed = if (rewording || toTamil || with != null || step != null) emptyList() else withContext(Dispatchers.Default) { commands.find(q, asked(history).lastOrNull()) }
            // small things that the model can't know are looked up, when the phone is online; the notes come first
            val lookup = if (step != null || !store.useWeb || rewording || tamil || toTamil || with != null || told != null || hits.isNotEmpty() || listed.isNotEmpty()) null else WebQuestion.of(q, asked(history))?.takeIf { !it.live }
            val web = if (lookup != null && withContext(Dispatchers.IO) { phone.network() } != null) Web.find(lookup, brief = inCall) else null
            if (web == null && lookup is Lookup.News) {
                val said = "News isn't available right now, because I can't reach it on the internet."
                onPiece?.invoke(said); reply.text = said
                return said to true
            }
            // a percentage, total, difference or average: the model finds the numbers, the code does the sum
            val given = WebQuestion.given(asked(history))
            val sum = if (step != null || rewording || tamil || toTamil || asTable || with != null || hits.isNotEmpty() || listed.isNotEmpty()) null else Sums.needed(q, given)
            if (sum != null) {
                val wanted = StringBuilder(); var enough = false
                val r = withContext(Dispatchers.Default) {
                    // one line is enough; it takes no part in the chance that other answers have
                    bigChat(Sums.chat(q, sum, given).map { (role, words) -> Turn(role, words) }, 60, temp = 0f) { wanted.append(it); enough = '\n' in wanted.trimStart(); !enough }
                }
                val said = if (r.done) Sums.answer(sum, wanted.toString(), (given + q).joinToString("\n")) else null
                // the model has read something else than the chat now: it reads that again before the next question comes
                if (said != null && !testing) scope.launch { while (busy) delay(50); if (!callOn && model == ModelState.Ready) readAhead() }
                Log.i("AiHelper", "sum: '${wanted.toString().trim().replace("\n", " / ")}' gives $said")
                if (said != null) {
                    onPiece?.invoke(said); reply.text = said
                    reply.stats = "first word %.1f s".format((SystemClock.uptimeMillis() - asked) / 1000f)
                    return said to true
                }
                if (r.code == ChatResult.STOPPED && !enough) { reply.text = "(stopped)"; return reply.text to false }
                // the numbers weren't there, or not where the model looked: an ordinary answer then
            }
            val ofPhoto = with != null && Tutor.inPhoto(q)
            val withNotes = if (step != null) q + step else if (ofPhoto) q + MathPrompt.PHOTO else if (rewording) q + Prompt.REWORD else Prompt.withNotes(q, hits) + Prompt.fromList(listed) + Prompt.fromWeb(web?.text, missing = lookup != null && web == null) + (if (inCall || tamil) "" else if (listed.isNotEmpty()) Prompt.listHint(q) else if (hits.isEmpty() && web == null) (if (sum != null) Prompt.SUM else Prompt.hint(q, lite = big == Models.GEMMA_LITE)) else "") + (if (asTable) Prompt.TABLE else "") + told?.first.orEmpty() + added
            user.sent = withNotes
            reply.maths = step != null || ofPhoto
            reply.commands = listed.map { it.text }
            if (hits.isNotEmpty() || told != null) { reply.sources = told?.second.orEmpty() + hits.map { "${it.doc}, part ${it.part}" } }
            val written = StringBuilder()
            var shown = 0L
            var firstAt = 0L
            // a translation to Tamil shows, and is said, from its first Tamil letter on: without one it isn't a translation, see below
            var held = toTamil
            // "I do not have access to your list" and "I have added it" are wrong whenever a model says them, see Claims
            var unsure = !toTamil && with == null && step == null && !rewording && !WebQuestion.isWriting(q); var instead: String? = null
            val onText: (String) -> Boolean = onText@{ whole ->
                val piece = if (tamil) Prompt.onlyTamil(whole) else whole
                written.append(piece)
                if (held && Tongue.of(written.toString()) != Tongue.Tamil) return@onText true
                if (unsure) {
                    if (Claims.wait(written.toString(), q)) return@onText true
                    instead = Claims.instead(written.toString(), q)
                    if (instead != null) return@onText false
                    unsure = false; held = written.length > piece.length
                }
                onPiece?.invoke(if (held) written.toString() else piece); held = false
                val now = SystemClock.uptimeMillis()
                if (firstAt == 0L) firstAt = now
                if (now - shown > 80) { shown = now; val t = written.toString(); main.post { reply.text = t } }
                true
            }
            suspend fun ask(chat: List<Turn>) = withContext(Dispatchers.Default) {
                val wrong = wrongFirst; wrongFirst = null
                if (wrong != null) { onText(wrong); ChatResult(ChatResult.DONE, 0, 0, 1, 0, 0) }
                else bigChat(chat, MAX_ANSWER, onText = onText)
            }
            fun turns(before: List<Msg>, words: String) = Prompt.turns(before, words, system = system, newPhoto = with ?: user.photo, photoFile = ::photoFile)
            var r = ask(turns(history, withNotes))
            if (r.code == ChatResult.TOO_LONG) r = ask(turns(emptyList(), withNotes))
            if (r.code == ChatResult.TOO_LONG && hits.isNotEmpty()) {
                user.sent = q + added; reply.sources = emptyList()
                r = ask(turns(emptyList(), q + added))
            }
            // Gemma's way of working failed in the middle: the same question once more, with the next one that works here
            while (r.code == ChatResult.FAILED && big == Models.GEMMA_LITE) {
                wayFailed("it stopped in an answer", photo = forPhoto)
                loadNow()
                written.clear(); firstAt = 0L
                if (model != ModelState.Ready || with != null && big != Models.GEMMA_LITE) break
                reply.model = big.short
                r = ask(turns(history, user.sent ?: q))
            }
            // the model has repeated the English words, as it did on a phone: it is asked once more
            if (held && r.code == ChatResult.DONE) {
                Log.i("AiHelper", "no Tamil in '$written': asked again")
                val first = written.toString(); val sentFirst = user.sent; val asFirst = r
                written.clear(); user.sent = q + Prompt.AGAIN_IN_TAMIL
                r = ask(turns(history, user.sent ?: q))
                if (!r.done) { written.clear(); written.append(first); user.sent = sentFirst; if (r.code != ChatResult.STOPPED) r = asFirst }
            }
            if (held && r.code == ChatResult.DONE) { firstAt = SystemClock.uptimeMillis(); onPiece?.invoke(written.toString()) }
            main.removeCallbacksAndMessages(null)
            // a short answer can end before its first sentence was judged
            if (unsure && instead == null && r.code == ChatResult.DONE && written.isNotBlank()) { instead = Claims.instead(written.toString(), q, ended = true); if (instead == null) { firstAt = SystemClock.uptimeMillis(); onPiece?.invoke(written.toString()) } }
            instead?.let {
                Log.i("AiHelper", "the model spoke for the app: put right")
                onPiece?.invoke(it); reply.text = it; reply.sent = it
                if (!testing) scope.launch { while (busy) delay(50); if (!callOn && model == ModelState.Ready) readAhead() }
                return it to true
            }
            if (r.done) reply.sent = written.toString()
            // the list's U-Boot symbols command has a place for the address: no number may stand there, and the answer says where to read it
            if (r.done) { val whole = written.toString(); val put = Relocation.put(whole, listed, q); if (put != whole) { if (put.endsWith(Relocation.NOTE)) onPiece?.invoke(Relocation.NOTE); written.clear(); written.append(put) } }
            // signs that models write for a printer are made readable
            if (r.done) { val whole = written.toString(); val shape = if (ofPhoto) shaped(whole) else MathText.plain(whole); if (shape != whole) { written.clear(); written.append(shape); reply.maths = true } }
            reply.text = written.toString().trim().ifEmpty {
                when (r.code) {
                    ChatResult.TOO_LONG -> "That question is too long for the model's memory. Try a shorter one."
                    ChatResult.FAILED, ChatResult.NO_MODEL -> if (with != null) "The photo couldn't be read on this phone just now." else "The model couldn't answer. Try again. If that happens again, close Thunai and open it once more."
                    else -> "(stopped)"
                }
            }
            // one or two words come at once from Gemma: that says nothing about its speed
            if (r.done && r.newTokens in 1..7 && big == Models.GEMMA_LITE) reply.stats = "first word %.1f s".format((firstAt - asked) / 1000f)
            else if (r.done && r.newTokens > 0) reply.stats = "first word %.1f s · %.1f words/s".format((firstAt - asked) / 1000f, r.tokensPerSecond * 0.75)
            // a source is named only when the answer came from it; what was sent is always shown
            if (web != null) reply.web = if (lookup is Lookup.News || WebAnswers.used(reply.text, web.text, q)) from(web) else "nothing that answers this. Sent: \u201c${web.sent}\u201d"
            return reply.text to (r.code == ChatResult.DONE)
        } finally {
            busy = false
            keepChat()
        }
    }

    // ---------- English: practice, and what was wrong in a sentence ----------

    /** What the practice talk of the open chat is about, for the screen. Empty while the topic is still open, null when none is on. */
    val practice: String? get() = Practice.of(messages)?.let { if (it == Practice.WHICH) "" else Practice.title(it) }

    /** The button in the side menu: a talk in a chat of its own. */
    fun startPractice() {
        if (busy || waiting != null || checking || testing) return
        if (messages.isNotEmpty()) newChat()
        send(Practice.NAME)
    }

    /** What the rules can answer about English by themselves. True when that was done, false when the model has to, and null when [q] is about something else. */
    private suspend fun english(q: String, aloud: Boolean): Boolean? {
        suspend fun begin(about: String?) {
            reply(q, if (about == null) Practice.whichTopic(aloud) else Practice.opener(about, (System.currentTimeMillis() / 1000).toInt()), aloud, practice = about ?: Practice.WHICH)
            // the model reads what the talk begins with while the first answer is being thought of
            if (about != null && !callOn && !testing) readAhead()
        }
        when (val w = Practice.wish(q, messages.toList()) ?: return null) {
            is Practice.Wish.Start -> begin(w.about)
            is Practice.Wish.About -> begin(w.about)
            Practice.Wish.Stop -> { val chat = messages.toList(); reply(q, Practice.summary(chat), aloud, practice = Practice.ENDED, says = Practice.summary(chat, aloud = true)); if (!callOn && !testing) readAhead() }
            is Practice.Wish.Talk -> return false
            is Practice.Wish.Check -> {
                val said = w.said; val known = w.stored
                val text = when {
                    said == null -> if (w.tamil) Practice.NOTHING_TAMIL else Practice.NOTHING
                    WhichTongue.isTamil(said) -> Practice.WAS_TAMIL
                    said.length > Practice.LONGEST -> Practice.TOO_LONG
                    known != null -> Practice.explain(said, known, w.tamil)
                    else -> return false
                }
                reply(q, text, aloud)
            }
        }
        return true
    }

    private fun practiceTurns(about: String, chat: List<Msg>, words: String = "") = Prompt.turns(Practice.history(chat), words, historyChars = PRACTICE_CHARS, system = Practice.system(about))

    /** One answer of the big model outside the usual way of an answer. When Google's engine fails in it, the next way that works here writes it, after [again]. */
    private suspend fun aside(turns: List<Turn>, max: Int, temp: Float, again: () -> Unit, onText: (String) -> Boolean): ChatResult {
        var r = withContext(Dispatchers.Default) { bigChat(turns, max, temp, onText) }
        while (r.code == ChatResult.FAILED && big == Models.GEMMA_LITE) {
            wayFailed("it stopped in an answer", photo = forPhoto); loadNow(); again()
            if (model != ModelState.Ready) break
            r = withContext(Dispatchers.Default) { bigChat(turns, max, temp, onText) }
        }
        return r
    }

    /** [said] in right English, the same words when nothing is wrong with them, or null when the model couldn't say. */
    private suspend fun inRightEnglish(said: String, /** What was asked before it. */ asked: String? = null): String? {
        val one = said.replace(Regex("\\s+"), " ").trim()
        val start = listOf("system" to Practice.CHECK)
        // the model reads the rules once, and the open chat doesn't have to be read again afterwards
        if (big != Models.GEMMA_LITE) withContext(Dispatchers.Default) { Llm.aside(big.slot); warm(big, start) }
        val line = StringBuilder(); var enough = false
        val r = aside(start.map { (role, words) -> Turn(role, words) } + Turn("user", one), 40 + one.length / 2, 0f, { line.clear(); enough = false }) { line.append(it); enough = '\n' in line.trimStart(); !enough }
        if (!r.done || r.code == ChatResult.STOPPED && !enough || line.isBlank()) return null
        return Check.settle(one, Check.withoutThe(Practice.corrected(line.trimStart().lineSequence().first(), one)), asked)
    }

    /** "What was wrong in what I just said?" and "Correct my English: ...": the model corrects, and the app says what changed and why. */
    private suspend fun checkEnglish(said: String, w: Practice.Wish.Check, history: List<Msg>, user: Msg, reply: Msg, asked: Long, onPiece: ((String) -> Unit)?): Pair<String, Boolean> {
        reply.model = big.short
        val right = inRightEnglish(said)
        // the model has read something else than the chat now: it reads that again before the next question comes
        if (!testing) scope.launch { while (busy) delay(50); if (!callOn && model == ModelState.Ready) readAhead() }
        if (right == null) { reply.text = "I couldn't check that just now. Please ask me again."; onPiece?.invoke(reply.text); return reply.text to true }
        // kept with the sentence, so that the next question about it needs no model
        (if (w.named) user else history.lastOrNull { it.role == "user" && (it.text == said || Practice.named(it.text) == said) })?.right = right
        reply.text = Practice.explain(said, right, w.tamil)
        onPiece?.invoke(reply.text)
        reply.stats = "first word %.1f s".format((SystemClock.uptimeMillis() - asked) / 1000f)
        return reply.text to true
    }

    /** The sentence in "Did you mean ...?", until the next message. */
    private var meant: String? = null

    /** The next message of a practice talk: first a line with the right sentence, only when something was wrong, then an answer with a question. */
    private suspend fun talk(about: String, history: List<Msg>, user: Msg, reply: Msg, asked: Long, inCall: Boolean, onPiece: ((String) -> Unit)?): Pair<String, Boolean> {
        reply.model = big.short
        val q = user.text; var firstAt = 0L
        fun first() { if (firstAt == 0L) firstAt = SystemClock.uptimeMillis() }
        val confirmed = meant?.takeIf { Practice.isYes(q) }; meant = null
        var line = ""
        if (confirmed != null) { user.sent = confirmed; user.right = q }
        else if (WhichTongue.isTamil(q)) { user.sent = q + Practice.IN_TAMIL; user.right = q }
        else if (q.length <= Practice.LONGEST) {
            val right = inRightEnglish(q, history.lastOrNull { it.role == "assistant" }?.text?.substringAfterLast("\n\n"))
            if (right != null && inCall && Check.misheard(q, right)) {
                // most likely other words than those that were said: they are no mistake
                meant = right
                reply.text = Practice.didYouMean(right); onPiece?.invoke(reply.text)
                return reply.text to true
            }
            user.right = right ?: q
            Practice.fixLine(q, user.right!!)?.let { line = it; first(); reply.text = it; onPiece?.invoke(it.replace("**", "") + "\n\n") }
        } else user.right = q
        val written = StringBuilder(); var shown = 0L
        fun text() = if (line.isEmpty()) written.toString().trim() else if (written.isBlank()) line else line + "\n\n" + written.toString().trim()
        val r = aside(practiceTurns(about, history, user.sent ?: q), MAX_TALK, TEMPERATURE, { written.clear() }) { piece ->
            first(); written.append(piece); onPiece?.invoke(piece)
            val now = SystemClock.uptimeMillis()
            if (now - shown > 80) { shown = now; val t = text(); main.post { reply.text = t } }
            true
        }
        main.removeCallbacksAndMessages(null)
        if (r.done && written.isNotBlank()) reply.sent = written.toString()
        reply.text = text().ifEmpty { if (r.code == ChatResult.STOPPED) "(stopped)" else "The model couldn't answer. Try again. If that happens again, close Thunai and open it once more." }
        if (firstAt > 0) reply.stats = "first word %.1f s".format((firstAt - asked) / 1000f)
        return reply.text to (r.code == ChatResult.DONE)
    }

    // ---------- maths ----------

    /** The model explains a maths problem in short steps. Each line shows once its sums were worked out again; at a wrong one the model gets the right result and goes on from there. Then the answer is looked for in a second way. */
    private suspend fun explain(q: String, reply: Msg, inCall: Boolean, asked: Long, before: List<Msg>?, onPiece: ((String) -> Unit)?): Pair<String, Boolean> {
        val tamil = Tutor.isTamil(q)
        reply.maths = true
        var firstAt = 0L; var tokens = 0; var ms = 0L
        val lines = MathLines(tamil) { line ->
            if (firstAt == 0L && line.isNotBlank()) firstAt = SystemClock.uptimeMillis()
            onPiece?.invoke(SpokenMaths.words(line, tamil) + "\n")
        }
        // "and if the rate is 10%?" speaks of the problem before
        val halted = halts
        if (big != Models.GEMMA_LITE) withContext(Dispatchers.Default) { warm(big, MathPrompt.start(tamil)) }
        if (halts != halted) { reply.text = "(stopped)"; return reply.text to false }
        val earlier = before?.takeIf { Tutor.goesOn(q) || Tutor.changes(q) }
        // a slow phone gets the shorter form, too
        val chat = MathPrompt.chat(q, inCall || big != Models.GEMMA_LITE, earlier?.let { it[0].text to it[1].text })
        suspend fun write(turns: List<Pair<String, String>>, max: Int, temp: Float = 0f, onText: (String) -> Boolean): ChatResult = withContext(Dispatchers.Default) {
            bigChat(turns.map { (role, words) -> Turn(role, words) }, max, temp = temp, onText = onText)
        }.also { tokens += it.newTokens; ms += it.writeMs }
        try {
            var turns = chat; var goes = 0; var r: ChatResult
            while (true) {
                var enough = false
                val wrong = wrongFirst; wrongFirst = null
                if (wrong != null) { enough = !lines.add(wrong); r = ChatResult(ChatResult.DONE, 0, 0, 0, 0, 0) } else r = write(turns, MAX_MATHS) { piece -> val more = lines.add(piece); enough = !more; val t = lines.text; main.post { reply.text = t }; more }
                if (r.code == ChatResult.FAILED && big == Models.GEMMA_LITE) { wayFailed("it stopped in an answer", photo = forPhoto); loadNow(); if (model != ModelState.Ready) break; lines.goOn(); reply.model = big.short; if (++goes > MAX_GOES) break; if (lines.written.isEmpty()) continue else break }
                if (r.code == ChatResult.STOPPED && !enough) { main.removeCallbacksAndMessages(null); reply.text = lines.text.ifEmpty { "(stopped)" }; return reply.text to false }
                lines.end()
                val s = lines.slip ?: break
                Log.i("AiHelper", "maths: '${s.sum}' put right to ${s.right}")
                if (++goes > MAX_GOES) break
                turns = MathPrompt.goOn(chat, lines, s); lines.goOn()
            }
            main.removeCallbacksAndMessages(null)
            if (!r.done && lines.text.isEmpty()) { reply.text = if (r.code == ChatResult.TOO_LONG) "That question is too long for the model's memory. Try a shorter one." else "The model couldn't answer. Try again. If that happens again, close Thunai and open it once more."; return reply.text to false }
            val answer = MathCheck.answer(lines.text)
            reply.text = lines.text + if (answer != null) "\n" + MathPrompt.checking(tamil) else ""
            val written = StringBuilder()
            val second = if (answer == null) null else write(MathPrompt.inSigns((earlier?.let { it[0].text + "\n" } ?: "") + q), MAX_SIGNS) { written.append(it); true }.takeIf { it.code != ChatResult.STOPPED }?.let { MathCheck.setup(written.toString()) }
            var shown = lines.text; var note = MathPrompt.note(tamil, answer, second, lines)
            // two answers: on a fast phone the model tries it once more, and an explanation that agrees with the second way takes the place of the first
            if (answer != null && second != null && MathCheck.agree(answer, second) == false && SystemClock.uptimeMillis() - asked < TIME_FOR_MORE_MS) {
                reply.text = shown + "\n" + MathPrompt.onceMore(tamil)
                val more = MathLines(tamil) {}
                val done = write(chat, MAX_MATHS, temp = 0.7f) { more.add(it) }; more.end()
                val now = MathCheck.answer(more.text)
                if (done.code == ChatResult.DONE && more.slip == null && now != null && MathCheck.agree(now, second) == true) { shown = more.text; note = MathPrompt.corrected(tamil, now) }
                else if (now != null && MathCheck.sameAnswer(answer, now)) note = MathPrompt.likely(tamil, second.shown)
                Log.i("AiHelper", "maths: once more gives '$now'")
            }
            Log.i("AiHelper", "maths: second way '${written.toString().replace("\n", " / ")}' gives ${second?.answers}, answer '$answer', ${lines.fixed} put right")
            reply.text = shown + "\n" + note
            if (!inCall || note != MathPrompt.checked(tamil) && note != MathPrompt.twice(tamil)) onPiece?.invoke(note)
            if (firstAt > 0) reply.stats = "first word %.1f s".format((firstAt - asked) / 1000f) + (if (ms > 0) " · %.1f words/s".format(tokens * 750f / ms) else "") + " · %.0f s in all".format((SystemClock.uptimeMillis() - asked) / 1000f)
            return reply.text to true
        } finally {
            // the model has read something else than the chat now: it reads that again before the next question comes
            if (!testing) scope.launch { while (busy) delay(50); if (!callOn && model == ModelState.Ready) readAhead() }
        }
    }

    /** An explanation that came in one piece, as from a photo, in the shape of the others, with its sums worked out again. */
    private fun shaped(whole: String): String {
        val lines = MathLines(Tutor.isTamil(whole)) {}
        for (l in whole.lines()) { lines.add(l + "\n"); if (lines.slip != null) lines.goOn() }
        return lines.text + if (lines.fixed > 0) "\n" + MathPrompt.unchecked(Tutor.isTamil(whole)) else ""
    }

    /** For the tests on a phone: taken for the model's first answer to the next question, to see what is made of a wrong one. */
    internal var wrongFirst: String? = null

    // ---------- the self-test ----------

    val selfTest = SelfTest(File(app.filesDir, "self-test"))
    /** True while it asks its questions, through the same code as the chat. The open chat waits meanwhile, and nothing is saved in it. */
    var testing by mutableStateOf(false); private set
    private var testJob: Job? = null
    val canSelfTest get() = model == ModelState.Ready && !busy && !testing && waiting == null && !checking && !listening && !transcribing && !callOn

    fun startSelfTest() {
        if (!canSelfTest) return
        stopSpeaking(); testing = true; testKeeper.notes.clear()
        testJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            opening?.join(); aheadJob?.cancel()
            val before = messages.toList()
            messages.clear()
            var problem = "stopped"
            try {
                // the open chat may have a photo, which keeps Gemma: the questions go to the model that answers without one
                rightModelFor(withPhoto = false)
                if (!agentRead) { readForAgent(); measureJob?.join() }
                selfTest.run(big.name, voices = Tongue.entries.filter(phoneVoice::has), ask = ::testOne)
                problem = ""
            } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AiHelper", "self-test", e); problem = "stopped: ${e.message}" } finally {
                withContext(NonCancellable) {
                    while (busy) delay(20)
                    messages.clear(); messages.addAll(before)
                    whichApp = null; whichTown = false
                    selfTest.end(problem)
                    leaveTamil(0)
                    testKeeper.notes.clear()
                    testing = false
                    readAhead()
                }
            }
        }
    }

    fun stopSelfTest() { if (testing) { testJob?.cancel(); halt() } }

    /** What the app's own rules answer to [said], or null when they leave it to the model. For the tests: nothing is done on the phone, and the calendar, lists and contacts are made up. */
    internal suspend fun ownAnswer(said: String, newChat: Boolean, forget: Boolean = newChat): String? = withContext(Dispatchers.Main) {
        testing = true
        try {
            if (newChat) messages.clear()
            if (forget) testKeeper.notes.clear()
            val had = messages.size
            if (begin(said, aloud = false) { act(it, aloud = false) } == null) messages.drop(had).filter { it.role == "assistant" }.joinToString("\n") { it.text }
            else { messages += Msg("user", said); messages += Msg("assistant", "\u2026"); null }
        } finally { testing = false }
    }

    /** For the tests on a phone: one question by itself. */
    internal suspend fun testOneNow(t: SelfTest.Question): SelfTest.Answer = withContext(Dispatchers.Main) { testing = true; try { testOne(t) } finally { testing = false } }

    /** One question of the self-test, and all that is worth knowing about its answer. */
    private suspend fun testOne(t: SelfTest.Question): SelfTest.Answer {
        if (t.newChat) messages.clear()
        if (model != ModelState.Ready) return SelfTest.Answer("", error = "The model wasn't loaded")
        if (t.hears) return testHearing(t)
        val began = SystemClock.elapsedRealtime()
        val first = java.util.concurrent.atomic.AtomicLong(0); val last = java.util.concurrent.atomic.AtomicLong(0)
        val feed = SpeechFeed(); val said = mutableListOf<String>()
        var late = false
        val watch = scope.launch { delay(SelfTest.LONGEST_MS); late = true; halt() }
        try {
            val left = begin(t.ask, aloud = false) { if (t.tamil) actInTamil(it, aloud = false) else act(it, aloud = false) }
            if (left == null || agent(left, aloud = false) || unseen(left, aloud = false)) said += SpokenText.sentences(messages.last().let { if (it.maths) SpokenMaths.words(it.text) else it.text })
            else {
                val (_, ok) = answer(left, tamil = t.tamil) { piece -> val n = SystemClock.elapsedRealtime(); first.compareAndSet(0, n); last.set(n); said += feed.feed(piece) }
                if (ok) said += feed.finish()
            }
        } finally { watch.cancel() }
        val a = messages.last(); val end = SystemClock.elapsedRealtime()
        val writing = last.get() - first.get(); val words = a.text.split(Regex("\\s+")).count { it.isNotEmpty() }
        // the voice makes the sound of each sentence without playing it, so that a sentence it can't say shows here
        val voiceProblem = said.firstNotNullOfOrNull { s -> phoneVoice.toFile(s, File(app.cacheDir, "self-test.wav"))?.let { "$it: \u201c$s\u201d" } }
        return SelfTest.Answer(
            a.text, a.model.ifEmpty { "no model" }, a.web, ((if (first.get() > 0) first.get() else end) - began) / 1000.0,
            if (writing > 300 && words > 2) (words - 1) * 1000.0 / writing else null, said.toList(),
            listOfNotNull(if (late) "No full answer in ${SelfTest.LONGEST_MS / 1000} seconds" else null, if (a.text.startsWith("The model couldn't answer") || a.text.startsWith("That question is too long")) a.text else null, voiceProblem).joinToString("; "),
            commands = a.commands, whole = (end - began) / 1000.0,
        )
    }

    /** The phone's voice says the sentence into a file, and the app listens to that, as in the live chat. So the microphone and the room aren't tested. */
    private suspend fun testHearing(t: SelfTest.Question): SelfTest.Answer {
        val l = listener
        val missing = when {
            l == null || !l.live -> "Speech to text isn't on this phone"
            !tamilReady -> "Tamil for the live chat isn't on this phone"
            !phoneVoice.has(Tongue.of(t.ask) ?: Tongue.English) -> "The ${(Tongue.of(t.ask) ?: Tongue.English).title} voice isn't on this phone"
            else -> null
        }
        if (missing != null || l == null) return SelfTest.Answer("", skipped = missing.orEmpty())
        val file = File(app.cacheDir, "self-test.wav")
        phoneVoice.toFile(t.ask, file)?.let { return SelfTest.Answer("", error = it) }
        loadTamil()
        val tamil = tamilEars?.await()
        try {
            if (tamil == null) return SelfTest.Answer("", skipped = tamilProblem ?: "Tamil couldn't be loaded")
            return withContext(Dispatchers.Default) {
                val sound = Recording.read(file)
                val began = SystemClock.elapsedRealtime()
                val heard = TwoTongues({ Speaks.Auto }, tongueRule, l::transcribe) { tamil::transcribe }.hear(sound, pause = true).orEmpty()
                SelfTest.Answer(heard, if (WhichTongue.isTamil(heard)) "Tamil speech to text" else "English speech to text", firstWord = (SystemClock.elapsedRealtime() - began) / 1000.0, note = "%.1f seconds of speech. Tamil was loaded $tamilHow".format(sound.size / 16000f))
            }
        } finally { leaveTamil() }
    }

    // ---------- live voice chat ----------

    enum class CallPhase { Listening, Hearing, Thinking, Speaking }

    var callOn by mutableStateOf(false); private set
    var callPhase by mutableStateOf(CallPhase.Listening); private set
    /** What was last heard, and the answer as it is being said. */
    var callHeard by mutableStateOf(""); private set
    var callReply by mutableStateOf(""); private set
    private var callJob: Job? = null
    /** True while the live chat doesn't listen, because another app plays sound that it would take for a question. */
    var callWaits by mutableStateOf(false); private set
    /** When something was last said, or the live chat was last on the screen. */
    private var callUsedAt = 0L

    /** Whether the bubble may float over other apps. */
    var bubbleAllowed by mutableStateOf(Bubble.allowed(app)); private set
    /** Whether the live chat offers the bubble while it isn't allowed. */
    var offersBubble by mutableStateOf(!store.bubbleTurnedDown); private set
    fun offerBubble(yes: Boolean) { offersBubble = yes; store.bubbleTurnedDown = !yes }
    /** True once Android's page for it was opened. */
    var askedForBubble by mutableStateOf(false)

    /** A hands-free conversation: it listens, answers aloud while it writes, then listens again, until [endCall]. */
    fun startCall() { if (listener != null && model == ModelState.Ready) beginCall() }

    /** With [early], for the assistant button, it can begin while the models and speech to text are still being loaded: that has the words said meanwhile. */
    private fun beginCall(early: Sound? = null) {
        if (callOn || busy) { early?.stop(); return }
        stopSpeaking()
        firstSound = early
        callOn = true; callPhase = CallPhase.Listening; callHeard = ""; callReply = ""; heardBy = null
        google.look()
        silences = 0
        if (speaks != Speaks.English && !wouldHearOnline()) loadTamil()
        callUsedAt = SystemClock.elapsedRealtime()
        if (!locked) TalkService.start(app)
        callJob = scope.launch {
            try {
                while (callOn) {
                    // Google's app needs nothing of Thunai's own speech to text
                    if (listener == null && !wouldHearOnline()) { if (voice != VoiceState.Loading && voice != VoiceState.Ready) return@launch; delay(30); continue }
                    callTurn()
                }
            } finally {
                callOn = false; callWaits = false; listening = false; micLevel = 0f; hearsOnline = false; sayAgain = false; silences = 0
                firstSound?.stop(); firstSound = null; forUnlocked = null
                if (locked) { locked = false; beforeLock?.let(::openChat); lockedOver?.invoke() }
                TalkService.stop()
                leaveTamil()
            }
        }
    }

    // ---------- called with the phone's assistant button, see Assistant.kt ----------

    val assistant by lazy { Assistant(app, this) }
    /** True while the live chat runs over the lock screen, where anyone can speak to it: it then has no earlier chat and no notes, and does nothing on the phone. */
    var locked by mutableStateOf(false); private set
    /** What was asked there and has to wait until the phone is unlocked. */
    var forUnlocked by mutableStateOf<String?>(null); private set
    /** Closes the screen over the lock screen when the live chat there has ended. Set by that screen while it is there. */
    var lockedOver: (() -> Unit)? = null
    /** The chat that was open before the one over the lock screen. */
    private var beforeLock: String? = null
    /** Sound that has been recorded since the button was held. The first words are read from it. */
    private var firstSound: Sound? = null
    private var talkJob: Job? = null

    /** Begins the live chat at once, whatever the app was doing. */
    fun talk(overLock: Boolean, early: Sound?) {
        // it is on already: whoever holds the button again wants to say something
        if (callOn && overLock == locked) { early?.stop(); if (callPhase != CallPhase.Listening) interrupt(); return }
        val old = talkJob; old?.cancel()
        // begun at once, so that the recording is always ended
        talkJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                old?.join()
                if (callOn) endCall() else if (busy || checking || waiting != null || listening || transcribing || speaking) { stop(); if (checking) answerJob?.cancel() }
                callJob?.join(); opening?.join()
                while (busy || checking || listening || transcribing) delay(30)
            } catch (e: CancellationException) { early?.stop(); throw e }
            if (overLock) { beforeLock = chatId; newChat() }
            locked = overLock
            beginCall(early)
        }
    }

    /** The phone was unlocked: a live chat from the lock screen goes on as any other, with what had to wait. */
    fun unlocked() { if (!locked) return; locked = false; beforeLock = null; if (callOn) TalkService.start(app) }
    /** It stays locked. */
    fun notUnlocked() { forUnlocked = null }
    /** The screen over the lock screen is gone. */
    fun leftLocked() { talkJob?.cancel(); if (locked) endCall() }

    /** Over the lock screen, instead of [act]. Everything that isn't surely harmless waits. */
    private suspend fun actLocked(q: String, tamil: Boolean): Boolean {
        // a practice talk only talks, and nothing in it opens or tells anything
        english(q, aloud = true)?.let { return it }
        if (WebQuestion.isWriting(q) || Prompt.wantsTamil(q)) return false
        // "my phone's processor" is on its box
        if (aboutProcessor(q, aloud = true)) return true
        // so is how full the battery is on the lock screen
        if (aboutPhone(q, aloud = true)) return true
        Readings.of(q)?.let { reply(q, it.text, aloud = true, maths = true, says = it.aloud); return true }
        if (tables(q, aloud = true)) return true
        Sums.direct(q)?.let { reply(q, it, aloud = true); return true }
        val now = withContext(Dispatchers.IO) { phone.now() }
        if (tamil) TamilTalk.clock(q, now)?.let { reply(q, it, aloud = true); return true }
        val opens = AppNames.request(q)?.let { r -> r.sure || withContext(Dispatchers.IO) { AppNames.find(r.name, apps.all()) } != AppNames.Found.None } == true
        // "Do I have a meeting tomorrow?" is about the owner's calendar
        if (opens || Locked.needsUnlocking(q) || CalendarTalk.asks(q, now) != null || Jobs.waits(q, now, daily.lists.names())) {
            reply(q, if (tamil) "அதற்கு முதலில் போனைத் திறக்கவும்." else "Unlock the phone for that.", aloud = true)
            if (callOn && locked) forUnlocked = q
            return true
        }
        (DailySums.step(q, now) as? DailySums.Step.Say)?.let { reply(q, it.text, aloud = true); return true }
        if (PhoneFacts.asks(q)) { reply(q, PhoneFacts.answer(q, now), aloud = true); return true }
        return false
    }

    /** The first question can come before the models. False when they don't come. */
    private suspend fun modelsCame(q: String): Boolean {
        while (callOn && model == ModelState.Loading) delay(50)
        if (callOn && model != ModelState.Ready) { reply(q, "I can't answer now, because the model couldn't be loaded.", aloud = true); callOn = false }
        return callOn
    }

    private suspend fun callTurn() {
        callPhase = CallPhase.Listening
        // Android asks for the code
        if (forUnlocked != null && locked) { delay(100); return }
        val heard = forUnlocked?.also { forUnlocked = null } ?: hearTurn() ?: return
        callHeard = heard; callReply = ""
        callPhase = CallPhase.Thinking
        callUsedAt = SystemClock.elapsedRealtime()
        askedAt = SystemClock.elapsedRealtime()
        val tamil = tamilReady && (speaks == Speaks.Tamil || WhichTongue.isTamil(heard))
        val clean = if (locked) goesOn(heard).takeIf { !actLocked(it, tamil) } else begin(heard, aloud = true) { if (tamil) actInTamil(it, aloud = true) else act(it, aloud = true) }?.takeIf { !agent(it, aloud = true) && !unseen(it, aloud = true) }
        if (clean == null) { callUsedAt = SystemClock.elapsedRealtime(); return }
        if (!modelsCame(clean)) return
        val sb = StringBuilder()
        answerAloud(
            clean, inCall = true, tamil = tamil,
            onPiece = { piece -> sb.append(piece); val t = sb.toString(); main.post { callReply = t } },
            onFirst = { scope.launch { if (callOn && callPhase == CallPhase.Thinking) callPhase = CallPhase.Speaking } },
        )
        callUsedAt = SystemClock.elapsedRealtime()
    }

    /** The next words, or null when there were none. */
    private suspend fun hearTurn(): String? {
        if (onScreen && !locked) callUsedAt = SystemClock.elapsedRealtime()
        // forgotten behind another app: it doesn't listen for the rest of the day. Over the lock screen the button may have been held in a pocket
        else if (SystemClock.elapsedRealtime() - callUsedAt > if (locked) POCKET_MS else FORGOTTEN_MS) { callOn = false; return null }
        callWaits = othersAreHeard()
        if (callWaits) { delay(500); return null }
        // a video that begins meanwhile isn't a question. The short sound with which Google's app begins to listen isn't one either
        val watch = scope.launch { while (true) { if (othersAreHeard()) { delay(500); if (othersAreHeard()) break }; delay(500) }; callWaits = true; hearing?.stop() }
        val clean = try { hear(if (tamilReady) speaks else Speaks.English, 30, onEnd = { if (callOn) callPhase = CallPhase.Hearing }) { callHeard = it; callReply = ""; heardBy = null } } finally { watch.cancel() }
        if (!callOn || callWaits) return null
        if (clean.isEmpty()) { silences++; delay(100); return null }
        silences = 0
        return clean
    }

    /** Thunai's own speech to text for the live chat, which tells Tamil from English. */
    private fun ownEars(l: Listener, speaks: () -> Speaks): Ears {
        val both = TwoTongues(speaks, tongueRule, l::transcribe) { wait -> tamilEars?.let { if (wait || it.isCompleted) it.await()?.let { t -> t::transcribe } else null } }
        return object : Ears by l { override suspend fun hear(sound: FloatArray, pause: Boolean, left: Boolean): String? = if (l.live) both.hear(sound, pause, left) else l.hear(sound, pause, left) }
    }

    /**
     * Only behind another app: with Thunai on the screen it listens in any case. Thunai's own voice plays on the media volume like a video, so for a
     * moment after it spoke, the sound still playing is its own.
     */
    private fun othersAreHeard() = !onScreen && SystemClock.elapsedRealtime() - phoneVoice.quietAt > OWN_VOICE_MS && phone.othersAreHeard()

    // ---------- Tamil in the live chat ----------

    var speaks by mutableStateOf(Speaks.of(store.speaks)); private set
    /** The button in the live chat: Auto, Tamil, English. It counts from the next words on. */
    fun nextSpeaks() {
        speaks = speaks.next; store.speaks = speaks.id; silences = 0
        // Google's app is told the language before it listens, so it begins again
        if (callOn && hearsOnline) { if (callPhase == CallPhase.Listening) hearing?.stop() }
        else if (callOn) {
            // from Tamil to English: Google's hears it, so Thunai's own stops waiting for the words
            if (callPhase == CallPhase.Listening && wouldHearOnline()) (hearing as? Hearing)?.drop() else if (speaks != Speaks.English) loadTamil()
        }
    }

    private val tongueRule by lazy { app.assets.open("tongue.tsv").bufferedReader().let(::TongueRule) }
    private val tamilDir get() = File(voiceDir, TamilFiles.KEY).apply { mkdirs() }
    /** Whether its files are on the phone. */
    var tamilReady by mutableStateOf(false); private set
    /** How its download stands, or null. */
    val tamilDownload get() = downloads[TamilFiles.KEY]
    /** Why it isn't there, in words for the screen. */
    var tamilProblem by mutableStateOf<String?>(null); private set
    /** The model, or null after it couldn't be loaded. */
    private var tamilEars: Deferred<TamilListener?>? = null
    private var tamilLeaves: Job? = null
    /** How it was last loaded, for the self-test's report. */
    private var tamilHow = ""

    /** Loads the Tamil model for the live chat. What is said meanwhile isn't lost: it waits. */
    private fun loadTamil() {
        tamilLeaves?.cancel()
        if (!tamilReady || tamilEars != null) return
        tamilProblem = null
        val available = phone.memory().availMem; val free = "${available / 1_000_000} MB"
        Log.i("AiHelper", "Tamil: $free free")
        tamilHow = "with $free of memory free"
        if (available < TamilListener.NEEDS) { tamilProblem = "There isn't enough free memory for Tamil just now: Android has $free left. Close other apps and start the live chat again. English works."; return }
        val dir = tamilDir
        tamilEars = scope.async(Dispatchers.Default) {
            val began = SystemClock.elapsedRealtime()
            try { TamilListener(dir, cores.count).also { Log.i("AiHelper", "Tamil loaded in ${SystemClock.elapsedRealtime() - began} ms") } } catch (e: Throwable) {
                Log.w("AiHelper", "Tamil", e); main.post { tamilProblem = "Tamil couldn't be started: ${e.message ?: "unknown reason"}" }; null
            }
        }
    }

    /** Gives its memory back a little after the live chat, in case that is begun again. */
    private fun leaveTamil(afterMs: Long = 90_000) {
        tamilLeaves?.cancel()
        tamilLeaves = scope.launch {
            delay(afterMs)
            val ears = tamilEars ?: return@launch
            if (callOn) return@launch
            while (hearing != null) delay(50)
            tamilEars = null
            withContext(Dispatchers.Default + NonCancellable) { ears.await()?.release() }
        }
    }

    /** Downloads the Tamil model, or goes on with that. */
    fun downloadTamil() {
        if (tamilReady || splits[TamilFiles.KEY] != null) return
        tamilProblem = null
        val dir = tamilDir
        downloads[TamilFiles.KEY] = Fetching(0, TamilFiles.bytes, false, null, false)
        splits[TamilFiles.KEY] = scope.launch {
            try {
                for (name in TamilFiles.missing(dir)) {
                    val before = TamilFiles.files.filter { (n, size) -> n != name && File(dir, n).length() == size }.values.sum()
                    val part = File(dir, "$name.split")
                    SplitDownload(TamilFiles.url(name), part, 8, fetcher::awaitNetwork) { p ->
                        main.post { if (splits[TamilFiles.KEY]?.isActive == true) downloads[TamilFiles.KEY] = Fetching(before + p.done, TamilFiles.bytes, false, null, p.waiting && p.speed == 0L, p.speed, checking = p.checking) }
                    }.run()
                    if (part.length() != TamilFiles.files[name] || !withContext(Dispatchers.IO) { part.renameTo(File(dir, name)) }) { SplitDownload.delete(part); throw IOException("$name came incomplete") }
                }
                tamilReady = TamilFiles.ready(dir)
                if (callOn && speaks != Speaks.English && !hearsOnline) loadTamil()
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Log.w("AiHelper", "Tamil download", e)
                tamilProblem = (e as? DownloadStopped)?.message ?: "The download stopped (${e.message}). Try again."
            } finally { downloads.remove(TamilFiles.KEY); splits.remove(TamilFiles.KEY) }
        }
        keepDownloading()
    }

    /** Ends the download, or frees the space of the model. */
    fun deleteTamil() {
        val job = splits.remove(TamilFiles.KEY); downloads.remove(TamilFiles.KEY)
        tamilReady = false; tamilProblem = null
        leaveTamil(0)
        scope.launch(Dispatchers.IO) { job?.cancel(); job?.join(); if (!tamilReady) tamilDir.deleteRecursively() }
    }

    /** Stops the answer that is being said, and listens again. */
    fun interrupt() { halt(); quiet(); hearing?.stop() }

    fun endCall() {
        callOn = false
        TalkService.stop()
        halt(); quiet(); hearing?.stop()
        callJob?.cancel()
        speaking = false
    }

    fun stop() { if (waiting != null) answerJob?.cancel(); halt(); stopSpeaking(); hearing?.stop() }

    /** The chat that is being read from its file. A question waits for that, or its answer would be saved over the earlier messages. */
    private var opening: Job? = null

    fun newChat() {
        if (busy) return
        stopSpeaking()
        val id = chatId; val old = messages.toList()
        scope.launch { withContext(Dispatchers.IO) { chats.save(id, old) }; chatsChanged++ }
        chatId = chats.newId()
        messages.clear()
        readAhead()
    }

    /** Thunai was opened anew, after its screen had been closed: what was said before is in the list of chats. */
    fun opened() { if (messages.isNotEmpty() && !atWork()) newChat() }
    private fun atWork() = testing || busy || checking || waiting != null || listening || transcribing || callOn || photo != null

    private val away = Away()
    /** True while a screen that Thunai opened itself is in front, to pick a photo or a file: coming back from it is no new start. */
    fun errand() = away.errand()

    fun openChat(id: String) {
        if (busy) return
        stopSpeaking()
        val before = chatId; val old = messages.toList()
        chatId = id
        messages.clear()
        opening = scope.launch {
            val l = withContext(Dispatchers.IO) { chats.save(before, old); chats.load(id) }
            if (chatId == id) { messages.addAll(0, l); readAhead() }
            chatsChanged++
        }
    }

    fun deleteChat(id: String) {
        if (id == chatId) {
            // an answer that is still being written goes with its chat
            if (busy || checking || waiting != null) { if (checking) answerJob?.cancel(); stop() }
            chatId = chats.newId(); messages.clear()
        }
        photos.delete(chats.load(id).mapNotNull { it.photo })
        chats.delete(id)
        chatsChanged++
    }

    // ---------- what the user asked to remember ----------

    /** Their own words, with the days worked out. Shown, changed and deleted under Notes. */
    val remembered = Remembered(File(app.filesDir, "remembered.json"))
    private val keeper = NoteKeeper(remembered)
    /** The self-test's notes are made up, and only in memory: it never sees the user's own, and leaves none. */
    private val testKeeper = NoteKeeper(Remembered(null))
    private val keeps get() = if (testing) testKeeper else keeper
    /** Only the day counts for notes, and asking the phone for more would take longer. */
    private fun day() = com.bspblueprint.aihelper.phone.PhoneNow(System.currentTimeMillis(), java.util.TimeZone.getDefault(), false)

    /** "Remember that my exam is on Feb 2", "What did I ask you to remember?" and "Forget my exam". */
    private suspend fun remember(q: String, aloud: Boolean): Boolean {
        val last = messages.lastOrNull()?.text
        val said = withContext(Dispatchers.IO) {
            // not logged with its cause: that could hold the words of a note
            try { keeps.act(q, day(), last, files = docs.isNotEmpty()) } catch (e: IOException) { NoteKeeper.Said("The phone didn't let me save that. Is its storage full?") }
        } ?: return false
        if (said.remind != null) return setClock(said.remind, aloud, said = q)
        reply(said.instead ?: q, said.text, aloud)
        return true
    }

    /** Answers from what the user asked to remember, in their own words and without a model. */
    private suspend fun recall(q: String, aloud: Boolean): Boolean {
        val said = withContext(Dispatchers.IO) { keeps.find(q, day()) } ?: return false
        reply(q, said.text, aloud); return true
    }

    /** "When is my exam?", and nobody told: a model would guess. An added file may still have it. */
    private suspend fun noSuchNote(q: String, aloud: Boolean): Boolean {
        val said = keeps.nothing(q, messages.map { it.text }) ?: return false
        if (store.useNotes && !testing && withContext(Dispatchers.IO) { runCatching { notes.search(q, 1) }.getOrDefault(emptyList()) }.isNotEmpty()) return false
        reply(q, said.text, aloud); return true
    }

    /** From the list on the screen. Null when it is done, or what is wrong with [text]. */
    fun keepNote(id: Long?, text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return "Write something first."
        if (NoteTalk.isSecret(t)) return "This looks like a password, a PIN, a card number or a code. Notes have no lock of their own, so they don't take it."
        if (t.length > NoteTalk.LONGEST) return "Please use up to ${NoteTalk.LONGEST} characters."
        return try { val now = System.currentTimeMillis(); val today = java.time.LocalDate.now(); if (id == null) remembered.add(t, now, today) else remembered.change(id, t, today); null } catch (e: IOException) { "The phone didn't let me save that. Is its storage full?" }
    }
    fun forgetNote(id: Long) { runCatching { remembered.delete(listOf(id)) } }

    // ---------- notes ----------

    fun addNotes(uris: List<Uri>) {
        if (uris.isEmpty() || noteWork != null) return
        noteProblem = null
        scope.launch {
            for (u in uris) {
                noteWork = "Opening the file"
                try {
                    withContext(Dispatchers.IO) { notes.add(u) { p -> main.post { noteWork = p } } }
                } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    Log.w("AiHelper", "note not added", e)
                    noteProblem = e.message ?: "The file couldn't be read."
                }
            }
            docs = withContext(Dispatchers.IO) { notes.docs() }
            noteWork = null
        }
    }

    fun deleteNote(id: Long) = scope.launch {
        withContext(Dispatchers.IO) { notes.delete(id) }
        docs = withContext(Dispatchers.IO) { notes.docs() }
    }

    // ---------- voice ----------

    private val voiceDir get() = fetcher.dir
    private fun dirOf(p: VoicePack) = File(voiceDir, p.key).apply { mkdirs() }
    private fun archiveOf(p: VoicePack) = File(voiceDir, p.archiveName)

    /** True once the whole pack is on the phone. Goes by the file, because Android can forget a download that has finished. */
    private fun isDownloaded(p: VoicePack, st: Fetching? = downloadOf(p)): Boolean =
        (st == null || (st.finished && st.failed == null)) && archiveOf(p).length() == p.bytes

    private fun downloadOf(p: VoicePack) = fetcher.state(store.downloadId(p.key))

    /** Starts the download of [p], unless it is on the phone or on its way. */
    private fun startDownload(p: VoicePack, wifiOnly: Boolean = false) {
        if (p.ready(dirOf(p)) || isDownloaded(p) || downloadOf(p)?.finished == false) return
        store.setDownloadId(p.key, fetcher.start(p.url, p.archiveName, p.title, wifiOnly))
    }

    /** Waits until [p] has arrived, and unpacks it. False if that didn't work, with the reason in what [show] gets. */
    private suspend fun fetch(p: VoicePack, show: (VoiceState) -> Unit): Boolean {
        while (true) {
            val st = downloadOf(p)
            if (isDownloaded(p, st)) break
            if (st == null || st.finished) {
                forgetDownload(p)
                show(VoiceState.Problem(st?.failed ?: if (st == null) "The voice download was cancelled." else "The voice download came incomplete. Try again."))
                return false
            }
            show(VoiceState.Downloading((st.done * 100 / p.bytes).toInt(), st.paused))
            delay(700)
        }
        show(VoiceState.Unpacking(0))
        val dir = dirOf(p)
        val short = p.missing(dir).sumOf { p.files.getValue(it) - File(dir, it).length() } + SPARE_SPACE - voiceDir.usableSpace
        if (short > 0) { show(VoiceState.Problem(noSpace(short))); return false }
        try {
            withContext(Dispatchers.IO) {
                var shown = 0L
                p.unpack(archiveOf(p), dir) { part ->
                    ensureActive()
                    val now = SystemClock.uptimeMillis()
                    if (now - shown > 200) { shown = now; scope.launch { if (!p.ready(dir)) show(VoiceState.Unpacking((part * 100).toInt())) } }
                }
            }
            forgetDownload(p)
            return true
        } catch (e: CancellationException) { throw e } catch (e: DamagedPack) {
            Log.w("AiHelper", "voice unpack ${p.key}", e)
            forgetDownload(p)
            show(VoiceState.Problem("The voice download was damaged. Tap Try again to download it again."))
        } catch (e: IOException) {
            Log.w("AiHelper", "voice unpack ${p.key}", e)
            show(VoiceState.Problem(if (voiceDir.usableSpace < SPARE_SPACE) noSpace(SPARE_SPACE) else "The voice files couldn't be saved (${e.message}). The download is kept: tap Try again."))
        }
        return false
    }

    private fun noSpace(bytes: Long) = "The phone is short of space. Free about ${bytes / 1_000_000 + 1} MB, then tap Try again. The download is kept."

    /** Removes the downloaded pack, and Android's record of it. */
    private fun forgetDownload(p: VoicePack) {
        fetcher.cancel(store.downloadId(p.key)); store.setDownloadId(p.key, -1)
        archiveOf(p).delete()
    }

    /** After the app was closed: goes on with the downloads or the unpacking where they were. */
    private fun resumeVoice() {
        VoiceFiles.parakeet.let { p -> if (p.ready(dirOf(p)) && archiveOf(p).exists()) forgetDownload(p) }
        deleteOldVoices()
        fun waiting(p: VoicePack) = !p.ready(dirOf(p)) && (store.downloadId(p.key) >= 0 || isDownloaded(p))
        val w = VoiceFiles.parakeet; val old = VoiceFiles.whisper
        // Whisper is from an older version. Parakeet, which is much faster, comes by itself over Wi-Fi; until then Whisper goes on working.
        if (old.ready(dirOf(old)) && !w.ready(dirOf(w)) && !waiting(w)) startDownload(w, wifiOnly = true)
        if (w.ready(dirOf(w)) || waiting(w)) watchListener()
    }

    /** Frees the space of the voices that earlier versions downloaded, and ends what is left of their downloads. */
    private fun deleteOldVoices() {
        scope.launch(Dispatchers.IO) {
            PhoneVoice.OLD_PACKS.forEach { key ->
                store.downloadId(key).takeIf { it >= 0 }?.let { fetcher.cancel(it); store.setDownloadId(key, -1) }
                File(voiceDir, key).takeIf { it.exists() }?.let { it.deleteRecursively(); Log.i("AiHelper", "old voice $key deleted") }
                File(voiceDir, "$key.tar.bz2").delete()
            }
        }
    }

    // ---------- speech to text ----------

    /** Downloads what is needed to speak to the app. */
    fun enableVoice() {
        if (voice != VoiceState.Off && voice !is VoiceState.Problem) return
        startDownload(VoiceFiles.parakeet)
        watchListener()
    }

    /** True while the older, slower speech to text still does the work. */
    var oldListener by mutableStateOf(false); private set
    /** How the download of the faster speech to text stands, while the older one works. */
    var newListener by mutableStateOf<VoiceState?>(null); private set

    private fun watchListener() {
        val p = VoiceFiles.parakeet; val old = VoiceFiles.whisper
        voiceJob?.cancel()
        // set at once, so that the download button doesn't come back while the app is still looking
        oldListener = !p.ready(dirOf(p)) && old.ready(dirOf(old))
        voice = if (p.ready(dirOf(p)) || oldListener) VoiceState.Loading else VoiceState.Downloading(0, false)
        voiceJob = scope.launch {
            if (oldListener) { startListener(old); newListener = VoiceState.Downloading(0, false) }
            if (!p.ready(dirOf(p)) && !fetch(p) { if (oldListener) newListener = it else voice = it }) return@launch
            // not in the middle of a question. A live chat without any speech to text waits for this one
            while (listener != null && (listening || transcribing || callOn)) delay(300)
            startListener(p)
            if (voice == VoiceState.Ready) { oldListener = false; newListener = null; withContext(Dispatchers.IO) { dirOf(old).deleteRecursively() } }
        }
    }

    private suspend fun startListener(p: VoicePack) {
        voice = VoiceState.Loading
        voice = try {
            val made = withContext(Dispatchers.Default) { Listener(dirOf(p), 2, app.assets) }
            val before = listener
            listener = made; before?.release()
            VoiceState.Ready
        } catch (e: CancellationException) { throw e } catch (e: Throwable) {
            Log.w("AiHelper", "listener load", e); VoiceState.Problem("Speech to text couldn't start: ${e.message ?: "unknown reason"}")
        }
    }

    /** Asks again for the faster speech to text, now also over mobile data. */
    fun getNewListener() {
        forgetDownload(VoiceFiles.parakeet)
        startDownload(VoiceFiles.parakeet)
        watchListener()
    }

    fun deleteListener() {
        hearing?.stop(); endCall()
        voiceJob?.cancel()
        val l = listener; listener = null
        voice = VoiceState.Off; oldListener = false; newListener = null
        forgetDownload(VoiceFiles.parakeet)
        scope.launch {
            while (hearing != null) delay(50)
            l?.release()
        }
        dirOf(VoiceFiles.whisper).deleteRecursively(); dirOf(VoiceFiles.parakeet).deleteRecursively()
    }

    // ---------- the voice that speaks ----------

    /** Android's own voice, for English and Tamil. */
    private val phoneVoice = PhoneVoice(app) { phone.network() != null }.apply { chosen = store.tamilVoice }
    /** The Tamil voices of the phone, and the name of the one that speaks. */
    var tamilVoices by mutableStateOf<List<TamilVoice>>(emptyList()); private set
    var tamilVoice by mutableStateOf<String?>(null); private set

    /** From now on [v] reads Tamil. It says a sentence at once, so that it is heard who that is. */
    fun chooseTamil(v: TamilVoice) {
        store.tamilVoice = v.name; phoneVoice.chosen = v.name; tamilVoice = v.name
        tryTamil(v)
    }

    /** Lets a Tamil voice speak without choosing it. */
    fun tryTamil(v: TamilVoice) {
        stopSpeaking(); speakerNote = null
        if (v.online && phone.network() == null) { speakerNote = "This voice needs the internet, and there is none now."; return }
        speakJob = scope.launch { sayAloud(PhoneVoice.sentences(TRY_TAMIL), with = v.name) }
    }
    /** The name of the voice once it can speak, or null while it starts or when the phone has none. */
    var speakingAs by mutableStateOf<String?>(null); private set
    /** Why nothing speaks. */
    var speakerNote by mutableStateOf<String?>(null); private set
    /** The languages it can read on this phone. Null while it is still looking. */
    var tongues by mutableStateOf<Set<Tongue>?>(null); private set
    val tamilMissing get() = tongues?.contains(Tongue.Tamil) == false
    /** True when there was Tamil to read and no voice for it: the chat then offers to get one. */
    var askForTamil by mutableStateOf(false); private set
    /** Seconds from the last question to the first word that was said. */
    var spokeAfter by mutableStateOf<Float?>(null); private set
    private var askedAt = 0L
    private var speakerJob: Job? = null

    private fun startVoice() {
        speakerJob?.cancel()
        speakerJob = scope.launch {
            val can = phoneVoice.look()
            tongues = Tongue.entries.filter(phoneVoice::has).toSet()
            tamilVoices = TamilVoices.sorted(phoneVoice.tamil); tamilVoice = TamilVoices.inUse(tamilVoices, store.tamilVoice)?.name
            speakingAs = if (can) "Phone's own voice" else null
            speakerNote = if (can) null else NO_PHONE_VOICE
            if (!tamilMissing) askForTamil = false
        }
    }

    /** Opens Android's screen for downloading voices. When Thunai comes back to the screen, it looks again. */
    fun getVoices() {
        askForTamil = false; lookAgain = true
        if (!phoneVoice.openDownloads()) speakerNote = "This phone doesn't show its voices. Look for text-to-speech in the phone's settings."
    }
    private var voicesOpened = false
    /** True after Android's voice screen was opened: there may be other voices now. */
    private var lookAgain = false

    /** Counts what is said aloud, so that an answer that was stopped can't switch off the sign for the next one. */
    private var sayings = 0

    /** Says sentences as they come. With [answers], they are the answer to the last question, and how long it took is shown with it. */
    private suspend fun sayAloud(sentences: ReceiveChannel<String>, answers: Boolean = false, with: String? = null, onPhone: Boolean = false, onFirst: () -> Unit = {}) {
        val me = ++sayings; val from = if (answers) askedAt else SystemClock.elapsedRealtime()
        val first: () -> Unit = {
            val after = (SystemClock.elapsedRealtime() - from) / 1000f
            scope.launch {
                if (me != sayings) return@launch
                speaking = true; spokeAfter = after
                if (answers) messages.lastOrNull()?.takeIf { it.role == "assistant" }?.voice = "voice after %.1f s".format(after)
            }
            onFirst()
        }
        var tamil = false
        try { phoneVoice.sayStream(sentences, first, with, onPhone) { tamil = true } } catch (e: VoiceFailed) {
            Log.w("AiHelper", "voice", e); speakerNote = if (tongues.isNullOrEmpty()) NO_PHONE_VOICE else e.message
            for (s in sentences) Unit // nobody can say them
        } finally { if (me == sayings) speaking = false }
        if (tamil) {
            askForTamil = true
            // once by itself, and not in the middle of a live chat
            if (!voicesOpened && onScreen && !callOn) { voicesOpened = true; phoneVoice.openDownloads() }
        }
    }

    fun speak(text: String, maths: Boolean = false) {
        stopSpeaking()
        val mine = messages.any { Daily.isPrivate(it.sent) && it.text == text }
        speakJob = scope.launch { sayAloud(PhoneVoice.sentences(if (maths) SpokenMaths.words(text) else text), onPhone = mine) }
    }

    private fun quiet() { phoneVoice.stop() }

    fun stopSpeaking() { quiet(); speakJob?.cancel(); speaking = false }

    /** Records a question, turns it into text and asks it. Needs the microphone permission first. */
    fun listen() {
        if (listener == null || busy || listening || transcribing) return
        stopSpeaking()
        scope.launch {
            val text = hear(null, 60, onEnd = { transcribing = true }) { hearingText = it }
            // not when the assistant button ended it
            if (text.isNotEmpty() && talkJob?.isActive != true) send(text, spoken = true)
        }
    }

    // ---------- Google's speech to text ----------

    val google = GoogleSpeech(app)
    /** Whether it may hear, where this phone has one that suits. Thunai's own hears whenever that one can't. */
    var useGoogle by mutableStateOf(store.useGoogle); private set
    fun chooseGoogle(yes: Boolean) { useGoogle = yes; store.useGoogle = yes; google.tryAgain(); if (yes) google.look() }

    /** True while Google's app listens, which sends the voice to Google. In a live chat it stays so between two questions. */
    var hearsOnline by mutableStateOf(false); private set
    /** Who heard the last words of the live chat, and why it wasn't Google where it wasn't. Stays with the words on the screen until new ones come. */
    var heardBy by mutableStateOf<String?>(null); private set
    private fun heard(byGoogle: Boolean, words: String, failed: Int?) {
        val why = failed?.let(GoogleSpeech::why) ?: google.failure.takeIf { google.rests }
        heardBy = WhoHeard.say(google.way, useGoogle, byGoogle, tamilPicked || WhichTongue.isTamil(words), google.refused, why, phone.network() != null, silences >= MAX_SILENCES)
    }
    /** The internet broke off before the words had come. */
    var sayAgain by mutableStateOf(false); private set
    /** How often in a row nothing was said to Google's app. Each time it stops listening after some seconds, and most versions make a sound when they begin again. */
    private var silences = 0
    /** Tamil is picked in the live chat and can be heard: Thunai's own hears it, never Google's. */
    private val tamilPicked get() = tamilReady && speaks == Speaks.Tamil
    /** Whether Google's app can hear English now: only on a phone without an engine of its own, when there is internet. */
    private val online get() = useGoogle && google.way == GoogleWay.Online && !google.rests && silences < MAX_SILENCES && phone.network() != null
    /** Whether the next words of the live chat go to Google. */
    fun wouldHearOnline() = online && !tamilPicked

    /** Whether the voice goes to Google when there is internet. */
    val sendsVoice get() = useGoogle && google.way == GoogleWay.Online

    /** The names of the apps, for the engine on the phone, so that it knows "Claude" from "cloud". They are looked up again for each question, for the next one. */
    private var appNames = emptyList<String>()
    private fun lookUpApps() { scope.launch { appNames = withContext(Dispatchers.IO) { runCatching { apps.all().map { it.label }.distinct().take(MAX_HINTS) }.getOrDefault(emptyList()) } } }

    /** What was most likely meant. Contacts never leave the phone, and over the lock screen they don't count. */
    private suspend fun likeliest(all: List<String>) = withContext(Dispatchers.IO) { val own = locked; Likely.pick(all, apps::all) { if (own) emptyList() else daily.contactsIfAllowed() } }

    /** Where the sound comes from. A test on a phone puts a recording here. */
    internal var sound: () -> Sound = ::Microphone

    /** Hears one question and gives its text. [onText] gets the words while they are being said. [speaks] is the language in the live chat, or null for the microphone in the chat, which hears English. */
    private suspend fun hear(speaks: Speaks?, maxSeconds: Int, onEnd: () -> Unit, onText: (String) -> Unit): String {
        hearingText = ""; sayAgain = false
        listening = true
        var before = ""
        var broke: Int? = null
        // Google's hears English only. The microphone in the chat hears nothing else, whatever the live chat is set to
        if (firstSound == null && speaks != Speaks.Tamil && online) {
            val g = google.byApp("en-IN")
            hearing = g; hearsOnline = true
            var lost: Came.Broke? = null
            try {
                when (val came = g.hear({ micLevel = it }, { listening = false; micLevel = 0f; onEnd() }, onText)) {
                    is Came.Words -> { google.worked(g.tookMs); return HeardText.fix(likeliest(came.all)).also { if (speaks != null) heard(true, it, null) } }
                    Came.Nothing -> return ""
                    is Came.Broke -> { google.failed(came.error); if (g.stopped) return HeardText.fix(came.soFar); lost = came }
                }
            } finally {
                hearing = null; listening = false; transcribing = false; micLevel = 0f; hearingText = ""
                if (!callOn || lost != null) hearsOnline = false
            }
            // Thunai's own goes on from here, with the words that had come
            before = HeardText.fix(lost?.soFar.orEmpty()); sayAgain = before.isEmpty() && lost?.spoke == true
            broke = lost?.error
            if (callOn) callPhase = CallPhase.Listening
            listening = true
            delay(150)
        }
        hearsOnline = false
        while (listener == null && voice == VoiceState.Loading) delay(30)
        val l = listener ?: run { listening = false; return before }
        if (speaks != null && speaks != Speaks.English) loadTamil()
        val tag = if (speaks != Speaks.Tamil && useGoogle && google.way == GoogleWay.OnPhone && !google.rests) google.tag("en") else null
        // it changes with the button while someone speaks, but not away from what Google's engine was told
        val ears: Ears = if (speaks == null) l else ownEars(l) { if (tag != null) speaks else if (tamilReady) this.speaks else Speaks.English }
        val names = appNames; if (tag != null) lookUpApps()
        // what the recording's own threads report about a question that is over must not show for the next one
        val h = try { Hearing(ears, firstSound?.also { firstSound = null } ?: sound(), maxSeconds, tag?.let { t -> { piece -> google.follow(t, names, piece) } }, ::likeliest, if (before.isEmpty()) maxSeconds else 3) } catch (e: Exception) { Log.w("AiHelper", "microphone", e); listening = false; return before }
        hearing = h
        fun show(what: () -> Unit) { main.post { if (hearing === h) what() } }
        return try {
            val text = h.run(
                onLevel = { lv -> show { micLevel = lv } },
                onEnd = { show { listening = false; micLevel = 0f; onEnd() } },
                onText = { t -> show { onText("$before $t".trim()) } },
            )
            // a cough that neither made words of is no failure
            if (h.byGoogle) google.worked(h.waitedMs) else if (text.isNotEmpty()) h.googleFailed?.let(google::failed)
            if (speaks != null && text.isNotEmpty()) heard(h.byGoogle, text, h.googleFailed ?: broke)
            "$before $text".trim()
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AiHelper", "speech to text", e); before } finally {
            hearing = null; listening = false; transcribing = false; micLevel = 0f; hearingText = ""; sayAgain = false
        }
    }

    fun stopListening() { hearing?.stop() }

    // last, so that every property above is set before it runs
    init {
        // nothing slow happens here: this runs while the screen is being drawn
        batteryWarning.start()
        Models.all.forEach { m -> store.downloadId(m.id).takeIf { it >= 0 }?.let { downloads[m.id] = Fetching(0, m.bytes, false, null, false); watch(m, it) } }
        // the app ended in the middle of an answer, twice in a row: most likely the way it worked, and not whoever closed it
        store.wayAtWork?.let { id ->
            store.wayAtWork = null; store.wayCutShort++
            if (Tensor.here && store.wayCutShort >= 2) { store.wayCutShort = 0; Way.of(id)?.let { w -> keepTried(tried.filter { it.way != w } + Tried(w, problem = "Thunai ended twice while it was working")) } }
        }
        if (Tensor.here) big = usual()
        haveModels = Models.all.filter { fileOf(it).isFile }.map { it.id }.toSet()
        if (haveAll()) model = ModelState.Loading
        // a download in parts goes on where it was when the app was closed
        Models.all.filter { it.id !in haveModels && downloads[it.id] == null && SplitDownload.begun(splitFile(it)) }.forEach { m -> downloads[m.id] = Fetching(0, m.bytes, false, null, false); split(m) }
        tamilReady = TamilFiles.ready(tamilDir)
        // who had the Tamil of earlier versions, or began to download it, gets the new one in its place
        val old = File(voiceDir, TamilFiles.OLD)
        val hadOld = old.list().orEmpty().any { it.startsWith("encoder.") }
        if (old.exists()) old.deleteRecursively()
        if (!tamilReady && (hadOld || TamilFiles.files.keys.any { SplitDownload.begun(File(tamilDir, "$it.split")) })) downloadTamil()
        scope.launch {
            if (model == ModelState.Loading) startModels()
            lookForOldModels()
        }
        resumeVoice()
        startVoice()
        google.look(); lookUpApps()
        scope.launch { docs = withContext(Dispatchers.IO) { notes.docs() } }
        updater.checkQuietly()
        // some phones hold back what an app that isn't open has planned
        scope.launch(Dispatchers.IO) { Morning.look(app) }
    }

    companion object {
        /** Tokens the model keeps in view: the question, notes, earlier messages and the answer. */
        const val CONTEXT = 4096
        const val MAX_ANSWER = 768
        /** An explanation of a maths problem has about 160 tokens, the problem in signs 30. */
        const val MAX_MATHS = 500
        const val MAX_SIGNS = 120
        /** Later than this, nobody wants to wait for another try. */
        const val TIME_FOR_MORE_MS = 20_000L
        /** How often the model goes on after a wrong sum. */
        const val MAX_GOES = 3
        const val TEMPERATURE = 0.3f
        /** An answer in a practice talk is one or two sentences and a question. */
        const val MAX_TALK = 160
        /** How much of a practice talk the model keeps in view, in characters: enough for about ten turns, and quick to read. */
        const val PRACTICE_CHARS = 2400
        /** Space left free on the phone when the voice is unpacked. */
        private const val SPARE_SPACE = 50_000_000L
        /** So long without a word, the live chat ends behind another app. */
        private const val FORGOTTEN_MS = 10 * 60_000L
        /** The same over the lock screen. */
        private const val POCKET_MS = 40_000L
        private const val OWN_VOICE_MS = 1_500L
        /** After so many times without a word, about 15 seconds, Thunai's own speech to text waits for the next one, without a sound. */
        private const val MAX_SILENCES = 3
        /** So many names of apps are given to the engine on the phone. */
        private const val MAX_HINTS = 150
        const val TRY_TAMIL = "வணக்கம். உங்கள் பதில்களை நான் இப்படித்தான் படிப்பேன்."
        private const val NO_PHONE_VOICE = "The phone has no English voice that works offline. Add one with the button in Settings, under Voice."
    }
}
