package com.bspblueprint.aihelper.voice

import com.bspblueprint.aihelper.daily.CallTalk
import com.bspblueprint.aihelper.daily.PhoneNumber
import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.phone.AppName
import com.bspblueprint.aihelper.phone.AppNames

/** Speech to text often offers more than one reading. For the name of an app or a contact, the phone knows which one makes sense. A plain rule, free of Android. */
object Likely {
    /** The first of [all] that names an app or a contact there is. Otherwise the likeliest, which is the first. */
    fun pick(all: List<String>, apps: () -> List<AppName>, contacts: () -> List<PhoneNumber>): String {
        val first = all.first()
        if (all.size == 1) return first
        if (AppNames.request(first) != null) {
            val here = apps()
            return all.firstOrNull { t -> AppNames.request(t)?.let { AppNames.find(it.name, here) } is AppNames.Found.One } ?: first
        }
        if (CallTalk.wish(first)?.let { it.number == null } == true) {
            val here = contacts()
            fun fits(t: String, sure: Boolean) = CallTalk.wish(t)?.let { CallTalk.find(it, here) }.let { it is CallTalk.Found.One || !sure && it is CallTalk.Found.Ask && it.sure }
            // "call John", and nobody has that name, but "torch on" was as likely
            return all.firstOrNull { fits(it, true) } ?: all.firstOrNull { fits(it, false) } ?: all.firstOrNull { here.isNotEmpty() && PhoneTalk.wish(it) != null } ?: first
        }
        return first
    }
}
