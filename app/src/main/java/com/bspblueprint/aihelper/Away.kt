package com.bspblueprint.aihelper

/**
 * Decides whether coming back to Thunai is opening it anew, which begins a new chat. It is, when it was out of sight for a while and nothing came of the chat
 * meanwhile: a short look at another app, a photo that was picked, or an answer that was still being written keep the chat. Times are in milliseconds.
 */
internal class Away(private val long: Long = LONG) {
    private var since: Long? = null
    private var messages = 0
    private var working = false
    private var errand = false

    /** A screen that Thunai itself opened comes in front. */
    fun errand() { errand = true }

    fun left(now: Long, messages: Int, working: Boolean) { since = now; this.messages = messages; this.working = working }

    /** True when a new chat is to begin. */
    fun back(now: Long, messages: Int, working: Boolean): Boolean {
        val from = since; val skip = errand
        since = null; errand = false
        return from != null && !skip && !this.working && !working && messages > 0 && messages == this.messages && now - from >= long
    }

    companion object { const val LONG = 60_000L }
}
