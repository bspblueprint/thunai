package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE

/** Questions about Thunai itself and wishes that it can't fulfil, which a small model answers with something that isn't so. A plain rule, free of Android. */
object Honest {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val NET = "(?:internet|network|wi-?fi|mobile data|data connection|signal)"
    private val online = listOf(
        r("^$POLITE(?:do|does|can|could|will|would|are|is) (?:you|thunai|this app|the app|this|it|i)\\b(?!.*\\b(?:turn|switch|open|check|speed|test|connect(?:ed)?|now)\\b).{0,25}\\b(?:need|needs|require|requires|using|uses?|depends?|work|works|working|run|runs|answer|function|live|help)\\b.{0,30}\\b(?:$NET|online|offline)\\b.{0,25}$"),
        r("^$POLITE(?:are you|is thunai|is this app|is it) (?:fully |completely |an? |really )*(?:offline|online)(?: (?:app|ai|assistant|or online|or offline|only))*$"),
        r("^$POLITE(?:what (?:can|will) (?:you|thunai) (?:do|answer)|what works) (?:when i am |when |while |if )?(?:offline|without (?:the |an )?$NET)$"),
    )
    private val onlineTamil = r("^(?:(?:நீ|துணை|இந்த app|இது|உனக்கு|உனக்கு)\\s*)*(?:இன்டர்நெட்|இணையம்|நெட்|இணைய)[\\p{L}\\p{M}]*(?: இல்லாமல்| இல்லாம| இல்லனா| இல்லேனா)? ?(?:உனக்கு )?(?:வேண்டுமா|வேணுமா|தேவையா|வேலை செய்யுமா|வேலை செய்வாயா|வேலை செய்வியா|வேலை பண்ணுமா|தேவை இல்லையா)[ ?.!]*$")

    private const val APPS = "(?:sms|texts?|messages?|msgs?|whats ?app(?: messages?| chats?)?|e-?mails?|mails?|gmail|inbox|notifications?|telegram)"
    private val reads = r("^$POLITE(?:read(?: out)?|check|show(?: me)?|open and read|tell me|summari[sz]e|go through|are there|do i have|have i got|any|is there|what are|what're) (?:any |my |the |all |me |to me |new |unread |latest |last |recent |today's |out )*$APPS(?: (?:for me|please|now|today|aloud|out|to me|i got|from .{2,25}|in my inbox))*$")

    /** Only the wish: with what it should say, the model writes the text. */
    private val sends = r("^${POLITE}send (?:an? |the |my |one )*(?:new |quick |short )*$APPS(?: (?:to|for) (?:my |the |our )?(?!say|tell|ask|inform)[\\p{L}\\p{N}'.@-]+(?: [\\p{L}\\p{N}'.@-]+)?)?(?: (?:now|please))?$|^${POLITE}send (?:my |the )?(?!me\\b)[\\p{L}'-]+ (?:an? |the )(?:new |quick |short )*$APPS$")

    private val who = r("^$POLITE(?:who are you|what are you|what is your name|what's your name|your name|tell me about yourself|introduce yourself|who (?:made|created|built|developed|trained) (?:you|thunai|this app)|are you (?:chat ?gpt|gemini|gemma|claude|siri|alexa|google(?: assistant)?|an? (?:ai|robot|bot|human|person|real person|llm|language model))|which (?:ai |llm |language )?model (?:are you|do you use|is this|are you using)|what (?:ai |llm |language )?model (?:are you|do you use|is this|are you using)|(?:what|who) is thunai|what does thunai mean)(?: (?:really|exactly|based on|using|called))*$")
    private val whoTamil = r("^(?:நீ|நீங்கள்|நீங்க|உன்|உங்க|உங்கள்|உன்னோட) ?(?:யார்|யாரு|பெயர் என்ன|பேர் என்ன|பேரு என்ன|பெயர்|பேரு)[ ?.!]*$|^துணை என்றால் (?:யார்|என்ன)[ ?.!]*$")
    private val keeps = r("^$POLITE(?:do|does|will|are|is|can) (?:you|thunai|this app|the app|my (?:data|chats?|messages?|notes?|voice|contacts?|calendar)|anyone|someone|google|anybody)\\b.{0,30}\\b(?:stor(?:e|ed|ing)|sav(?:e|ed|ing)|collect(?:ing)?|shar(?:e|ed|ing)|send(?:ing)?|sent|record(?:ing|ed)?|keep(?:ing)?|upload(?:ed|ing)?|see|read|private|safe|secure|listening)\\b.{0,20}\\b(?:data|chats?|messages?|conversations?|information|info|details|voice|anything|everything|private|safe|secure|internet|cloud|servers?|stored|sent|me)\\b.{0,20}$|^$POLITE(?:is|are) (?:my|this|the) (?:data|chats?|conversations?|voice|information|notes?)(?: (?:here|with you))? (?:private|safe|secure|stored|sent|saved|shared).{0,30}$|^$POLITE(?:where|how) (?:do you|is my|are my|does (?:this app|thunai)) (?:store|save|keep|data|chats?|notes?|messages?)\\b.{0,30}$")
    private val moves = r("^$POLITE(?:move|change|shift|reschedule|postpone|prepone|cancel|delete|remove|push|edit|update) (?:my |the |that |this )?(?:[\\p{L}\\p{N}'-]+ ){0,3}?(?:meetings?|appointments?|events?|(?:calendar|schedule) (?:entry|entries)|eye test|blood test|check-?up|interview|dentist|doctor(?:'s)?(?: (?:visit|appointment))?|call with .{2,20}?)(?: (?:on|at|to|from|for|by|until|till|with|today|tomorrow|tonight|in|this|next|and|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b.*)?$")
    private val movesTamil = r("(?:மீட்டிங்|அப்பாயின்ட்மென்ட்|சந்திப்பு|நிகழ்ச்சி)[\\p{L}\\p{M}]* .{0,30}(?:ரத்து|கேன்சல்|மாத்து|மாற்று|தள்ளி|நீக்கு|டெலிட்)")

    /** The whole answer, or null when it is something else. */
    fun answer(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 100 || '\n' in question.trim() || Skills.isWork(q)) return null
        if (onlineTamil.containsMatchIn(q)) return "பெரும்பாலும் இணையம் தேவையில்லை. என் பதில்கள், கணக்கு, நினைவூட்டல், லிஸ்ட், குறிப்புகள் எல்லாம் இந்த போனிலேயே நடக்கின்றன. விலை, வானிலை, செய்திகள், இணையத்தில் தேடுவது, பதிவிறக்கம் ஆகியவற்றுக்கு மட்டுமே இணையம் தேவை."
        if (online.any { it.containsMatchIn(q) }) return "Most things work without the internet: I answer, do sums, set alarms and reminders and keep your lists and notes on this phone. " +
            "I need the internet only for live prices, weather, news and looking things up, for downloads, and for Google's hearing where the phone has no offline pack for it."
        if (r("^(?:உனக்கு|உங்களுக்கு) (?:என்ன|என்னென்ன|என்னவெல்லாம்)(?: எல்லாம்)? தெரியும்$").matches(q)) return Skills.answer("உன்னால் என்ன செய்ய முடியும்")
        if (whoTamil.containsMatchIn(q)) return "நான் துணை, இந்த போனிலேயே இயங்கும் ஒரு உதவியாளர். என் பதில்களை Google உருவாக்கிய Gemma என்ற AI மாடல் எழுதுகிறது."
        if (who.containsMatchIn(q)) return "I'm Thunai, an AI helper that runs on this phone. My answers are written by Gemma, a model that Google made; alarms, lists, sums and prices are the app's own work."
        if (keeps.containsMatchIn(q)) return "Your chats, notes and lists are kept on this phone, and are not sent to a cloud AI. When I look something up, only its search words go to that website. " +
            "If your phone uses Google's hearing online, what you say goes to Google while I listen; Settings › Speech to text shows that."
        if (moves.containsMatchIn(q)) return "I can't move, change or delete what is in your calendar, so nothing has changed. Say \u201copen Calendar\u201d to do it there. I can add a new reminder and read your days out."
        if (movesTamil.containsMatchIn(q)) return "காலண்டரில் உள்ளதை என்னால் மாற்றவோ நீக்கவோ முடியாது, எதுவும் மாறவில்லை. அதை Calendar app இல் செய்யலாம். புதிய நினைவூட்டலைச் சேர்க்கவும், உங்கள் நாளைப் படிக்கவும் என்னால் முடியும்."
        if (sends.containsMatchIn(q)) return "I can't send emails or messages, so nothing has been sent. Tell me what it should say, and I'll write it for you to copy."
        if (reads.containsMatchIn(q)) return Skills.Skill.Messages.says
        return null
    }
}
