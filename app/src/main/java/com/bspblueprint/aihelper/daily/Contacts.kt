package com.bspblueprint.aihelper.daily

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.Log

/** Reads the names and numbers of the phone's contacts, and opens the dialer. Nothing of them is written down, logged or sent. */
class Contacts(private val context: Context) {
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun all(): List<PhoneNumber> = try {
        val found = mutableListOf<PhoneNumber>()
        context.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.IS_SUPER_PRIMARY), null, null, null)?.use { c ->
            while (c.moveToNext()) found += PhoneNumber(
                c.getString(0).orEmpty(), c.getString(1).orEmpty(),
                when (c.getInt(2)) { Phone.TYPE_MOBILE, Phone.TYPE_WORK_MOBILE -> "mobile"; Phone.TYPE_HOME -> "home"; Phone.TYPE_WORK, Phone.TYPE_COMPANY_MAIN -> "work"; else -> "" }, main = c.getInt(3) != 0,
            )
        }
        found
    } catch (e: Exception) { Log.w("AiHelper", "the contacts couldn't be read: ${e.javaClass.simpleName}"); emptyList() }

    /** Only the dialer with the number in it. The call is the user's to make. */
    fun dial(number: String): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { Log.w("AiHelper", "no dialer: ${e.javaClass.simpleName}"); false }

    companion object {
        /** For the self-test, whose report is meant to be shared. */
        val MADE_UP = listOf(PhoneNumber("Amma", "00000 00001", "mobile"), PhoneNumber("Ravi Kumar", "00000 00002", "mobile"), PhoneNumber("Ravi Shankar", "00000 00003", "mobile"))
    }
}
