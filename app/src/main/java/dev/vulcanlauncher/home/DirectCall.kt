package dev.vulcanlauncher.home

import android.Manifest.permission.CALL_PHONE
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R

// A pre-Android 8 "Direct dial" shortcut hands the launcher a plain ACTION_CALL, so Android wants the launcher itself
// to hold the call permission (a pinned shortcut runs as its own app and needs none).

/** The call waiting for the answer to the permission prompt. ponytail: lost if the process dies under the prompt. */
private var waiting: Intent? = null

/** Whether an old shortcut's [action] places a call, which needs [CALL_PHONE]; dialling a number doesn't. */
fun placesCall(action: String?) = action == Intent.ACTION_CALL

/** Places [call], asking for the permission the first time. */
fun MainActivity.directCall(call: Intent) {
    if (checkSelfPermission(CALL_PHONE) == PackageManager.PERMISSION_GRANTED) return placeCall(call)
    waiting = call
    requestPermissions(arrayOf(CALL_PHONE), REQ_CALL)
}

/** The prompt's answer: the call, or on a no the dialler with the number typed in. Nothing if it was interrupted. */
fun MainActivity.callAnswered(results: IntArray) {
    val call = waiting.also { waiting = null } ?: return
    val answer = results.firstOrNull() ?: return
    if (answer == PackageManager.PERMISSION_GRANTED) placeCall(call) else dial(call.data)
}

private fun MainActivity.placeCall(call: Intent) {
    runCatching { startActivity(call) }
        .onSuccess { leftForApp() }
        .onFailure {
            android.util.Log.w("Vulcan", "can't place a call", it)
            dial(call.data)
        }
}

private fun MainActivity.dial(number: Uri?) {
    runCatching { startActivity(Intent(Intent.ACTION_DIAL, number).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onSuccess { leftForApp() }
        .onFailure { toast(R.string.shortcut_failed) }
}
