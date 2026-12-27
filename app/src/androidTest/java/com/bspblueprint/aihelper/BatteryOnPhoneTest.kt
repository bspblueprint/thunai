package com.bspblueprint.aihelper

import android.app.Application
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.phone.Battery
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The battery's questions and its warning, with levels that Android itself is told to give. No model is needed. */
@RunWith(AndroidJUnit4::class)
class BatteryOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val notes = app.getSystemService(NotificationManager::class.java)
    private lateinit var hub: Hub

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().use { it.readText() }
    private fun until(what: String, seconds: Int = 20, done: () -> Boolean) { val end = SystemClock.elapsedRealtime() + seconds * 1000L; while (!done()) { assertTrue("$what took too long", SystemClock.elapsedRealtime() < end); Thread.sleep(50) } }
    /** What this app was told last. Android 15 tells it later than the change, and leaves out what changed again meanwhile. */
    @Volatile private var told: Battery? = null
    private val listener = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { told = Battery.levelOf(i) } }
    private fun level(n: Int, charges: Boolean = false) {
        shell("dumpsys battery set level $n"); if (charges) { shell("dumpsys battery set usb 1"); shell("dumpsys battery set status 2") } else { shell("dumpsys battery unplug"); shell("dumpsys battery set status 3") }
        // Android can tell the plug before the charging: at the charger, but not charging yet
        until("news of $n%", 60) { told?.level == n && told?.state == if (charges) Battery.State.Charging else Battery.State.Unplugged }; Thread.sleep(300); inst.waitForIdleSync()
    }
    private fun ask(q: String): Msg {
        val n = hub.messages.size; val began = SystemClock.elapsedRealtime()
        inst.runOnMainSync { hub.send(q) }; until(q) { hub.messages.size == n + 2 && !hub.busy && !hub.checking }
        return hub.messages.last().also { Log.i("AiHelperTest", "battery: '$q' -> ${it.text} | ${it.status?.parts} (${SystemClock.elapsedRealtime() - began} ms)"); assertEquals("", it.model) }
    }
    private fun note() = notes.activeNotifications.firstOrNull { it.id == 5 }?.notification

    @Before fun begin() {
        if (Build.VERSION.SDK_INT >= 33) inst.uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        Store(app).apply { speak = false; currentChat = null; warnBattery = true; batteryLowest = null }
        // after the hub's own, so that it has been told as well when this one is
        inst.runOnMainSync { hub = Hub(app) }
        app.registerReceiver(listener, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); level(60)
    }
    @After fun end() { app.unregisterReceiver(listener); shell("dumpsys battery reset"); BatteryWarning.hide(app); Store(app).apply { currentChat = null; warnBattery = true; batteryLowest = null } }

    @Test fun thePhoneTellsItsState() {
        ask("What is my battery health?").let { assertTrue(it.text, "It is at 60%, not charging" in it.text); assertTrue(it.status!!.parts.single().rows.contains("Level" to "60%")) }
        assertTrue(ask("how much ram utilizes").status!!.parts.single().rows.any { it.first == "Thunai itself" })
        assertEquals(listOf("Phone", "Battery", "Storage", "RAM"), ask("phone status").status!!.parts.map { it.title })
        ask("What is size and how much free space.").let { assertTrue(it.text, it.text.startsWith("Storage: ")) }
        level(9); assertTrue("please charge it now" in ask("How much battery is left?").text)
        level(9, charges = true); assertTrue("charging by USB" in ask("How much battery is left?").text)
        // it is still there when the chat is opened again
        val id = hub.chatId; val before = hub.messages.last { it.status != null }.status
        assertEquals(before, Chats(app.filesDir).load(id).last { it.status != null }.status)
    }

    @Test fun belowTenItAsksOnceForTheCharger() {
        val w = hub.batteryWarning
        level(10); assertNull(w.level); assertNull(note())
        level(9); until("the warning") { w.level == 9 }; until("its notification") { note() != null }
        // the user takes it away: it doesn't come again in the same drop
        BatteryWarning.hide(app); inst.runOnMainSync { w.ok() }
        level(8); level(9); level(5); assertNull(w.level); assertNull(note())
        level(5, charges = true); level(8); until("the next drop") { w.level == 8 && note() != null }
        level(8, charges = true); until("gone when it charges") { w.level == null && note() == null }
        // while Thunai is on the screen, the warning is there and not above it
        inst.runOnMainSync { hub.shown(true) }
        level(9); until("on the screen") { w.level == 9 }; assertNull(note()); inst.runOnMainSync { hub.shown(false) }
        level(50, charges = true); level(9); until("again") { note() != null }
        assertEquals("Don't remind me", note()!!.actions.single().title.toString())
        note()!!.actions.single().actionIntent.send(); until("switched off") { !Store(app).warnBattery && note() == null }
        level(50, charges = true); level(7); assertNull(w.level); assertNull(note())
        inst.runOnMainSync { w.choose(true) }; assertEquals("asked for with a low battery", 7, w.level)
    }

    @Test fun atNightItMakesNoSound() {
        BatteryWarning.show(app, 9, silent = true); until("shown") { note() != null }
        assertEquals(android.app.Notification.GROUP_ALERT_SUMMARY, note()!!.groupAlertBehavior); BatteryWarning.hide(app); until("gone") { note() == null }
        BatteryWarning.show(app, 9, silent = false); until("shown") { note() != null }
        assertEquals(android.app.Notification.GROUP_ALERT_ALL, note()!!.groupAlertBehavior)
        assertNotNull("the phone has a page about its battery", app.packageManager.resolveActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), 0))
    }
}
