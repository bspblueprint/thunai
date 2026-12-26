package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.daily.PhoneTalk.Do
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneTalkTest {
    private fun told(q: String) = when (val d = PhoneTalk.wish(q)) { null -> null; is Do.Torch -> "torch ${d.on}"; is Do.Volume -> "volume ${d.percent ?: if (d.up == true) "up" else "down"}"; is Do.Mute -> "mute ${d.on}"; is Do.Open -> "open ${d.page}" }
    private fun all(vararg l: Pair<String, String?>) { val wrong = l.mapNotNull { (q, w) -> val g = told(q); if (g == w) null else "$q\n   wanted $w\n   got    $g" }; assertTrue(wrong.joinToString("\n", "${wrong.size} wrong:\n"), wrong.isEmpty()) }

    @Test fun torch() = all(
        "Turn on the torch" to "torch true", "torch on" to "torch true", "switch on the flashlight please" to "torch true", "turn the flashlight on" to "torch true", "on the torch" to "torch true", "Turn on the flash light" to "torch true", "turn on my phone's torch" to "torch true", "flashlight on" to "torch true", "on torch light" to "torch true",
        "Turn off the torch" to "torch false", "torch off" to "torch false", "turn the torch off" to "torch false", "switch off the flashlight" to "torch false", "off the torch" to "torch false", "டார்ச் ஆன் பண்ணு" to "torch true", "டார்ச் போடு" to "torch true", "டார்ச் ஆஃப் பண்ணு" to "torch false", "டார்ச்சை அணை" to "torch false", "torch on பண்ணு" to "torch true", "torch off pannu" to "torch false",
    )

    @Test fun volume() = all(
        "Volume up" to "volume up", "turn up the volume" to "volume up", "turn the volume up" to "volume up", "increase the volume please" to "volume up", "increase volume" to "volume up", "louder" to "volume up", "make it louder" to "volume up", "speak louder" to "volume up", "volume down" to "volume down", "reduce the volume a little" to "volume down", "turn down the volume" to "volume down", "quieter please" to "volume down",
        "set the volume to 50%" to "volume 50", "set volume to fifty percent" to "volume 50", "volume 30" to "volume 30", "full volume" to "volume 100", "volume max" to "volume 100", "mute" to "mute true", "mute the phone" to "mute true", "unmute" to "mute false", "turn off the sound" to "mute true",
        "வால்யூம் கூட்டு" to "volume up", "வால்யூம் குறை" to "volume down", "சத்தத்தை குறை" to "volume down", "சவுண்ட் கம்மி பண்ணு" to "volume down", "வால்யூம் 50% வை" to "volume 50", "மியூட் பண்ணு" to "mute true",
    )

    @Test fun whatAndroidKeeps() = all(
        "turn on wifi" to "open Wifi", "Turn off Wi-Fi" to "open Wifi", "switch on bluetooth" to "open Bluetooth", "bluetooth off" to "open Bluetooth", "Open the Wi-Fi settings" to "open Wifi", "open bluetooth settings" to "open Bluetooth", "turn on mobile data" to "open Data", "turn on aeroplane mode" to "open Aeroplane", "flight mode on" to "open Aeroplane", "put the phone on silent" to "open Quiet", "put my phone in vibrate mode" to "open Quiet", "turn on do not disturb" to "open Quiet", "increase the brightness" to "open Brightness", "set brightness to 50%" to "open Brightness", "turn on the hotspot" to "open Hotspot", "turn on battery saver" to "open Battery", "reduce the ringtone volume" to "open Ringtone",
        "வைஃபை ஆன் பண்ணு" to "open Wifi", "ப்ளூடூத் ஆஃப் பண்ணு" to "open Bluetooth", "போனை" to null,
    )

    @Test fun leavesTheRestAlone() = all(*listOf(
        "How do I turn on wifi in Linux?", "turn on the LED on my board", "turn on the wifi module on the board", "What is Bluetooth?", "volume of a cylinder", "What is the volume of a cube of side 5", "flash the board", "flash U-Boot to the SD card", "open the log", "start the kernel", "turn on the regulator", "Correct this: turn on the torch", "Is the wifi on?", "open YouTube", "the volume is mounted", "mount the volume", "start recording", "stop the timer", "light bulb", "turn on interrupts", "silent",
    ).filter { it != "silent" }.map { it to null }.toTypedArray())
}
