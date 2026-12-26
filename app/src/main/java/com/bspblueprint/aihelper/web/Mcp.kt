package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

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
class Access(val client: String, val token: String, val refresh: String?, /** In milliseconds since 1970. */ val until: Long, val tokenAt: String, /** The server's own name for itself. */ val resource: String, /** What the key may be used for, with spaces between. */ val scope: String = "") {
    fun toJson() = JSONObject().put("resource", resource).put("client", client).put("token", token).put("refresh", refresh).put("until", until).put("tokenAt", tokenAt).put("scope", scope)
    companion object { fun fromJson(o: JSONObject) = Access(o.getString("client"), o.getString("token"), o.optString("refresh").takeIf { o.has("refresh") && !o.isNull("refresh") }, o.getLong("until"), o.getString("tokenAt"), o.getString("resource"), o.optString("scope")) }
}

/** The server doesn't take the sign-in any more: someone has to sign in again. */
class SignInNeeded : IOException("the sign-in has ended")

/**
 * Signs in at the maker of a tool server, in the phone's own browser (OAuth 2.1 with PKCE, as the MCP standard describes it). The app never sees a password. It asks for
 * one scope or a few and nothing else, so the key that it gets can't do more. [ours] says which servers may be part of it.
 */
class SignIn(private val server: String, private val app: String, private val ours: (URL) -> Boolean) {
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

    /** Blocks until someone has signed in, on a thread of its own. [open] shows the sign-in page in the browser. Closing [door] ends the wait. */
    fun run(door: ServerSocket, scope: String, open: (String) -> Unit): Access {
        val desk = desk(); val back = "http://localhost:${door.localPort}/callback"
        val client = desk.register?.let { r ->
            val a = Http.json(r, JSONObject().put("client_name", app).put("redirect_uris", JSONArray(listOf(back))).put("grant_types", JSONArray(listOf("authorization_code", "refresh_token"))).put("response_types", JSONArray(listOf("code"))).put("token_endpoint_auth_method", "none").put("application_type", "native").put("scope", scope))
            if (a.code !in 200..201) throw IOException("it doesn't accept this app (${problem(a)})")
            JSONObject(a.body).getString("client_id")
        } ?: throw IOException("it takes no new apps")
        val secret = random(); val state = random()
        open(desk.authorize + (if ('?' in desk.authorize) "&" else "?") + Http.query(mapOf("response_type" to "code", "client_id" to client, "redirect_uri" to back, "scope" to scope, "state" to state, "code_challenge" to challenge(secret), "code_challenge_method" to "S256", "resource" to desk.resource)))
        val code = wait(door, state)
        val a = Http.form(desk.token, mapOf("grant_type" to "authorization_code", "code" to code, "redirect_uri" to back, "client_id" to client, "code_verifier" to secret, "resource" to desk.resource))
        if (a.code != 200) throw IOException("the sign-in wasn't completed (${problem(a)})")
        return access(a.body, client, null, desk.token, desk.resource, scope)
    }

    /** A new key with the old sign-in. */
    fun renew(old: Access): Access {
        val r = old.refresh ?: throw SignInNeeded()
        val a = Http.form(checked(old.tokenAt), mapOf("grant_type" to "refresh_token", "refresh_token" to r, "client_id" to old.client, "resource" to old.resource))
        if (a.code in 400..403) throw SignInNeeded()
        if (a.code != 200) throw IOException("${URL(server).host} answered ${a.code}")
        return access(a.body, old.client, r, old.tokenAt, old.resource, old.scope)
    }

    private fun access(body: String, client: String, refresh: String?, at: String, resource: String, scope: String): Access = JSONObject(body).let { o ->
        Access(client, o.getString("access_token"), o.optString("refresh_token").ifEmpty { refresh }, System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000, at, resource, o.optString("scope").ifEmpty { scope })
    }

    /** The browser comes back to this phone with the code. Anything else that knocks is sent away. */
    private fun wait(door: ServerSocket, state: String): String {
        while (true) door.accept().use { s ->
            s.soTimeout = 5000
            val asked = runCatching { s.getInputStream().bufferedReader().readLine() }.getOrNull()?.split(' ')?.getOrNull(1).orEmpty()
            val q = asked.substringAfter('?', "").split('&').filter { '=' in it }.associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
            val mine = asked.startsWith("/callback") && q["state"] == state
            val good = mine && !q["code"].isNullOrEmpty()
            val page = "<!doctype html><meta name=viewport content='width=device-width'><body style='font:18px sans-serif;padding:2em;line-height:1.5'>" + if (good) "Done. You can go back to $app now." else "Nothing was connected. You can go back to $app and try again."
            runCatching { s.getOutputStream().apply { write("HTTP/1.1 ${if (mine) "200 OK" else "404 Not Found"}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${page.toByteArray().size}\r\nConnection: close\r\n\r\n$page".toByteArray()); flush() } }
            if (good) return q.getValue("code")
            if (mine) throw IOException(if (q["error"] == "access_denied") "it wasn't allowed" else "the sign-in page said: ${(q["error_description"] ?: q["error"]).orEmpty().take(120)}")
        }
    }

    companion object {
        /** Only this phone can knock on it. */
        fun door() = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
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
