package com.omnilauncher.app.core.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.omnilauncher.app.core.platform.ActionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ContactSearchMatch(
    val displayName: String,
    val phoneNumber: String
)

/**
 * Permission-safe ContactsContract search provider for Universal Search.
 * Uses ACTION_DIAL and ACTION_SENDTO (smsto:) so CALL_PHONE is never required.
 */
@Singleton
class ContactsSearchProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun searchContacts(query: String, limit: Int = 5): List<ContactSearchMatch> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2 || !hasContactsPermission()) return@withContext emptyList()

            val results = ArrayList<ContactSearchMatch>()
            val seen = HashSet<String>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? ESCAPE '\\' OR " +
                "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ? ESCAPE '\\'"
            val escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
            val likeArg = "%$escaped%"

            runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    selection,
                    arrayOf(likeArg, likeArg),
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (nameIdx < 0 || numIdx < 0) return@use
                    while (cursor.moveToNext() && results.size < limit) {
                        val name = cursor.getString(nameIdx)?.trim().orEmpty()
                        val number = cursor.getString(numIdx)?.trim().orEmpty()
                        val normalized = number.replace(Regex("[\\s\\-()]"), "")
                        if (name.isNotEmpty() && normalized.isNotEmpty() && seen.add("$name|$normalized")) {
                            results.add(ContactSearchMatch(displayName = name, phoneNumber = number))
                        }
                    }
                }
            }
            results
        }

    fun dialContact(phoneNumber: String): ActionResult<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.fromParts("tel", phoneNumber, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ActionResult.Success(Unit)
    }.getOrElse { ActionResult.Failed("Unable to open dialer.", it) }

    fun smsContact(phoneNumber: String): ActionResult<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(phoneNumber)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ActionResult.Success(Unit)
    }.getOrElse { ActionResult.Failed("Unable to open messaging app.", it) }

    fun whatsappContact(phoneNumber: String): ActionResult<Unit> {
        val digits = phoneNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return ActionResult.Unavailable("Invalid phone number.")
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ActionResult.Success(Unit)
        }.getOrElse { ActionResult.Failed("Unable to open chat link.", it) }
    }
}
