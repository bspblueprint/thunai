package com.bspblueprint.aihelper.voice

/**
 * The line under the words in the live chat: who turned them into text, and where Google's didn't although it should, why. Without it nobody
 * can tell which of the two mishears. A plain rule, free of Android.
 */
object WhoHeard {
    fun say(
        way: GoogleWay, /** Google's is picked in Settings. */ picked: Boolean, byGoogle: Boolean, tamil: Boolean, refused: Boolean,
        /** Why Google's didn't get these words, or failed last and is left alone for a while. */ failed: String?, online: Boolean, /** Google's app stopped after silences. */ quiet: Boolean,
    ): String {
        if (byGoogle) return if (way == GoogleWay.Online) "Heard by Google, online" else "Heard by Google, on this phone"
        val why = when {
            !picked -> ""
            way == GoogleWay.None -> if (refused) " Google's on this phone can use the internet, so it isn't used." else " This phone has no Google speech that Thunai can use."
            tamil && way == GoogleWay.OnPhone -> " Google has no Tamil on this phone."
            way == GoogleWay.Online && !online -> " There is no internet."
            failed != null -> " Google: $failed."
            way == GoogleWay.Online && quiet -> " Google stopped listening during the silence."
            else -> ""
        }
        return "Heard by Thunai's own." + why
    }
}
