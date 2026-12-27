# The phone's battery, storage and RAM

`phone/Battery.kt` reads the battery, `phone/StatusTalk.kt` understands the question and writes the answer and the card. Ask "what is my battery health?", "how much RAM is used?", "how much free space?" or "phone status", in English or Tamil, typed or spoken. No model is asked, nothing is sent, and Android asks for no permission. As with the processor, a question is answered this way only if every word of it is known there, so "how does a battery age?" goes to the model.

| | Read from |
|---|---|
| Level, charging, condition, temperature, voltage, type | Android's news about the battery (`ACTION_BATTERY_CHANGED`). "Good" there means no fault, and says nothing about age |
| Charge cycles | the same, from Android 14 on, if the phone fills it in |
| How much it still holds, in percent | Android keeps this number for its own apps. Thunai asks for it from Android 14 on, in case a phone gives it. Otherwise it makes an estimate |
| Storage | `StorageStatsManager`, the numbers of the phone's own Settings |
| RAM | `ActivityManager`; what Thunai itself uses is `Debug.getPss()` |

**The estimate** compares the charge that is in the battery (`BATTERY_PROPERTY_CHARGE_COUNTER`, at a known level) with what the phone's maker wrote down for a new battery. It is only made from 50% on, only from numbers that fit together, and not on phones that make the counter up from the level. It is always marked as an estimate. What the phone doesn't tell is left out, and a button opens the phone's own battery page. On a Pixel 8a or later that has "Battery health".

**The warning** (`BatteryWarning.kt`) listens to the same news while the app runs anyway. It has no service of its own. `LowBattery` decides: once in each drop below 10%, gone when the phone charges. On the screen while Thunai is open, and as a notification while its models wait in the background; not while Thunai is closed. No sound from 10 PM to 7 AM. "Don't remind me" on it, or Settings › Advanced, switches it off.

The self-test asks five questions about these.
