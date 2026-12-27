package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E

/** Understands "torch on" and "volume up", and what Android keeps for its own settings, like Wi-Fi. A plain rule, free of Android, in English and Tamil. The phone's side is in [PhoneControl]. */
object PhoneTalk {
    /** A page of Android's settings, for what an app may not switch by itself. */
    enum class Page(val title: String, val tamil: String) {
        Wifi("Wi-Fi", "Wi-Fi"), Bluetooth("Bluetooth", "Bluetooth"), Data("mobile data", "மொபைல் டேட்டா"), Aeroplane("aeroplane mode", "விமான முறை"), Hotspot("the hotspot", "Hotspot"),
        Brightness("the brightness", "திரை வெளிச்சம்"), Location("location", "Location"), Quiet("silent mode and Do Not Disturb", "சைலண்ட் மோட்"), Battery("battery saver", "Battery saver"), Ringtone("the ringtone's volume", "ரிங்டோன் ஒலி"),
    }

    sealed interface Do {
        val tamil: Boolean
        data class Torch(val on: Boolean, override val tamil: Boolean) : Do
        /** [steps] up or down, or to [percent]. */
        data class Volume(val up: Boolean?, val percent: Int?, override val tamil: Boolean) : Do
        data class Mute(val on: Boolean, override val tamil: Boolean) : Do
        data class Open(val page: Page, override val tamil: Boolean) : Do
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"
    private const val THE = "(?:the |my |your |phone'?s? |this |mobile )*"
    private const val PLACE = "(?: (?:on|in|of) (?:my|the|this) (?:phone|mobile)| of the phone)?"
    private const val END = "(?:,? (?:please|now|for me|da|pa|quickly|a bit|a little|a lot|more|some more|again|little|bit))*$"
    private const val ON = "(?:turn on|switch on|turn|put on|enable|activate|start|light(?: up)?|open|on)"
    private const val OFF = "(?:turn off|switch off|put off|disable|deactivate|stop|close|kill|off)"
    private const val TORCH = "(?:torch ?light|torch|flash ?light|flash light|flash|டார்ச்(?: ?லைட்)?|டார்ச்சை|டார்ச்ச|ஃப்ளாஷ் ?லைட்|பிளாஷ் ?லைட்|டார்ச|phone light)"
    private const val TON = "(?:ஆன் ?(?:பண்$W|செய்$W)|ஆன்|on ?(?:பண்$W|செய்$W|pannu$W)|போடு$W|போட்$W|எரிய $W|ஏற்று|podu)"
    private const val TOFF = "(?:ஆஃப் ?(?:பண்$W|செய்$W)|ஆப் ?(?:பண்$W|செய்$W)|ஆஃப்|ஆப்|off ?(?:பண்$W|செய்$W|pannu$W)|அணை$W|நிறுத்$W)"

    private val torchOn = listOf(r("^$POLITE$ON (?:on )?$THE$TORCH(?: on)?$PLACE$END"), r("^$POLITE$THE$TORCH(?: ?light)?,? on$PLACE$END"), r("^$TORCH ?(?:ஐ|ஐத்)? ?$TON$"), r("^${POLITE}i (?:need|want) (?:some |a |the )?(?:light|torch|flash ?light)$END"))
    private val torchOff = listOf(r("^$POLITE$OFF $THE$TORCH$PLACE$END"), r("^${POLITE}turn $THE$TORCH off$PLACE$END"), r("^$POLITE$THE$TORCH,? off$PLACE$END"), r("^$TORCH ?(?:ஐ|ஐத்)? ?$TOFF$"))

    private const val VOL = "(?:(?:media |music |sound |speaker |phone )?(?:volume|sound)|voice|வால்யூம்|வால்யூமை|வால்யூம|ஒலி|ஒலியை|சவுண்ட்|சவுண்டை|சத்தம்|சத்தத்தை|சத்தத்த)"
    private val percent = listOf(
        r("^$POLITE(?:set|make|put|turn|keep|bring|change|increase|decrease|reduce|raise|lower)(?: up| down)? $THE$VOL$PLACE(?: up| down)?(?: to| at| as|=)? ([0-9]{1,3}) ?(?:%|percent|per cent)?$END"), r("^$POLITE$THE$VOL(?: to| at)? ([0-9]{1,3}) ?(?:%|percent|per cent)?$END"),
        r("^$VOL ?(?:ஐ)? ?([0-9]{1,3}) ?(?:%|percent|சதவீத$W|பர்சன்ட்)? ?(?:ஆக|ஆ|க்கு)? ?(?:வை$W|பண்$W|செய்$W|மாத்$W|மாற்$W|set $W)$"),
    )
    private val full = listOf(r("^$POLITE(?:set|make|put|turn|keep|raise|increase)? ?$THE$VOL(?: up)?(?: to| at)? (?:full|max(?:imum)?|the max(?:imum)?|the highest|highest)$END"), r("^$POLITE(?:full|max(?:imum)?) volume$END"), r("^$VOL (?:ஃபுல்|புல்|முழு|full)$W(?: $W){0,2}$"))
    private val up = listOf(
        r("^$POLITE(?:turn up|increase|raise|boost|up|higher|louder) $THE$VOL$PLACE$END"), r("^$POLITE(?:turn|bring|put|take|make)(?: it)? $THE$VOL (?:up|higher|louder)$PLACE$END"), r("^$POLITE$THE$VOL,? (?:up|increase|higher|plus)$END"), r("^$POLITE(?:make it |a bit |much |speak |talk )?louder$END"),
        r("^$VOL ?(?:ஐ)? ?(?:கூட்$W|ஏத்$W|ஏற்$W|அதிக$W|அதிகப்$W|ஜாஸ்தி$W|increase $W|up $W)(?: $W){0,2}$"),
    )
    private val down = listOf(
        r("^$POLITE(?:turn down|decrease|reduce|lower|down|quieter) $THE$VOL$PLACE$END"), r("^$POLITE(?:turn|bring|put|take|make)(?: it)? $THE$VOL (?:down|lower|quieter)$PLACE$END"), r("^$POLITE$THE$VOL,? (?:down|decrease|reduce|lower|low|minus)$END"), r("^$POLITE(?:make it |a bit |much |speak |talk )?(?:quieter|softer)$END"),
        r("^$VOL ?(?:ஐ)? ?(?:குறை$W|குறைச்$W|கம்மி$W|decrease $W|reduce $W|down $W)(?: $W){0,2}$"),
    )
    private val unmute = listOf(r("^${POLITE}(?:un-?mute|turn (?:on )?$THE(?:sound|volume)(?: back)? on|turn on $THE(?:sound|volume)|sound on|turn off mute)(?: $THE(?:phone|sound|volume|media|music|it))?$END"), r("^(?:அன்மியூட்|unmute|அன்ம்யூட்)(?: $W){0,2}$"))
    private val mute = listOf(r("^${POLITE}(?:mute|turn off $THE(?:sound|volume)|turn $THE(?:sound|volume) off|(?:sound|volume) off|(?:sound|volume) mute)(?: $THE(?:phone|sound|volume|media|music|it))?$END"), r("^(?:$VOL ?(?:ஐ)? ?)?(?:மியூட்|mute|ம்யூட்)(?: $W){0,2}$"))

    private val pages = listOf(
        Page.Wifi to "wi-?fi|wifi|வைஃபை|வைபை|வைஃபையை", Page.Bluetooth to "blue ?tooth|ப்ளூடூத்|புளூடூத்", Page.Data to "mobile data|cellular data|data connection|internet|மொபைல் டேட்டா|டேட்டா|இன்டர்நெட்", Page.Aeroplane to "(?:aero|air) ?plane mode|flight mode|ஃப்ளைட் மோட்|ஏரோபிளேன் மோட்|பிளைட் மோட்",
        Page.Hotspot to "(?:mobile |wi-?fi |personal )?hot ?spot|tethering|ஹாட்ஸ்பாட்", Page.Location to "location|gps|லொகேஷன்", Page.Battery to "battery saver|power saver|power saving(?: mode)?|low power mode|பேட்டரி சேவர்",
        Page.Quiet to "(?:silent|vibrate|vibration|quiet)(?: mode)?|do not disturb|dnd|சைலண்ட்(?: மோட்)?|சைலன்ட்(?: மோட்)?|வைப்ரேட்(?: மோட்)?",
    )
    private val setPages = pages.map { (p, w) -> p to listOf(
        r("^$POLITE(?:$ON|$OFF|set|put|connect|disconnect|toggle|switch)(?: on| off| to| to the| it on| it to)? $THE(?:$w)(?: on| off)?$PLACE$END"), r("^$POLITE(?:put|set|keep|switch|make|turn) $THE(?:phone|mobile|it|ringer)? ?(?:on|to|in|into)? ?$THE(?:$w)$END"), r("^$POLITE$THE(?:$w),? (?:on|off)$END"),
        r("^$POLITE(?:open|show(?: me)?|go to|take me to) $THE(?:$w) settings?$PLACE$END"),
        r("^(?:$w) ?(?:ஐ|ஐத்)? ?(?:க்கு |ல )?(?:$TON|$TOFF|மாத்$W|மாற்$W|வை$W)(?: $W)?$"),
    ) } + listOf(
        Page.Brightness to listOf(r("^$POLITE(?:increase|decrease|reduce|raise|lower|turn (?:up|down)|set|change|dim|make|adjust) $THE(?:screen(?:'s)? )?(?:brightness|screen|display)(?: brightness)?(?: up| down| brighter| darker| dimmer| (?:to )?[0-9]{1,3} ?(?:%|percent)?| to (?:full|max|low|minimum|maximum))?$PLACE$END"), r("^$POLITE(?:screen )?brightness (?:up|down|full|low|[0-9]{1,3} ?%?)$END"), r("^(?:ஸ்கிரீன் |திரை )?(?:பிரைட்னஸ்|ப்ரைட்னஸ்|வெளிச்சம்|வெளிச்சத்தை|brightness) ?(?:ஐ)? ?(?:கூட்$W|குறை$W|அதிக$W|கம்மி$W|ஏத்$W)(?: $W){0,2}$")),
        Page.Ringtone to listOf(r("^$POLITE(?:increase|decrease|reduce|raise|lower|turn (?:up|down)|set|change|mute) $THE(?:ring(?:er|tone|ing)?|alarm|notification)s?(?: (?:volume|sound|tone))?(?: up| down| (?:to )?[0-9]{1,3} ?(?:%|percent)?)?$PLACE$END")),
    )

    /** These make it a question about a board or how to do something. */
    private val work = r("$B(?:linux|board|kernel|driver|u-?boot|raspberry|router|laptop|pc|computer|windows|ubuntu|gpio|led|command|code|how|why|what|when|which|correct|translate|app|chip|module|device tree|dts)$E|எப்படி")

    fun wish(question: String): Do? {
        val q = Digits.of(question.trim().trimEnd('.', '!', '?', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " "))
        if (q.length > 80 || work.containsMatchIn(q)) return null
        val ta = q.any { it in '\u0B80'..'\u0BFF' }
        fun on(l: List<Regex>) = l.any { it.containsMatchIn(q) }
        if (on(torchOff)) return Do.Torch(false, ta)
        if (on(torchOn)) return Do.Torch(true, ta)
        if (on(unmute)) return Do.Mute(false, ta)
        if (on(mute)) return Do.Mute(true, ta)
        percent.firstNotNullOfOrNull { it.find(q) }?.let { return Do.Volume(null, it.groupValues[1].toInt().coerceIn(0, 100), ta) }
        if (on(full)) return Do.Volume(null, 100, ta)
        if (on(up)) return Do.Volume(true, null, ta)
        if (on(down)) return Do.Volume(false, null, ta)
        setPages.firstOrNull { (_, l) -> on(l) }?.let { return Do.Open(it.first, ta) }
        return null
    }

    // the ear makes "dot on" of "torch on"
    private const val NEAR = "(?:dots?|touch|tosh|dutch|porch|torque|doch|tort|tortch|tourch|torc|tarch|todge|church|dodge|scorch|thoughts?|taught|tots|torture|touch ?light)"
    private const val TNEAR = "(?:டாட்|டச்|டோர்ச்|தார்ச்|டார்ஜ்|டாச்|டார்க்|டாச்சு)"
    private val near = r("^$POLITE(?:turn |switch |put )?$THE$NEAR (on|off)$END|^$POLITE(?:turn|switch|put) (on|off) $THE$NEAR$END|^$TNEAR ?(?:லைட் ?)?(?:(ஆன்)|(ஆஃப்|ஆப்))(?: ?(?:பண்$W|செய்$W))?$")
    /** "Dot on" says nothing by itself: most likely the torch was meant, so the app asks. True for on. */
    fun nearTorch(question: String): Boolean? = near.find(question.trim().trimEnd('.', '!', '?', ' ').replace(Regex("\\s+"), " "))?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.let { it.equals("on", true) || it == "ஆன்" }

    enum class Result { Done, NoTorch, Busy, Refused, Behind }

    fun torch(on: Boolean, how: Result, tamil: Boolean) = when (how) {
        Result.Done -> if (tamil) (if (on) "டார்ச் எரிகிறது." else "டார்ச்சை அணைத்துவிட்டேன்.") else if (on) "The torch is on." else "The torch is off."
        Result.NoTorch -> if (tamil) "இந்த போனில் டார்ச் இல்லை." else "This phone has no torch."
        Result.Busy -> if (tamil) "வேறு ஒரு app கேமராவைப் பயன்படுத்துகிறது, அதனால் டார்ச்சை மாற்ற முடியவில்லை." else "Another app is using the camera, so I can't switch the torch just now."
        else -> if (tamil) "Android டார்ச்சை மாற்ற விடவில்லை." else "Android didn't let me switch the torch."
    }
    /** [percent] is where the volume is now, or null when it couldn't be changed. */
    fun volume(percent: Int?, tamil: Boolean) = if (percent == null) (if (tamil) "ஒலியை மாற்ற முடியவில்லை." else "Android didn't let me change the volume.") else if (percent == 0) (if (tamil) "ஒலி அணைந்துவிட்டது." else "The sound is off.") else if (tamil) "ஒலி இப்போது $percent%." else "The volume is at $percent%."
    fun muted(on: Boolean, percent: Int?, tamil: Boolean) = if (percent == null) volume(null, tamil) else if (on) (if (tamil) "ஒலியை அணைத்துவிட்டேன். மணியும் அலாரமும் ஒலிக்கும்." else "Muted: videos, music and my voice. Calls and alarms still ring.") else volume(percent, tamil)
    fun open(p: Page, how: Result, tamil: Boolean) = when (how) {
        Result.Done -> if (tamil) "Android இல் ${p.tamil} ஐ app மாற்ற முடியாது. அதற்கான பக்கத்தைத் திறக்கிறேன்." else "Android lets only you change ${p.title}. I'm opening the page for it."
        Result.Behind -> if (tamil) "${p.tamil} ஐ நீங்கள்தான் மாற்ற வேண்டும். Thunai திரையில் இருக்கும்போது கேட்டால் அந்தப் பக்கத்தைத் திறப்பேன்." else "Android lets only you change ${p.title}. Ask me with Thunai on the screen, and I'll open the page for it."
        else -> if (tamil) "${p.tamil} பக்கத்தைத் திறக்க முடியவில்லை." else "Android lets only you change ${p.title}, and I couldn't open the page for it. It is in the phone's settings."
    }
}
