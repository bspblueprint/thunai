package com.bspblueprint.aihelper

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.update.KeptUpdate
import com.bspblueprint.aihelper.update.Release
import com.bspblueprint.aihelper.update.UpdateSource
import com.bspblueprint.aihelper.update.UpdateState
import com.bspblueprint.aihelper.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile

/** With Android's real question. The new version is this app's own file, so Android takes it for an update. Nothing is installed: the question is never answered with yes. */
@RunWith(AndroidJUnit4::class)
class UpdateOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as AiApp
    private val dir = File(app.cacheDir, "update-test")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val apk = File(app.packageCodePath)
    private val r = Release(200, "1.0.200", "test", apk.length(), KeptUpdate.sha256(apk))
    private val before = Updater.current

    /** Counts the downloads. */
    private val source = object : UpdateSource {
        @Volatile var newest: Release? = r
        @Volatile var downloads = 0
        override suspend fun newest() = newest ?: throw IOException("no internet")
        override fun open(r: Release): Pair<InputStream, Long> { downloads++; return apk.inputStream() to apk.length() }
    }

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().readText()
    private fun until(what: String, seconds: Int = 40, done: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + seconds * 1000L
        while (!done()) { assertTrue("$what took too long: ${Updater.current?.state}, in front: ${front()}", SystemClock.elapsedRealtime() < end); Thread.sleep(200) }
    }
    private fun front() = shell("dumpsys activity activities").lines().firstOrNull { "mResumedActivity" in it || "topResumedActivity" in it }.orEmpty().trim()
    private fun question() = "packageinstaller" in front()
    private fun toApp() { app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); until("the app in front") { app.packageName in front() && !question() } }
    private fun updater(mine: Int = 1): Updater { lateinit var u: Updater; inst.runOnMainSync { u = Updater(app, scope, Store(app), source, mine, KeptUpdate(dir)); Updater.current = u; u.begin() }; return u }
    private fun Updater.does(what: Updater.() -> Unit) = inst.runOnMainSync { what() }

    @Before fun ready() { dir.deleteRecursively(); assertTrue("the workflow allows it beforehand: Android ends the app when that changes", app.packageManager.canRequestPackageInstalls()); toApp() }
    @After fun tidy() {
        if (question()) shell("input keyevent KEYCODE_BACK")
        Updater.current = before; scope.cancel(); dir.deleteRecursively()
        app.packageManager.packageInstaller.let { p -> p.mySessions.forEach { runCatching { p.abandonSession(it.sessionId) } } }
    }

    @Test fun aMissedQuestionCostsNoSecondDownload() {
        var u = updater(); assertEquals(UpdateState.Idle, u.state)
        u.does { check() }; until("finding it") { u.state == UpdateState.Found(r) }
        u.does { install(r) }; until("Android's question") { question() }; assertEquals(1, source.downloads); assertEquals(UpdateState.Asking(r), u.state)

        // answered with no
        shell("input keyevent KEYCODE_BACK"); until("the answer") { u.state is UpdateState.Ready }
        Log.i("AiHelperTest", "update: after cancelling ${u.state}"); assertEquals("Downloaded, but not installed yet.", (u.state as UpdateState.Ready).note)
        toApp(); u.does { install(r) }; until("the second question") { question() }

        // left without an answer
        shell("input keyevent KEYCODE_HOME"); until("the home screen") { !question() }
        toApp(); u.does { back() }; assertTrue("${u.state}", u.state is UpdateState.Ready)
        u.does { install(r) }; until("the third question") { question() }
        // giving up the one before must not count as an answer to this one
        Thread.sleep(3000); assertEquals(UpdateState.Asking(r), u.state); assertTrue(question())
        shell("input keyevent KEYCODE_BACK"); until("the answer") { u.state is UpdateState.Ready }; toApp()

        // the app was closed and opened again
        u = updater(); assertEquals(200, (u.state as UpdateState.Ready).release.number)
        u.does { install((u.state as UpdateState.Ready).release) }; until("the question after a restart") { question() }
        assertEquals("one download for all of them", 1, source.downloads)
        shell("input keyevent KEYCODE_BACK"); until("the answer") { u.state is UpdateState.Ready }; toApp()

        // without internet it can still be installed, and a check doesn't offer it as a download
        source.newest = null; u.does { check() }; until("checking") { u.state is UpdateState.Ready }
        source.newest = r; u.does { check() }; until("checking") { u.state is UpdateState.Ready }; assertEquals(1, source.downloads)

        // a file that isn't what was downloaded any more
        RandomAccessFile(File(dir, "update.apk"), "rw").use { it.seek(5000); val b = it.read(); it.seek(5000); it.write(b xor 1) }
        u.does { install(r) }; until("the question for a fresh file", 60) { question() }; assertEquals(2, source.downloads)
        shell("input keyevent KEYCODE_BACK"); until("the answer") { u.state is UpdateState.Ready }

        // a newer one takes its place
        val newer = r.copy(number = 201, name = "1.0.201"); source.newest = newer
        u.does { check() }; until("the newer one") { u.state == UpdateState.Found(newer) }

        // once it is installed, nothing is left of it
        assertTrue(File(dir, "update.apk").exists()); u = updater(mine = 200); assertEquals(UpdateState.Idle, u.state); assertFalse(File(dir, "update.apk").exists())
    }

    @Test fun aFileThatIsGoneIsDownloadedAgain() {
        KeptUpdate(dir).keep(r) { apk.copyTo(it, overwrite = true) }
        val u = updater(); assertTrue(u.state is UpdateState.Ready)
        File(dir, "update.apk").delete()
        u.does { install(r) }; until("the question") { question() }; assertEquals(1, source.downloads)
    }
}
