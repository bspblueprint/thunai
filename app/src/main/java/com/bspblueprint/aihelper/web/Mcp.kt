package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

/** An answer over HTTP. [session] is the server's name for this conversation. */
class Reply(val code: Int, val body: String, val session: String? = null)

/** The few requests that a tool server (MCP, "Model Context Protocol") and its sign-in need. */
internal object Http {
    fun get(url: String): Reply = send(url, "GET", null, null, emptyMap())
    fun form(url: String, fields: Map<String, String>): Reply = send(url, "POST", "application/x-www-form-urlencoded", query(fields), mapOf("Accept" to "application/json"))
    fun json(url: String, body: JSONObject, headers: Map<String, String> = emptyMap(), id: Int? = null): Reply = send(url, "POST", "application/json", body.toString(), mapOf("Accept" to "application/json, text/event-stream") + headers, id)
    fun query(fields: Map<String, String>) = fields.entries.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v, "UTF-8") }

    /** Its answers never go into a log: they can hold a key. */
    private fun send(url: String, method: String, type: String?, body: String?, headers: Map<String, String>, id: Int? = null): Reply {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 6000; c.readTimeout = 20_000; c.useCaches = false; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "Thunai/1.0 (+https://github.com/bspblueprint/thunai)")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", type); c.outputStream.use { it.write(body.toByteArray()) } }
            val code = c.responseCode
            val stream = (if (code < 400) c.inputStream else c.errorStream) ?: return Reply(code, "")
            val text = stream.bufferedReader().use { r -> if (c.contentType.orEmpty().startsWith("text/event-stream")) event(r, id) else limited(r) }
            return Reply(code, text, c.getHeaderField("Mcp-Session-Id"))
        } finally { c.disconnect() }
    }

    private const val MOST = 3_000_000
    private fun limited(r: BufferedReader): String { val b = StringBuilder(); val part = CharArray(8192); while (b.length < MOST) { val n = r.read(part); if (n < 0) break; b.append(part, 0, n) }; return b.toString() }

    /** From a stream of events, the one that answers request [id]. The stream may stay open after it. */
    internal fun event(r: BufferedReader, id: Int?): String {
        val data = StringBuilder(); var read = 0
        while (read < MOST) {
            val line = r.readLine()
            if (line != null && line.startsWith("data:")) { data.append(line.drop(5).removePrefix(" ")).append('\n'); read += line.length }
            if (line.isNullOrEmpty()) {
                val o = runCatching { JSONObject(data.toString()) }.getOrNull(); data.setLength(0)
                if (o != null && (o.has("result") || o.has("error")) && (id == null || o.optInt("id", -1) == id)) return o.toString()
            }
            if (line == null) break
        }
        throw IOException("the server's answer ended early")
    }
}

/** What was agreed when someone signed in. Kept locked, see TokenBox. */
class Access(val client: String, val token: String, val refresh: String?, /** In milliseconds since 1970. */ val until: Long, val tokenAt: String, /** The server's own name for itself. */ val resource: String, /** What the key may be used for, with spaces between. */ val scope: String = "", /** Only when the server gave the app a password of its own. */ val password: String? = null) {
    fun toJson() = JSONObject().put("resource", resource).put("client", client).put("token", token).put("refresh", refresh).put("until", until).put("tokenAt", tokenAt).put("scope", scope).put("password", password)
    companion object { fun fromJson(o: JSONObject) = Access(o.getString("client"), o.getString("token"), o.word("refresh"), o.getLong("until"), o.getString("tokenAt"), o.getString("resource"), o.optString("scope"), o.word("password")) }
}

/** What is needed to finish a sign-in that has begun, also after Android ended the app meanwhile. Kept locked like the key, and only until the sign-in is over. */
class Begun(val client: String, val password: String?, val secret: String, val state: String, /** Where this phone waits for the browser. */ val port: Int, val tokenAt: String, val resource: String, val scope: String, /** In milliseconds since 1970. */ val until: Long) {
    val back get() = "http://localhost:$port/callback"
    fun toJson() = JSONObject().put("client", client).put("password", password).put("secret", secret).put("state", state).put("port", port).put("tokenAt", tokenAt).put("resource", resource).put("scope", scope).put("until", until)
    companion object { fun fromJson(o: JSONObject) = Begun(o.getString("client"), o.word("password"), o.getString("secret"), o.getString("state"), o.getInt("port"), o.getString("tokenAt"), o.getString("resource"), o.getString("scope"), o.getLong("until")) }
}
private fun JSONObject.word(k: String): String? = if (isNull(k)) null else optString(k).ifEmpty { null }

/** The server doesn't take the sign-in any more: someone has to sign in again. */
class SignInNeeded : IOException("the sign-in has ended")

/**
 * Signs in at the maker of a tool server, in the phone's own browser (OAuth 2.1 with PKCE, as the MCP standard describes it). The app never sees a password. It asks for
 * one scope or a few and nothing else, so the key that it gets can't do more. [name] is what people call the server, [ours] says which servers may be part of it, and [home] is a link
 * that opens the app from the browser.
 */
class SignIn(private val server: String, private val name: String, private val app: String, private val home: String?, private val ours: (URL) -> Boolean) {
    private class Desk(val authorize: String, val token: String, val register: String?, val resource: String)

    private fun checked(url: String): String = url.also { if (!ours(URL(it))) throw IOException("the sign-in led to another site") }
    private fun wellKnown(base: String, name: String) = URL(base).let { u -> "${u.protocol}://${u.authority}/.well-known/$name" }
    private fun read(url: String): JSONObject? = Http.get(checked(url)).takeIf { it.code == 200 }?.let { runCatching { JSONObject(it.body) }.getOrNull() }

    private fun desk(): Desk {
        val about = read(wellKnown(server, "oauth-protected-resource"))
        val at = about?.optJSONArray("authorization_servers")?.optString(0)?.takeIf { it.isNotEmpty() } ?: server
        val o = read(wellKnown(at, "oauth-authorization-server")) ?: read(wellKnown(at, "openid-configuration")) ?: throw IOException("it doesn't say where to sign in")
        return Desk(checked(o.getString("authorization_endpoint")), checked(o.getString("token_endpoint")), o.optString("registration_endpoint").takeIf { it.isNotEmpty() }?.let(::checked), about?.optString("resource")?.takeIf { it.isNotEmpty() } ?: server)
    }

    /** Tells the server about this app. Gives what has to be kept until the browser comes back to [port], and the page to open in it. */
    fun begin(port: Int, scope: String, wait: Long = WAIT): Pair<Begun, String> {
        val desk = desk(); val back = "http://localhost:$port/callback"
        val a = Http.json(desk.register ?: throw IOException("it takes no new apps"), JSONObject().put("client_name", app).put("redirect_uris", JSONArray(listOf(back))).put("grant_types", JSONArray(listOf("authorization_code", "refresh_token"))).put("response_types", JSONArray(listOf("code"))).put("token_endpoint_auth_method", "none").put("application_type", "native").put("scope", scope))
        if (a.code !in 200..201) throw IOException("it doesn't accept this app (${problem(a)})")
        val o = JSONObject(a.body)
        val b = Begun(o.getString("client_id"), o.word("client_secret").takeIf { o.optString("token_endpoint_auth_method") != "none" }, random(), random(), port, desk.token, desk.resource, scope, System.currentTimeMillis() + wait)
        return b to desk.authorize + (if ('?' in desk.authorize) "&" else "?") + Http.query(mapOf("response_type" to "code", "client_id" to b.client, "redirect_uri" to b.back, "scope" to scope, "state" to b.state, "code_challenge" to challenge(b.secret), "code_challenge_method" to "S256", "resource" to b.resource))
    }

    /**
     * Blocks until the browser has come back and the key is here, on a thread of its own. Closing [door] ends it. [take] keeps the key; only then does the browser's page say that
     * all is well.
     *
     * The browser is in front at that moment. Android 15 and later then cut an app behind it off from the internet, though not from the browser, unless it holds a notification. Should that
     * happen all the same, the page sends its reader back to the app, and the key is fetched as soon as the internet is there again.
     */
    fun finish(door: ServerSocket, b: Begun, take: (Access) -> Unit) {
        val callers = Callers(door, b)
        try {
            val q = callers.first()
            val code = q["code"]
            if (code.isNullOrEmpty()) throw IOException(if (q["error"] == "access_denied") "it wasn't allowed" else "the sign-in page said: ${(q["error_description"] ?: q["error"]).orEmpty().take(120)}")
            val a = ask(door, checked(b.tokenAt), mapOf("grant_type" to "authorization_code", "code" to code, "redirect_uri" to b.back, "client_id" to b.client, "code_verifier" to b.secret, "resource" to b.resource) + own(b.password)) { callers.tell("Almost done. Go back to $app now, and it finishes there.", "One more step") }
            if (a.code !in 200..201) throw IOException("the sign-in wasn't completed (${problem(a)})")
            val key = access(a.body, b.client, b.password, null, b.tokenAt, b.resource, b.scope)
            // cancelled meanwhile
            if (door.isClosed) throw SocketException("closed")
            take(key)
            callers.tell("$name is connected. You can go back to $app now.", "Connected")
        } catch (e: Exception) {
            callers.tell("$name wasn't connected. $app says why, and you can try again there.", "Not connected"); throw e
        } finally { callers.end() }
    }

    /** Asks for the key, again and again while there is no internet: the code of a sign-in is good for a few minutes. [slow] is called when it doesn't work at once. */
    private fun ask(door: ServerSocket, url: String, fields: Map<String, String>, slow: () -> Unit): Reply {
        val began = System.nanoTime(); var told = false
        while (true) {
            try { return Http.form(url, fields) } catch (e: IOException) {
                val s = (System.nanoTime() - began) / 1_000_000_000
                if (door.isClosed || s > PATIENCE) throw e
                if (s >= 4 && !told) { told = true; slow() }
            }
            Thread.sleep(1000)
        }
    }
    private fun own(password: String?) = if (password == null) emptyMap() else mapOf("client_secret" to password)

    /** A new key with the old sign-in. */
    fun renew(old: Access): Access {
        val r = old.refresh ?: throw SignInNeeded()
        val a = Http.form(checked(old.tokenAt), mapOf("grant_type" to "refresh_token", "refresh_token" to r, "client_id" to old.client, "resource" to old.resource) + own(old.password))
        if (a.code in 400..403) throw SignInNeeded()
        if (a.code != 200) throw IOException("${URL(server).host} answered ${a.code}")
        return access(a.body, old.client, old.password, r, old.tokenAt, old.resource, old.scope)
    }

    private fun access(body: String, client: String, password: String?, refresh: String?, at: String, resource: String, scope: String): Access = JSONObject(body).let { o ->
        Access(client, o.getString("access_token"), o.word("refresh_token") ?: refresh, System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000, at, resource, o.word("scope") ?: scope, password)
    }

    /**
     * Whoever knocks at [door]: the browser with the code, and anything else, which is sent away. Browsers also open connections that they don't use, so nobody has to wait for another.
     * The browser's page is answered last, with what really came out.
     */
    private inner class Callers(private val door: ServerSocket, private val b: Begun) {
        private val came = LinkedBlockingQueue<Result<Pair<Socket, Map<String, String>>>>(); private val pool = Executors.newFixedThreadPool(8) { r -> Thread(r, "sign-in").apply { isDaemon = true } }
        private val waiting = mutableListOf<Socket>()
        init {
            thread(isDaemon = true, name = "sign-in door") {
                try { while (true) { door.soTimeout = (b.until - System.currentTimeMillis()).coerceIn(1, WAIT).toInt(); val s = door.accept(); pool.execute { hear(s) } } }
                catch (e: Exception) { came.put(Result.failure(e)) }
            }
        }

        private fun hear(s: Socket) {
            try {
                s.soTimeout = 5000
                val q = answerOf(request(s), b.state)
                if (q == null) { say(s, "404 Not Found", "Nothing is here.", app); s.close() } else came.put(Result.success(s to q))
            } catch (e: Exception) { runCatching { s.close() } }
        }

        /** Waits for the first that brings an answer of the sign-in page. */
        fun first(): Map<String, String> = came.take().getOrThrow().let { (s, q) -> waiting += s; q }
        /** Also to a page that was loaded once more meanwhile. */
        fun tell(text: String, title: String) { gather(); waiting.forEach { runCatching { it.use { s -> say(s, "200 OK", text, title) } } }; waiting.clear() }
        private fun gather() { while (true) waiting += (came.poll() ?: break).getOrNull()?.first ?: continue }
        fun end() { gather(); waiting.forEach { runCatching { it.close() } }; pool.shutdown() }
    }

    private fun say(s: Socket, status: String, text: String, title: String) {
        val home = home?.let { "<p><a href='$it' style='display:inline-block;padding:.8em 1.4em;border-radius:2em;background:#1a5fb4;color:#fff;text-decoration:none'>Open $app</a>" }.orEmpty()
        // the code is taken out of the address, so that it isn't left on the screen and in the browser's list
        val page = "<!doctype html><meta charset=utf-8><title>$title</title><meta name=viewport content='width=device-width'><script>history.replaceState(null,'','/')</script><body style='font:18px sans-serif;padding:2em;line-height:1.5'><h1 style='font-size:1.4em'>$title</h1><p>$text" + home
        val b = page.toByteArray()
        s.getOutputStream().apply { write("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${b.size}\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() }
    }

    companion object {
        /** Only this phone can knock on it. */
        fun door(port: Int = 0) = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 16) }
        /** How long someone can take to sign in. */
        const val WAIT = 10 * 60_000L
        /** For how many seconds the key is asked for while there is no internet. */
        private const val PATIENCE = 180

        /** The first line of a request. The rest is read as well, or the browser may not see the answer. */
        private fun request(s: Socket): String {
            val b = StringBuilder(); val part = ByteArray(4096); val i = s.getInputStream()
            while (b.length < 32_768 && "\r\n\r\n" !in b) { val n = i.read(part); if (n < 0) break; b.append(String(part, 0, n, Charsets.ISO_8859_1)) }
            return b.lineSequence().first()
        }
        /** What the sign-in page answered, or null when [request] isn't that: only the page that was opened for this sign-in knows [state]. */
        internal fun answerOf(request: String, state: String): Map<String, String>? {
            val at = request.split(' ').takeIf { it[0] == "GET" }?.getOrNull(1) ?: return null
            if (at.substringBefore('?') != "/callback") return null
            val q = runCatching { at.substringAfter('?', "").split('&').filter { '=' in it }.associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") } }.getOrNull() ?: return null
            return q.takeIf { it["state"] == state }
        }
        private fun base(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        private fun random() = base(ByteArray(32).also { SecureRandom().nextBytes(it) })
        internal fun challenge(secret: String) = base(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()))
        private fun problem(r: Reply) = runCatching { JSONObject(r.body).let { o -> o.optString("error_description").ifEmpty { o.optString("error") } } }.getOrNull()?.take(120)?.ifEmpty { null } ?: "it answered ${r.code}"
    }
}

/** Talks to a tool server. [key] gives the key for it, a new one when the last was refused. Blocking calls. */
class ToolServer(private val url: String, private val key: (refused: Boolean) -> String) {
    private var session: String? = null; private var version = VERSION; private var open = false; private var last = 0
    private val headers get() = listOfNotNull(session?.let { "Mcp-Session-Id" to it }, "MCP-Protocol-Version" to version).toMap()
    @Synchronized private fun next() = ++last

    private fun ask(method: String, params: JSONObject, begins: Boolean = false): JSONObject {
        val id = next(); val body = JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params)
        var a = Http.json(url, body, (if (begins) emptyMap() else headers) + ("Authorization" to "Bearer ${key(false)}"), id)
        if (a.code == 401) a = Http.json(url, body, (if (begins) emptyMap() else headers) + ("Authorization" to "Bearer ${key(true)}"), id)
        if (a.code == 401) throw SignInNeeded()
        if (a.code != 200) { if (a.code == 404) open = false; throw IOException("${URL(url).host} answered ${a.code}") }
        if (begins) session = a.session
        val o = JSONObject(a.body)
        o.optJSONObject("error")?.let { throw IOException("${URL(url).host}: ${it.optString("message").take(120)}") }
        return o.getJSONObject("result")
    }

    @Synchronized private fun begin() {
        if (open) return
        session = null
        val r = ask("initialize", JSONObject().put("protocolVersion", VERSION).put("capabilities", JSONObject()).put("clientInfo", JSONObject().put("name", "Thunai").put("version", "1.0")), begins = true)
        version = r.optString("protocolVersion").ifEmpty { VERSION }
        Http.json(url, JSONObject().put("jsonrpc", "2.0").put("method", "notifications/initialized"), headers + ("Authorization" to "Bearer ${key(false)}"))
        open = true
    }

    /** The text that [tool] answers with. */
    fun call(tool: String, arguments: JSONObject): String {
        begin()
        val r = ask("tools/call", JSONObject().put("name", tool).put("arguments", arguments))
        val text = r.optJSONArray("content")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("text") } }.orEmpty().joinToString("")
        if (r.optBoolean("isError")) throw IOException("$tool: ${text.take(160)}")
        return text.ifEmpty { r.optJSONObject("structuredContent")?.toString().orEmpty() }
    }

    private companion object { const val VERSION = "2025-06-18" }
}
