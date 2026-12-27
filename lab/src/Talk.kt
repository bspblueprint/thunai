package com.bspblueprint.aihelper
import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Looper
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.*
import java.net.*

/** All that goes out to the internet: written down, and answered only when LIVE is set. */
object Net { val asked = java.util.Collections.synchronizedList(mutableListOf<String>()) }

@org.robolectric.annotation.ConscryptMode(org.robolectric.annotation.ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], manifest = Config.NONE, application = AiApp::class)
@org.robolectric.annotation.SQLiteMode(org.robolectric.annotation.SQLiteMode.Mode.LEGACY)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.LEGACY)
class Talk {
    private fun pump(what: Deferred<*>) { var t = System.nanoTime(); while (!what.isCompleted) { val n = System.nanoTime(); val d = (n - t) / 1_000_000; if (d > 0) { t = n; shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(d)) } else shadowOf(Looper.getMainLooper()).idle(); if (!what.isCompleted) Thread.sleep(0, 200_000) } }

    @Test fun run() {
        val live = System.getenv("LIVE") != null
        URL.setURLStreamHandlerFactory { p -> if (p != "https" || live) null else object : URLStreamHandler() {
            override fun openConnection(u: URL): URLConnection { Net.asked += u.toString(); throw IOException("no net in the lab") }
            override fun openConnection(u: URL, p: Proxy): URLConnection = openConnection(u) } }
        val app = RuntimeEnvironment.getApplication() as Application
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)!!
        val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).apply { addCapability(12); addCapability(16); addTransportType(1) }
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)
        shadowOf(app.getSystemService(android.os.BatteryManager::class.java)).setIntProperty(4, 62)
        app.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", 62).putExtra("scale", 100).putExtra("status", 3).putExtra("health", 2).putExtra("temperature", 312).putExtra("voltage", 3900).putExtra("technology", "Li-ion").putExtra("present", true))
        shadowOf(app.getSystemService(android.app.ActivityManager::class.java)).setMemoryInfo(android.app.ActivityManager.MemoryInfo().apply { totalMem = 7_800_000_000; availMem = 2_900_000_000 })
        org.robolectric.shadows.ShadowStatFs.registerStats("/data", 27_000_000, 9_000_000, 9_000_000)
        org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "MODEL", "RMX1901"); org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", "realme"); org.robolectric.util.ReflectionHelpers.setStaticField(android.os.Build::class.java, "BOARD", "sdm710")
        val pm = shadowOf(app.packageManager)
        for (name in listOf("YouTube", "WhatsApp", "Settings", "Camera", "Google Maps", "Chrome", "Gmail", "Photos", "Phone", "Clock", "Calendar", "Calculator", "Google Pay", "PhonePe", "Spotify", "Telegram", "Instagram", "Play Store", "Files", "Messages", "Contacts", "Swiggy", "Zomato", "Amazon", "Flipkart", "YouTube Music", "Drive", "Keep Notes", "IRCTC Rail Connect", "Uber", "Ola", "Hotstar", "Kite", "Tickertape", "GitHub", "Claude")) {
            val pkg = "x." + name.lowercase().replace(" ", "")
            pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ApplicationInfo().apply { packageName = pkg; this.name = name; nonLocalizedLabel = name } })
            pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), android.content.pm.ResolveInfo().apply { nonLocalizedLabel = name; activityInfo = ActivityInfo().apply { packageName = pkg; this.name = "$pkg.Main"; applicationInfo = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = name } } })
        }
        // the models only have to look as if they were there
        val dir = Fetcher(app).dir
        for (m in Models.all) RandomAccessFile(File(dir, m.file), "rw").use { f -> f.write((if (m.file.endsWith("litertlm")) "LITERTLM" else "GGUF").toByteArray()); f.setLength(m.bytes) }
        app.applicationInfo.nativeLibraryDir = "/tmp"
        val hub = (app as AiApp).hub
        pump(GlobalScope.async { while (hub.model != ModelState.Ready) { if (hub.model is ModelState.Problem) error("${hub.model}"); delay(50) } })
        Hub::class.java.getDeclaredField("agentRead").apply { isAccessible = true }.setBoolean(hub, true)
        Hub::class.java.getDeclaredField("commands\$delegate").apply { isAccessible = true }.set(hub, lazyOf(File(System.getenv("COMMANDS") ?: "/home/claude/thunai/app/src/main/assets/commands.tsv").bufferedReader().useLines { com.bspblueprint.aihelper.commands.CommandList(it) }))
        val keeper = Hub::class.java.getDeclaredField("testKeeper").apply { isAccessible = true }.get(hub)
        val asl = File(System.getenv("ASK") ?: "/home/claude/lab/ask.tsv"); val out = PrintWriter(FileWriter(System.getenv("OUT") ?: "/home/claude/lab/out.jsonl"), true)
        val part = System.getenv("PART")?.takeIf { it.isNotEmpty() }?.split("/")?.map { it.toInt() }
        var scene = -1
        fun clear() { val notes = keeper.javaClass.methods.first { it.name == "getNotes" }.invoke(keeper); notes.javaClass.getMethod("clear").invoke(notes) }
        for (line in asl.readLines()) {
            if (line.isBlank() || line.startsWith("#")) continue
            val f = line.split('\t'); var q = f[1]
            val goesOn = q.startsWith(">"); val newChat = q.startsWith("^"); if (goesOn || newChat) q = q.drop(1)
            if (!goesOn && !newChat) scene++
            if (part != null && scene % part[1] != part[0]) continue
            q = q.replace("\\n", "\n")
            if (!goesOn && !newChat) clear()
            Net.asked.clear(); Llm.calls.clear()
            // the way is the same as for a spoken or typed question; Tamil in the live chat has a way of its own, marked with @
            val spokenTamil = q.startsWith("@"); if (spokenTamil) q = q.drop(1)
            if (System.getenv("OWN") != null) {
                com.bspblueprint.aihelper.Store(app).useWeb = false
                val own = GlobalScope.async { runCatching { hub.ownAnswer(q, !goesOn, !goesOn && !newChat) }.getOrElse { "ERROR $it" } }; pump(own)
                out.println(JSONObject().put("line", line).put("q", q).put("got", own.getCompleted() ?: JSONObject.NULL).put("web", com.bspblueprint.aihelper.web.WebQuestion.of(q, emptyList()) != null)); continue
            }
            val had = if (goesOn) hub.messages.size else 0; val t0 = System.nanoTime(); var error = ""
            val job = GlobalScope.async { try { hub.testOneNow(SelfTest.Question("", q, "", newChat = !goesOn, tamil = spokenTamil) { true }) } catch (e: Throwable) { error = "$e"; val w = StringWriter(); e.printStackTrace(PrintWriter(w)); System.err.println(w); null } }
            pump(job)
            val m = hub.messages.lastOrNull()
            val by = when { error.isNotEmpty() || m == null -> "error"; m.model.isNotEmpty() && m.web.isEmpty() -> "model"; m.model.isNotEmpty() -> "model+web"; m.web.isNotEmpty() || Net.asked.isNotEmpty() -> "web"; else -> "app" }
            out.println(JSONObject().put("line", line).put("q", q).put("by", by).put("text", if (m == null) error else hub.messages.drop(had).filter { it.role == "assistant" }.joinToString("\n") { it.text }).put("maths", m?.maths ?: false).put("web", m?.web ?: "").put("calls", Llm.calls.joinToString(",")).put("urls", Net.asked.joinToString(" ")).put("sent", hub.messages.getOrNull(hub.messages.size - 2)?.sent ?: "").put("ms", (System.nanoTime() - t0) / 1_000_000).put("error", error).put("cards", (m?.cards?.size ?: 0)))
        }
        out.close()
    }
}
