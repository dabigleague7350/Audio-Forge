package com.biasnil.audioforge.data

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/**
 * Asking Android for permission to change or delete songs that other apps own.
 *
 * Android 11+ has one prompt for a whole list ([MediaStore.createWriteRequest] / createDeleteRequest).
 * Android 10 doesn't have those methods at all (calling them crashes with NoSuchMethodError), so
 * there the app tries the change and, when the system refuses with a [RecoverableSecurityException],
 * shows that exception's own prompt for that one song.
 */
object MediaWriteAccess {
    /** True on Android 11+, where one prompt can cover many songs. */
    val hasBulkRequests: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** Android 11+: the one prompt to write to all of [uris]. Null on Android 10 (use [promptFor]). */
    fun bulkWrite(resolver: ContentResolver, uris: Collection<Uri>): IntentSender? =
        if (hasBulkRequests) MediaStore.createWriteRequest(resolver, uris).intentSender else null

    /** Android 11+: the one prompt to delete all of [uris]. Null on Android 10 (use [deleteOrPrompt]). */
    fun bulkDelete(resolver: ContentResolver, uris: Collection<Uri>): IntentSender? =
        if (hasBulkRequests) MediaStore.createDeleteRequest(resolver, uris).intentSender else null

    /** Android 10: null when the app can already write to [uri], otherwise the prompt to ask for it. */
    fun promptFor(resolver: ContentResolver, uri: Uri): IntentSender? {
        if (hasBulkRequests || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            resolver.openFileDescriptor(uri, "rw")?.close()
            null
        } catch (e: RecoverableSecurityException) {
            e.userAction.actionIntent.intentSender
        } catch (e: Exception) {
            null // some other problem: the write itself will report it
        }
    }

    /**
     * Android 10: deletes [uri]; when the system wants the user's OK first, returns that prompt instead
     * (call again after it is answered). Null means it is gone (or can't be deleted).
     */
    fun deleteOrPrompt(resolver: ContentResolver, uri: Uri): IntentSender? =
        try {
            resolver.delete(uri, null, null)
            null
        } catch (e: RecoverableSecurityException) {
            e.userAction.actionIntent.intentSender
        } catch (e: Exception) {
            null
        }
}
