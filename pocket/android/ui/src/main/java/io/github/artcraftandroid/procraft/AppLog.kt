package io.github.artcraftandroid.procraft

import android.util.Log

/**
 * The log the tablet's helpers compiled here write to (VideoWriter and what it uses): the system's
 * log. The tablet app's own AppLog also keeps a file and reads the app's state, which the phone
 * screens don't have.
 */
object AppLog {
    fun i(tag: String, message: String) {
        Log.i(tag, message)
    }

    fun w(tag: String, message: String, error: Throwable? = null) {
        Log.w(tag, message, error)
    }

    fun e(tag: String, message: String, error: Throwable? = null) {
        Log.e(tag, message, error)
    }
}
