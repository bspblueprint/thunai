package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.web.Access
import com.bspblueprint.aihelper.web.Begun
import com.bspblueprint.aihelper.web.Found
import com.bspblueprint.aihelper.web.Web
import com.bspblueprint.aihelper.web.WebQuestion
import kotlinx.coroutines.runBlocking
import com.bspblueprint.aihelper.web.Http
import com.bspblueprint.aihelper.web.KeyBox
import com.bspblueprint.aihelper.web.Sector
import com.bspblueprint.aihelper.web.SignIn
import com.bspblueprint.aihelper.web.SignInNeeded
import com.bspblueprint.aihelper.web.Tickertape
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URL
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Signs in at a small server that behaves as the MCP and OAuth standards say, and reads from it. The real Tickertape isn't asked, and all numbers are made up. */
class TickertapeTest {
    private class Box : KeyBox { var kept: String? = null; override fun load() = kept?.let { Access.fromJson(JSONObject(it)) }; override fun save(a: Access?) { kept = a?.toJson()?.toString() } }

    /** One request to the server below, and its answer. */
    private class Exchange(private val s: Socket) {
        private val input = s.getInputStream().bufferedReader(); private val first = input.readLine().split(' ')
        val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val uri = URI(first[1]); val body = CharArray(headers["content-length"]?.toInt() ?: 0).also { b -> var n = 0; while (n < b.size) n += input.read(b, n, b.size - n) }.concatToString()
        val more = mutableListOf<String>()
        fun say(code: Int, text: String, type: String = "application/json") { val b = text.toByteArray(); s.getOutputStream().apply { write(("HTTP/1.1 $code X\r\nContent-Type: $type\r\nContent-Length: ${b.size}\r\nConnection: close\r\n" + more.joinToString("") { "$it\r\n" } + "\r\n").toByteArray()); write(b); flush() } }
    }
    /** Every test has a small server of its own, on this computer only. */
    private class Server {
        private val door = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1")); private val pages = mutableMapOf<String, (Exchange) -> Unit>(); val port get() = door.localPort
        fun page(path: String, answer: (Exchange) -> Unit) { pages[path] = answer }
        fun start() { Thread { while (!door.isClosed) runCatching { door.accept() }.onSuccess { s -> Thread { s.use { runCatching { val x = Exchange(it); (pages[x.uri.path] ?: { e -> e.say(404, "") })(x) }.onFailure { e -> e.printStackTrace() } } }.start() } }.apply { isDaemon = true }.start() }
        fun stop() = door.close()
    }

    private var challenge = ""; private var token = "key-1"; private var renewed = 0; private var refuse = false; private var events = true; private val asked = mutableListOf<String>(); private var scopes = ""; private var back = ""; private var cuts = 0; private var password: String? = null
    private val server = Server().apply {
        fun fields(s: String) = s.split('&').associate { it.substringBefore('=') to java.net.URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        val me = "http://127.0.0.1:$port"
        page("/.well-known/oauth-protected-resource") { it.say(200, """{"resource":"$me","authorization_servers":["$me/"],"scopes_supported":["market_data","portfolio","trade"]}""") }
        page("/.well-known/oauth-authorization-server") { it.say(200, """{"authorization_endpoint":"$me/authorize","token_endpoint":"$me/token","registration_endpoint":"$me/register"}""") }
        page("/register") { x -> val o = JSONObject(x.body); assertEquals("none", o.getString("token_endpoint_auth_method")); back = o.getJSONArray("redirect_uris").getString(0); x.say(201, if (password == null) """{"client_id":"thunai-1"}""" else """{"client_id":"thunai-1","client_secret":"$password","token_endpoint_auth_method":"client_secret_post"}""") }
        page("/authorize") { x -> val f = fields(x.uri.rawQuery); challenge = f.getValue("code_challenge"); scopes = f.getValue("scope"); assertEquals(back, f["redirect_uri"]); x.say(200, f.getValue("state"), "text/plain") }
        page("/token") { x ->
            // no internet: the connection breaks off without an answer
            if (cuts > 0) { cuts--; return@page }
            val f = fields(x.body)
            if (password != null && f["client_secret"] != password) return@page x.say(401, """{"error":"invalid_client"}""")
            if (f["grant_type"] == "refresh_token") { if (f["refresh_token"] != "again") x.say(400, """{"error":"invalid_grant"}""") else { renewed++; token = "key-2"; x.say(200, """{"access_token":"key-2","expires_in":3600}""") } }
            else if (f["code"] == "abc" && SignIn.challenge(f.getValue("code_verifier")) == challenge && f["resource"] == me) x.say(200, """{"access_token":"key-1","refresh_token":"again","expires_in":3600}""")
            else x.say(400, """{"error":"invalid_grant"}""")
        }
        page("/mcp") { x ->
            val o = JSONObject(x.body)
            if (refuse || x.headers["authorization"] != "Bearer $token") return@page x.say(401, "")
            if (!o.has("id")) return@page x.say(202, "")
            val result = if (o.getString("method") == "initialize") JSONObject().put("protocolVersion", "2025-06-18").also { x.more += "Mcp-Session-Id: s1" }
            else {
                assertEquals("s1", x.headers["mcp-session-id"]); val p = o.getJSONObject("params"); asked += p.toString()
                JSONObject().put("content", JSONArray().put(JSONObject().put("type", "text").put("text", answer(p.getString("name"), p.getJSONObject("arguments")))))
            }
            val body = JSONObject().put("jsonrpc", "2.0").put("id", o.getInt("id")).put("result", result).toString()
            if (events) x.say(200, "event: message\ndata: {\"jsonrpc\":\"2.0\",\"method\":\"notifications/progress\"}\n\nevent: message\ndata: $body\n\n", "text/event-stream") else x.say(200, body)
        }
        start()
    }
    private val box = Box()
    private fun tape(ours: (URL) -> Boolean = { it.host == "127.0.0.1" }) = Tickertape(box, "http://127.0.0.1:${server.port}/mcp", "intent://open", ours)
    @After fun stop() = server.stop()

    /** The phone's browser: opens the page, and comes back with [code]. What it shows then is in [shown]. */
    private fun browser(page: String, code: String = "code=abc", state: String? = null) {
        Thread { val s = Http.get(page).body; runCatching { Http.get("$back".replace("localhost", "127.0.0.1").replace("/callback", "/favicon.ico")) }; shown.put(runCatching { Http.get("${back.replace("localhost", "127.0.0.1")}?$code&state=${state ?: s}").body }.getOrDefault("nothing")) }.start()
    }
    private val shown = LinkedBlockingQueue<String>()
    private fun page() = shown.poll(5, TimeUnit.SECONDS).orEmpty()
    private fun Tickertape.connect(d: ServerSocket, mine: Boolean = false, wait: Long = 10_000, open: (String) -> Unit) { val (b, page) = begin(d.localPort, mine, wait); open(page); finish(d, b) }
    private fun signedIn(mine: Boolean = false) = tape().also { t -> SignIn.door().use { d -> t.connect(d, mine) { browser(it) } } }

    // ---------------- lists, filtered and sorted ----------------

    /** What the chat would show for [q], after the [earlier] questions, with this account. */
    private fun ask(t: Tickertape, q: String, vararg earlier: String): Found {
        Web.tickertape = t; val l = WebQuestion.of(q, earlier.toList()); assertTrue(q, l != null && l.live)
        return runBlocking { Web.find(l!!) }!!
    }
    private fun sent(tool: String) = asked.map(::JSONObject).filter { it.getString("name") == tool }.map { it.getJSONObject("arguments") }

    @Test fun sortsAndFiltersTheMarket() {
        val t = signedIn()
        val f = ask(t, "IT stocks with P/E below 25 sorted by ROE")
        sent("in_screen_stocks_read").last().let { a ->
            assertEquals("Nifty 500", a.getString("universe")); assertEquals("roe", a.getString("sortBy")); assertEquals(-1, a.getInt("sortOrder"))
            val m = JSONObject(a.getString("match")); assertEquals(25, m.getJSONObject("ttmPe").getInt("l")); assertTrue(m.getJSONArray("subindustry").toString().contains("ISC"))
            val shown = a.getJSONArray("project").let { p -> (0 until p.length()).map { p.getString(it) } }; m.keys().forEach { assertTrue("what is matched must be shown: $it", it in shown) }
        }
        assertTrue(f.text, f.text.contains("1. Infosys (INFY): ROE 30.0%, P/E 20.0, price ₹1,000.00")); assertTrue(f.text, "2. XY Bank (XYBANK): ROE 15.0%, price ₹100.00" in f.text); assertEquals(listOf("Tickertape"), f.from)
        assertFalse("the question itself isn't sent", asked.any { "sorted" in it })
        ask(t, "and only the large caps", "IT stocks with P/E below 25 sorted by ROE")
        sent("in_screen_stocks_read").last().let { a -> assertEquals("roe", a.getString("sortBy")); assertEquals(100_000, JSONObject(a.getString("match")).getJSONObject("mrktCapf").getInt("g")) }
    }

    @Test fun sortsTheOwnersSharesOnThePhone() {
        val t = signedIn(mine = true)
        val f = ask(t, "sort my stocks by gain")
        // INFY: 12 bought at 1,234.50 are 1,000 now. XY: 3 bought at 50 are 100 now
        assertTrue(f.text, f.text.contains("1. XY Bank (XYBANK): gain since you bought +100.0%, price ₹100.00")); assertTrue(f.text, "2. Infosys (INFY): gain since you bought -19.0%" in f.text)
        assertTrue(ask(t, "which of my stocks are in loss").text.let { "Infosys" in it && "XY Bank" !in it })
        assertFalse("how many there are and what was paid stay on the phone", sent("in_screen_stocks_read").any { "1234" in it.toString() || "quantity" in it.toString() })
    }

    @Test fun readsTheWatchlistSavedScreensAndWarnings() {
        val t = signedIn(mine = true)
        assertTrue(ask(t, "sort my watchlist by P/E").text.contains("Infosys (INFY)"))
        assertTrue(ask(t, "show my saved screens").text.contains("1. Cheap tech"))
        ask(t, "run my cheap tech screen")
        sent("in_screen_stocks_read").last().let { a -> assertEquals("mrktCapf", a.getString("sortBy")); assertEquals(20, JSONObject(a.getString("match")).getJSONObject("ttmPe").getInt("l")) }
        assertTrue(ask(t, "any red flags in my stocks").text.contains("Additional Surveillance: XYBANK (2% of your money)"))
        assertTrue(ask(t, "how diversified are my stocks").text.contains("at 55; its users' score is 41"))
        assertTrue(ask(t, "sector split of my portfolio").text.contains("- Financials: 60.0%"))
        ask(t, "peers of Infosys").let { f -> assertTrue(f.text, "The lowest P/E is TCS's, 17.0." in f.text); assertEquals(listOf("TCS", "17.0", "–", "–"), f.table!!.rows.single()) }
        assertTrue(ask(t, "Infosys dividend history").text.contains("27 May 2026: ₹8 a share (final)"))
        ask(t, "scorecard of Infosys").text.let { assertTrue(it, "P/E 20.0 (its industry 21.0)" in it); assertTrue(it, "Red flags: Stock is in GSM list." in it) }
    }

    @Test fun answersThePortfolioQuestions() {
        val t = signedIn(mine = true)
        ask(t, "What's the forecast for my portfolio?").let { f -> assertTrue(f.text, "for 2 of your 3 holdings (90.0% of your money): ₹12,300 today, ₹13,470 forecast, +9.5%" in f.text); assertEquals(listOf("All of these", "₹12,300", "₹13,470", "+9.5%"), f.table!!.rows.last()) }
        ask(t, "Which of my IN stocks are underperforming?").let { f -> assertTrue(f.text, "Below what you paid, 1 of 2: Infosys -19.0%" in f.text); assertEquals("Infosys", f.table!!.rows.first()[0]) }
        ask(t, "How concentrated is my IN stock portfolio?").let { f -> assertTrue(f.text, "Your biggest holding is Infosys, 97.6% of your money." in f.text); assertEquals(listOf("XY Bank", "₹300", "2.4%"), f.table!!.rows.last()) }
        assertFalse("nothing but the request is sent", listOf("pf_stocks_forecast_read", "pf_stocks_performance_detail_read", "pf_stocks_composition_detail_read").any { n -> sent(n).any { it.length() > 0 } })
    }

    @Test fun showsTheClosestWhenNothingPasses() {
        val t = signedIn()
        val f = ask(t, "IT stocks with P/E below 1")
        assertTrue(f.text, "nothing in the Nifty 500 passes." in f.text); assertTrue(f.text, "Closest on P/E:\n1. Infosys (INFY): P/E 20.0, price ₹1,000.00" in f.text)
        assertEquals("then what is above the number is asked for, lowest first", 1 to 1, sent("in_screen_stocks_read").last().let { JSONObject(it.getString("match")).getJSONObject("ttmPe").getInt("g") to it.getInt("sortOrder") })
    }

    @Test fun withoutLeaveTheOwnersThingsAreNotAsked() {
        val t = signedIn()
        assertTrue(ask(t, "show my saved screens").text.contains("Connect, with my stocks")); assertTrue(ask(t, "sort my watchlist by ROE").text.contains("Connect, with my stocks"))
        assertTrue(sent("wl_list_read").isEmpty() && sent("screener_saved_read").isEmpty())
        assertTrue(ask(t, "what's the forecast for my portfolio").text.contains("Connect, with my stocks")); assertTrue(sent("pf_stocks_forecast_read").isEmpty())
    }

    private fun answer(tool: String, a: JSONObject) = when (tool) {
        "in_resolve_sid_read" -> "id:INFY|isin:X1|exchange:NSE|nseTicker:INFY|assetType:stock"
        "wl_list_read" -> """{"success":true,"data":[{"title":"Watching","constituents":[{"assetId":"INFY"},{"assetId":"XY"}]}]}"""
        "screener_saved_read" -> """[{"title":"Cheap tech","query":{"match":{"ttmPe":{"g":0,"l":20}},"project":["ttmPe"],"sortBy":"mrktCapf","sortOrder":-1}}]"""
        "pf_stocks_redflags_read" -> """{"redflags":[{"name":"Additional Surveillance","count":1,"weight":2,"constituents":[{"ticker":"XYBANK"}]}]}"""
        "pf_stocks_diversification_read" -> """{"available":true,"communityDivScore":41.4,"userDivScore":55,"marketCapComposition":[{"marketCapLabel":"Largecap","userWeight":80}]}"""
        "pf_portfolio_sector_exposure_read" -> """{"breakdown":[{"name":"Financials","weightPct":60},{"name":"Information Technology","weightPct":40}]}"""
        "in_stock_ownership_read" -> """{"peers":[{"name":"Tata Consultancy Services Ltd","ticker":"TCS","ratios":{"ttmPe":17}}]}"""
        "in_stock_corporate_read" -> """{"upcoming":[],"past":[{"dividend":8,"exDate":"2026-05-27T00:00:00.000Z","subType":"Final"}]}"""
        "pf_stocks_holdings_read" -> """{"securities":[{"sid":"INFY","name":"Infosys Limited","ticker":"INFY","exchange":"NSE","sector":"Information Technology","subSector":"IT Services & Consulting","marketCap":"Largecap","quantity":12,"averagePrice":1234.5},{"sid":"XY","name":"XY Bank Ltd","ticker":"XYBANK","exchange":"NSE","sector":"Financials","subSector":"Private Banks","marketCap":"Smallcap","quantity":3,"averagePrice":50}]}"""
        "pf_stocks_forecast_read" -> """{"forecastAvailable":true,"totalStocksCount":3,"availableStockForecastsWeight":90,"constituents":{"securities":[{"name":"Infosys Limited","ticker":"INFY","currentValue":12000,"forecastedValue":13200},{"name":"XY Bank Ltd","ticker":"XYBANK","currentValue":300,"forecastedValue":270},{"name":"Some Gold ETF","ticker":"SOMEGOLD","currentValue":1000,"forecastedValue":"NA"}]}}"""
        "pf_stocks_performance_detail_read" -> """{"securities":[{"sid":"INFY","ticker":"INFY","name":"Infosys Limited","returnPct":-19},{"sid":"XY","ticker":"XYBANK","name":"XY Bank Ltd","returnPct":100}]}"""
        "pf_stocks_composition_detail_read" -> """{"securities":[{"ticker":"INFY","name":"Infosys Limited","currentValue":12000,"weight":97.6},{"ticker":"XYBANK","name":"XY Bank Ltd","currentValue":300,"weight":2.4}],"bySector":[{"name":"Information Technology","sharePct":97.6},{"name":"Financials","sharePct":2.4}]}"""
        "in_screen_stocks_read" -> if (a.optString("match").let { it.isNotEmpty() && JSONObject(it).optJSONObject("ttmPe")?.optInt("l") == 1 }) """{"results":[],"stats":{"count":0}}""" else """{"results":[{"sid":"INFY","ticker":"INFY","name":"Infosys Limited","metrics":{"subindustry":"IT Services & Consulting","indpe":21,"lastPrice":1000,"mrktCapf":400000,"roe":30,"5Yroe":29,"roce":38,"5YrevChg":12,"epsGwth":11,"dbtEqt":0.1,"aint":90,"ttmPe":20,"pbr":6,"pePremSi":-15,"promShrPled":0,"breco":55,"totalAnalysts":36,"divDps":3}},{"sid":"XY","ticker":"XYBANK","name":"XY Bank Ltd","metrics":{"subindustry":"Private Banks","lastPrice":100,"roe":15,"ttmPe":null}}],"stats":{"count":2}}"""
        "in_stock_financials_read" -> if (a.getJSONObject("income").getString("period") == "annual") JSONArray((2021..2026).map { JSONObject("""{"displayPeriod":"FY $it","endDate":"$it-03-31T00:00:00.000Z","incTrev":${1000 + (it - 2021) * 100},"incNinc":${100 + (it - 2021) * 20},"incEps":${40 + (it - 2021) * 2}}""") } + JSONObject("""{"displayPeriod":"TTM","endDate":"","incEps":50,"incNinc":210}""")).toString()
            else JSONArray(listOf("2025-09-30" to 100, "2025-12-31" to 101, "2026-03-31" to 99, "2026-06-30" to 90, "2026-09-30" to 81).map { (d, v) -> JSONObject("""{"endDate":"${d}T00:00:00.000Z","qIncNinc":$v}""") }).toString()
        else -> """{"scorecard":[{"name":"Growth","type":"score","elements":[{"title":"Revenue","flag":null}]},{"name":"Red flags","type":"redFlag","elements":[{"title":"ASM","flag":"High","description":"Stock is not in ASM list"},{"title":"GSM","flag":"Low","description":"Stock is in GSM list"}]}]}"""
    }

    @Test fun signsInAndReads() {
        val t = signedIn(); assertTrue(t.connected); assertEquals("nothing but market data is asked for", "market_data", scopes); assertTrue(box.kept!!.contains("key-1"))
        for (e in listOf(true, false)) { events = e
            val r = t.search(Sector.It, 1000.0); assertEquals(listOf("Infosys", "XY Bank"), r.map { it.company.name }); assertEquals("INFY.NS", r[0].company.yahoo); assertEquals(55.0 to 36, r[0].brokers)
            val f = t.years(r[0]); assertEquals(listOf(20.0, 50.0, 30.0, 0.1, 12.0), listOf(f.pe, f.epsNow, f.roe, f.debtToEquity, f.sales5)); assertEquals("Mar 2026" to 200.0, f.profit.entries.last().toPair()); assertEquals(6, f.eps.size); assertEquals(14.87, f.profit5!!, 0.01); assertEquals("Sep 2026", f.quarter); assertEquals(-19.0, f.quarterProfit!!, 0.01); assertFalse(f.lender); assertFalse(f.oneOff)
            assertTrue(r[1].numbers.lender); assertNull(r[1].numbers.pe); assertEquals(listOf("Stock is in GSM list"), t.warnings(r[0]))
        }
        JSONObject(JSONObject(asked.first()).getJSONObject("arguments").getString("match")).let { m -> assertEquals(1000, m.getJSONObject("lastPrice").getInt("l")); m.keys().forEach { k -> assertTrue("what is matched must be shown: $k", k in Tickertape.FIELDS) } }
        // the next time the app opens
        assertTrue(tape().connected); assertEquals(2, tape().search(Sector.It, null).size)
    }

    @Test fun nothingThatWritesCanBeCalled() {
        val t = signedIn()
        for (tool in listOf("us_trade_place_write", "us_trade_cancel_write", "wl_write", "screener_manage_write", "pf_stocks_holdings_read", "in_stock_search_read; us_trade_place_write")) try { t.read(tool, JSONObject()); fail(tool) } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("only read")) }
        assertTrue(asked.isEmpty()); assertTrue(Tickertape.READS.all { it.startsWith("in_") && it.endsWith("_read") }); assertTrue((Tickertape.READS + Tickertape.MINE).all { it.endsWith("_read") && "trade" !in it })
        assertEquals("what is the owner's own", setOf("pf_stocks_holdings_read", "pf_stocks_redflags_read", "pf_stocks_diversification_read", "pf_portfolio_sector_exposure_read", "pf_stocks_forecast_read", "pf_stocks_performance_detail_read", "pf_stocks_composition_detail_read", "wl_list_read", "screener_saved_read"), Tickertape.MINE)
        // nor when it may read the owner's shares
        val all = signedIn(mine = true); for (tool in listOf("us_trade_place_write", "wl_write", "pf_user_brokers_read")) try { all.read(tool, JSONObject()); fail(tool) } catch (e: IllegalArgumentException) { }
    }

    @Test fun readsTheOwnersSharesOnlyWhenAllowed() {
        assertFalse(signedIn().seesMine)
        val t = signedIn(mine = true); assertTrue(t.seesMine); assertEquals("trades are never asked for", "market_data portfolio", scopes); assertTrue("also the next time", tape().seesMine)
        val mine = t.mine(); assertEquals(listOf("INFY", "XYBANK"), mine.map { it.company.symbol }); assertEquals(12.0, mine[0].shares, 0.0)
        val rows = t.numbers(mine); assertEquals(setOf("INFY", "XY"), rows.keys); t.years(rows.getValue("INFY")).let { assertEquals(81.0, it.quarterNow!!, 0.0); assertEquals(-19.0, it.quarterProfit!!, 0.01) }
        assertTrue(asked.any { "\"sids\":[\"INFY\",\"XY\"]" in it }); assertFalse("how many there are isn't sent back", asked.any { "quantity" in it || "1234" in it })
        t.disconnect(); assertFalse(t.seesMine)
    }

    @Test fun anOldKeyIsRenewedAndALostSignInIsTold() {
        val t = signedIn(); token = "key-2"
        assertEquals("the server forgot the first key", 2, t.search(Sector.It, null).size); assertEquals(1, renewed); assertTrue(box.kept!!.contains("key-2")); assertTrue("the old one is still good", box.kept!!.contains("again"))
        refuse = true; try { t.search(Sector.It, null); fail() } catch (e: SignInNeeded) { }
        refuse = false; box.save(Access("c", "x", "gone", 0, "http://127.0.0.1:${server.port}/token", "r"))
        val late = tape(); try { late.search(Sector.It, null); fail() } catch (e: SignInNeeded) { }; assertFalse(late.connected); assertNull(box.kept)
    }

    @Test fun aSignInThatGoesWrongConnectsNothing() {
        fun tries(ours: (URL) -> Boolean = { it.host == "127.0.0.1" }, open: (String) -> Unit): String = tape(ours).let { t -> SignIn.door().use { d -> try { t.connect(d, wait = 1500, open = open); fail(); "" } catch (e: IOException) { assertFalse(t.connected); assertNull(box.kept); e.message.orEmpty() } } }
        assertEquals("it wasn't allowed", tries { browser(it, "error=access_denied") }); assertTrue("wasn't connected" in page())
        assertTrue(tries { browser(it, "code=wrong") }.startsWith("the sign-in wasn't completed")); page().let { assertTrue(it, "wasn't connected" in it); assertFalse("the page can't say that all is well before the key is here", "is connected" in it) }
        tries { browser(it, state = "someone else's") }; assertTrue("Nothing is here" in page()) // is ignored, and nobody else comes
        assertEquals("the sign-in led to another site", tries({ false }) { fail("no page is opened") })
    }

    @Test fun thePageSaysConnectedOnlyWithTheKey() {
        val t = signedIn(); assertTrue(t.connected)
        page().let { assertTrue(it, "Tickertape is connected" in it && "intent://open" in it && "replaceState" in it); assertFalse("the code isn't shown", "abc" in it) }
    }

    /** What Android 15 does to an app behind the browser: the browser reaches it, but it reaches nobody. */
    @Test fun withoutInternetTheKeyIsFetchedLater() {
        // OkHttp-like clients try once more by themselves, so more than twice
        cuts = 12
        val t = signedIn(); assertTrue(t.connected); assertEquals(0, cuts)
        page().let { assertTrue(it, "Go back to Thunai now, and it finishes there" in it); assertFalse("is connected" in it) }
    }

    @Test fun aSignInGoesOnAfterTheAppWasEnded() {
        // the first app: begins, is ended, and leaves only the locked file
        val (kept, page) = SignIn.door().use { d -> tape().begin(d.localPort, true).let { (b, p) -> b.toJson().toString() to p } }
        assertFalse(box.kept.orEmpty().contains("key"))
        val b = Begun.fromJson(JSONObject(kept)); val t = tape(); assertFalse(t.connected)
        // the browser finds nobody at first; its page is loaded once more when the app is back
        val state = Http.get(page).body; val address = "http://127.0.0.1:${b.port}/callback?code=abc&state=$state"
        try { Http.get(address); fail() } catch (e: ConnectException) { }
        SignIn.door(b.port).use { d -> Thread { shown.put(Http.get(address).body) }.start(); t.finish(d, b) }
        assertTrue(t.connected); assertTrue(t.seesMine); assertTrue("is connected" in page())
    }

    @Test fun connectionsThatBringNothingHoldNobodyUp() {
        val t = tape(); val idle = mutableListOf<Socket>(); val began = System.nanoTime()
        SignIn.door().use { d -> t.connect(d) { page -> repeat(4) { idle += Socket("127.0.0.1", d.localPort) }; idle[0].getOutputStream().write("GET /callback?code=%zz&state=% HTTP/1.1\r\n\r\n".toByteArray()); browser(page) } }
        idle.forEach { it.close() }
        assertTrue(t.connected); assertTrue("browsers open connections that they don't use", System.nanoTime() - began < 4_000_000_000)
    }

    @Test fun onlyTheAnswerToThisSignInCounts() {
        assertEquals("x y", SignIn.answerOf("GET /callback?code=x%20y&state=s HTTP/1.1", "s")!!["code"])
        for (r in listOf("GET /callback?code=x&state=t HTTP/1.1", "GET /callback?code=x HTTP/1.1", "GET /callbacks?code=x&state=s HTTP/1.1", "POST /callback?code=x&state=s HTTP/1.1", "GET /callback?code=%zz&state=s HTTP/1.1", "GET /callback HTTP/1.1", "", "GET")) assertNull(r, SignIn.answerOf(r, "s"))
    }

    @Test fun cancelledWhileTheKeyIsFetched() {
        val t = tape(); cuts = 1000; val d = SignIn.door()
        try { t.connect(d) { browser(it); Thread { Thread.sleep(1500); d.close() }.start() }; fail() } catch (e: IOException) { }
        assertFalse(t.connected); assertNull(box.kept)
    }

    /** Some servers give each app a password of its own, though it asked for none. */
    @Test fun anAppPasswordIsSentWhenTheServerGaveOne() {
        password = "app-password"; val t = signedIn(); assertTrue(t.connected)
        token = "key-2"; assertEquals(2, t.search(Sector.It, null).size); assertEquals("also for a new key", 1, renewed)
    }
}
