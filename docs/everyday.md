# Everyday things

[Back to the README](../README.md)

What Thunai does on the phone and with your day. Nearly all of it is done by plain rules in the code and works without internet.

## Your day and the morning brief

Ask "what's my day?", "what's on my calendar tomorrow?", "do I have a meeting on Friday?", or "இன்னைக்கு என்ன மீட்டிங் இருக்கு", typed or spoken, offline. And each morning as a notification, if you switch it on.

`phone/CalendarTalk.kt` understands which day is asked for, `phone/DayCalendar.kt` reads that day from the phone's calendars, and `phone/DayBrief.kt` puts it into a few short sentences: whole days, then the events by their time, each with its place. Declined and cancelled events, calendars that are hidden in the calendar app, and the second copy of an event that is in two calendars are left out. Up to six events are named; then it says how many more there are. No model has a part in this, so no event, time or name can be made up.

The names of events can come from anyone who sends an invitation. They are only read out: the model gets neither the question nor the answer, also not for later questions in the same chat. What points back to them ("is that all?") gets an answer of the app. They stay in that chat on the phone. Nothing from the calendar is sent or logged, and a Tamil voice that needs the internet isn't used for it.

**Each morning** (`Morning.kt`, Settings › Morning brief, off at first, 7:30 AM until you change it): Android wakes the app at that time, without the models, and it reads the calendar then and shows a notification. A tap opens Thunai, which reads the calendar once more and the brief aloud. It never speaks by itself. A locked phone that hides private notifications only shows that the brief is ready. It is planned again after a restart (once the phone is unlocked), an update of the app, and a changed clock. If its time was missed, it comes up to four hours later, at the latest when Thunai is opened.

| | How punctual |
|---|---|
| Android 11 and older | at the minute |
| Android 12 and newer | within a minute or two, by a detour (`MorningTime.wake`): to the minute would need a permission meant for alarm clocks, which Thunai doesn't ask for. If Android's battery saving gets in the way, later, or when the phone is picked up. |
| Realme, Oppo and OnePlus | only if the phone's own battery settings let Thunai start by itself and work in the background. Settings › Morning brief says where. |

If Android shows no Google calendar, Thunai says so and never calls the day free: in the Google Calendar app, "Share Google Calendar data with other apps" (Settings, General) must be on.

The self-test asks five questions about this, with made-up events. It doesn't read your calendar.

## Alarms and timers

Say "set an alarm for 6 AM", "wake me up every weekday at 6:30 AM to go for a walk", "set a timer for 10 minutes", or the same in Tamil ("காலை 6 மணிக்கு அலாரம் வை"), typed or spoken. They go into the phone's own Clock app, which rings them. If the time isn't clear ("6"), Thunai asks: morning or evening? It says exactly what was set, and "set" only when Android shows the alarm. Android's Clock app takes a single alarm only for the next 24 hours, so for a later day Thunai offers a reminder in the calendar. No model is needed.

"Turn off the 6 AM alarm", "clear the alarm 7 AM tomorrow" or "காலை 7 மணி அலாரத்தை ஆஃப் பண்ணு" turns an alarm off in the Clock app, which then comes to the front. Without a time, Thunai asks about the next one. The Clock app turns off only the next ring at that time (within 24 hours), so another day is asked about, and a repeating alarm stays on for its other days. The Clock app doesn't answer, so Thunai says "turned off" only when the alarm was the next one Android showed and it is gone afterwards; otherwise it says what it couldn't check. Changing and snoozing alarms, stopping timers and turning off all of them at once are done in the Clock app. Google's Clock app was tried on virtual phones; other makers' clocks, such as Realme's, weren't.

## Tasks and reminders

Say "remind me to call the bank tomorrow at 5 PM", "add a task to buy milk on Monday", or "நாளை காலை 9 மணிக்கு பால் வாங்க நினைவூட்டு". They go into the phone's Google calendar, and the calendar app reminds you at the time. Android asks for the calendar the first time. If no Google calendar is on the phone, Thunai adds nothing, says so and offers to open Google Calendar: being signed in to Google isn't enough. In the Google Calendar app, "Share Google Calendar data with other apps" (Settings, General) must be on, and Calendar sync for the account. A task in a Google calendar goes to your Google account when the phone syncs, like anything else in it.

## Lists, sums, calls and more

Ask "what's next?", "what's on this week?", "am I free at 5?", "add milk to my shopping list", "EMI for 5 lakh at 9% for 5 years", "torch on", "call Ravi", in English and Tamil.

Each of these is understood by plain rules in `daily/`, done in code, and answered at once. No model has a part in it, so no number, name or event can be made up, and it works while the model is still being loaded.

- **Your calendar** (`DayTalk.kt`): what is next, a week, the weekend, and whether you are free at a time, in a part of the day, or from one time to another. It only reads. "At 5" without morning or evening means 5 PM, and the answer always says the time and the day it looked at. All-day events are named, but don't make you busy. "When is my eye test?" and "where is the team meeting?" look for that name in the next 60 days (`EventTalk.kt`), after what you asked Thunai to remember. Android isn't asked for the calendar for this: without its permission, only the notes are searched. "Schedule a meeting with the team tomorrow at 3 PM" adds an event to your own calendar and invites nobody. Thunai can't move or delete events, and says so.
- **Lists** (`ListTalk.kt`, `Lists.kt`): "add milk and eggs to my shopping list", "what's on my list?", "take milk off", "is milk on my list?", "we ran out of milk". What is on it already isn't offered again. Any name makes a list, and "create a list called travel" makes an empty one. Right after a list was talked about, "what's in it now?" and "remove bread" are enough. The page Lists in the side menu shows them, to tick things off in a shop. A whole list is emptied only after a yes.
- **Sums** (`DailySums.kt`): the monthly payment of a loan, a bill split among friends, a discount or GST, units (also sovereigns, cents and grounds), and the days between two dates. A SIP, a fixed deposit and a recurring deposit ("SIP of 5000 per month for 10 years at 12%"): the answer says how the interest was counted, and that a market promises no return. "When is Diwali?" and "how many days to Pongal?" go by the Tamil Nadu government's holidays for 2027, in `DailySums.kt`; for a year that isn't there yet, nothing is made up. Add each new year's days there.
- **Tables** (`TableTalk.kt`): a loan month by month until it is closed, from the balance, the yearly rate and the EMI or the number of years ("make principal and interest every month till loan closure"), or year by year; the EMI for several terms side by side; a SIP, a deposit, simple and compound interest year by year; a times table; and a list of amounts with its total. "Show it in a table" after such an answer works too. The interest of each month is a twelfth of the yearly rate on what is still owed, in whole rupees, so a bank that counts by the day differs a little. Extra and part payments aren't counted yet. When another table is asked for, the model writes it, the chat draws it (`MarkdownTables.kt`), and a line under it says that its figures weren't checked.
- **The phone** (`PhoneTalk.kt`, `PhoneControl.kt`): the torch and the volume. "Dot on" is most likely "torch on" misheard, so Thunai asks. Android lets only you switch Wi-Fi, Bluetooth, mobile data, the brightness and silent mode: Thunai says so and opens the page for it.
- **Calls** (`CallTalk.kt`, `Contacts.kt`): "call Ravi" finds the contact and opens the phone's dialer with the number. You press the call button: Thunai never calls or sends anything by itself. If several people or numbers fit, or the name only sounds alike, it asks. Android asks for the contacts the first time you say a name, after Thunai has said why.
- **Short forms** (`commands/Terms.kt`): "what is DMA?" and "full form of BSP" are answered from a list of about 85, for embedded work, money and everyday life. Gemma makes such things up. With another question about one of them, its full form goes to the model. One line each, to add more.
- **The time elsewhere** (`phone/WorldTime.kt`): "what time is it in London?", from the phone's own table of time zones.
- **About Thunai** (`Honest.kt`): who it is, what is kept where, what works without the internet, and what it can't do (read or send messages, change the calendar).
- **What it can do** (`Skills.kt`): "can you access my alarms?" gets a true answer and an example. A question to the model about such things carries one line about it, and no other question does. If the model still says that it has no access to your list, or that it has added something, the app's own answer takes the place of that sentence before you see it (`agent/Claims.kt`).

What is in the calendar, the lists and the contacts isn't shown to the model, sent, logged or spoken by a voice that needs the internet. What was asked about them doesn't go into a later web search either.

**In your own words** (`agent/Agent.kt`): "we ran out of milk", "it's too dark here", "I must be up by 6 AM tomorrow", "the car is on level 2, help me find it later", "tell me my plans every morning at 7". When no rule knows a sentence, but it sounds like something the app can do, Gemma picks one of the app's own actions and writes it as one short line, such as `add: milk`. It does nothing itself. The code checks the line: each name, thing and number must be in your sentence, and the time is read from your own words. What only looks (the calendar, a list) is shown at once. Before anything is changed, Thunai asks: "Should I add milk to your shopping list?" A note is kept in your own words, never in the model's. If a time is missing, it asks for that. Two requests in one sentence are split by a rule (`agent/Jobs.kt`), or by Gemma.

Measured with Gemma 4 E2B on a server, at temperature 0: of 140 such sentences, 126 led to the right question or answer, and the others to an ordinary answer, a further question or a wrong offer, which a "no" ends. None of 105 other sentences ("I bought a new car", "Correct this: remind me call bank", "I run every morning at 6") started anything. 60 of the 140 were new to the model's instructions when these were chosen. A rule lets most questions pass without asking Gemma first, so they are as quick as before; for the rest it takes the model a line of about 20 tokens to read. LFM2.5-350M got only 15 of 65 right, so it isn't used. On phones where llama.cpp runs Gemma, the examples (about 1,060 tokens) are read once per version of the app, while nobody waits, and kept in a file; until then, only the rules work. Notes, files, events, contacts and web pages never go into this step.

After midnight, until 4 AM, "tomorrow at 7" can mean the morning that is about to come. When both are still ahead, Thunai asks which one, with the dates.

## What you ask it to remember

Say "remember that my exam is on 12 March", and weeks later "when is my exam?", typed or spoken, in English or Tamil. "What did I ask you to remember?" shows the list, and "forget my exam" deletes a note after a yes.

"Remember that…", "note that…", "make a note:…", "don't forget…" or "… என்று நினைவில் வை" saves one note, and Thunai says back what it saved. It never saves anything by itself. "Remember that my exam is on 12 March. When is my exam?" is saved, and then answered. If a question ends too early ("When is my"), Thunai says what it heard and waits for the rest. No model takes part: `notes/NoteTalk.kt` understands the sentence, `notes/NoteKeeper.kt` answers, and an answer is always the note's own words, so nothing in it can be made up.

- **Days are worked out when the note is saved** (`notes/NoteDates.kt`), and shown: "tomorrow" is still the right day weeks later. What isn't sure ("every Friday", "the Friday report") stays as words. A birthday comes again every year.
- **Finding a note** (`notes/NoteWords.kt`): the words of the question must stand in the note. An ordinary question gets no note, and "my exam" in a longer question ("how should I prepare for my exam?") gives the model that note alone. If no note fits, Thunai says so and doesn't guess. If one is only close, it is called that.
- **English and Tamil:** a note in one language is found in the other through a list of about 60 everyday words (exam, key, rent, birthday…) and, for names and borrowed words, through their sound ("Kavitha" and "கவிதா"). A less common Tamil word asked about in English isn't found; "show my notes" always lists all of them. Add a line in `NoteWords` for more.
- **A newer note about the same thing** doesn't replace the older one silently: Thunai shows the older one and asks whether to delete it. If both stay, the answer has both, the newest first.
- **"Remind me to…"** goes to the calendar, as before. "Remember to call the bank tomorrow" is saved as a note, and Thunai offers the reminder too, because a note doesn't ring.
- **Not saved:** passwords, PINs, card numbers and codes that open something. Such a sentence is left out of the chat too. It goes by certain words, so an unusual one can slip through.
- **Where they are:** in one file in the app's private folder, without a lock of its own. They are never in a web lookup, the log or the self-test's report. They stay when Thunai is updated, and are gone when it is uninstalled or its storage is cleared. The chat in which you said something keeps those words until you delete that chat.

The menu's page Notes lists them, to change, add or delete. The self-test asks seven more questions about this, with made-up notes that are kept apart from yours and gone afterwards.

## Your notes and documents

You can ask on: after "What is the I2C address of the QX731?", "and what about its speed?" is searched for together with "QX731", and only in files that name it (`notes/FollowUp.kt`). This goes only for a question that points back ("it", "its", "that", "and…", "what about…") right after an answer from a file.

Add text files, logs, code or PDFs (datasheets). The app splits them into parts and keeps a search index on the phone. For each question, the best matching parts are given to the model, and the answer says which file it used.

Of each part, the model gets only the sentences that go with the question (`notes/Excerpt.kt`), with their neighbours, so it has less to read. Sentences with "not", "only", "must" and the like stay too, and so do those with numbers when a number is asked for. Tables, code and logs stay whole, and so does everything when you ask for a summary or an explanation.

## Opening apps

Say or type "open YouTube". This doesn't use the model. If the name could mean several apps, or was only half understood, Thunai asks. The list of your apps stays on the phone.

## The assistant button

Choose Thunai as the phone's default assistant, and holding the power button, or swiping up from a lower corner, opens the live chat, already listening.

Settings › Assistant button opens Android's own page for the default assistant. An app can't ask for this role with a question of its own. Choosing Thunai there means that the assistant before it, such as Gemini, no longer opens with the button; choose it again on the same page to go back.

- **Nothing waits in the background.** Android takes a plain screen as an assistant ([its rules](https://source.android.com/docs/core/permissions/android-roles)), and `AssistActivity.kt` is one. The other way, a voice interaction service, would be kept running all day and would have to be the phone's speech to text for every other app. There is no wake word.
- **The first words aren't lost.** `voice/EarlySound.kt` records from the moment the screen is there, while speech to text and the models are still being loaded. Where [Google's app](google-speech.md) listens by itself, that begins at once instead.
- **If it can't begin**, because the microphone isn't allowed or something isn't downloaded, a page says what is missing, with a button for it.
- **Over the lock screen** a screen of its own shows a new live chat, without the earlier chats and the notes. It answers general questions and sums, the time, the date and the battery. Whatever is about the owner, opens an app, sets an alarm or needs live prices waits: Thunai asks for the code, and then does it (`Locked` in `Assistant.kt`). It ends when the screen goes off, or after 40 seconds without a word.
- **What was on the screen** can be handed to an assistant by Android. Thunai doesn't read it.

`tools/test-assistant.sh` tries it from outside on a test phone, with its power button.

## The phone's processor

"What is the processor in this mobile?", "how many cores?", "which are the efficient cores?", "what is the CPU speed now?" or "test the CPU speed", typed or spoken, in English or Tamil.

A model makes these facts up: asked on a Realme X, it named a chip of another maker. So `phone/Processor.kt` reads them from the phone, and `phone/ProcessorTalk.kt` puts them into words. Nothing is sent, and Android asks for no permission.

| | Read from |
|---|---|
| Name of the chip | Android's `Build.SOC_MODEL` (Android 12 and later). Before that, the chip's number in `Build.BOARD` or `/proc/cpuinfo`, such as "sdm710", and a small table of the names Qualcomm sells them under |
| Cores and their kinds | `/proc/cpuinfo` and each core's `cpuinfo_max_freq` |
| Speed now | each core's `scaling_cur_freq`, the middle one of five looks within a third of a second |

What the phone doesn't tell, Thunai says it doesn't know: a chip's number that isn't in the table is given as the number. A question is answered this way only if every word of it is known to `ProcessorTalk`, so one about another phone, a board or processors in general goes to the model, without this phone's facts. Speech to text often writes "calls" or "cause" for "cores"; after a question about the processor that is understood.

**The test** takes about four seconds: simple sums on one core of each kind, then on all cores, then the clock that all cores really reach together. A clock well under the top speed means that Android holds the cores back, for heat or to save battery. No model works meanwhile. It is this app's own test: its numbers can't be compared with those of benchmark apps, or with the speed test of the models.

The self-test asks six more questions about these.

## Other facts about the phone

A question that can need it carries the phone's date and time, so the model doesn't make them up. Questions about the battery, storage, memory, internet connection, phone model, language or next alarm carry those too. All of it stays on the phone.

## Past chats

They are kept on the phone, in the side panel.

Thunai opens on a new chat: after you closed it, and when you come back after more than a minute. It stays on the chat when an answer came while you were away or is still being written, during a live chat, and when you come back from picking a photo or a file (`Away.kt`).
