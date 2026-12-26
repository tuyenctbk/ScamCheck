package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log

data class PickedPhoneContact(
    val name: String,
    val phone: String
)

/**
 * Zero-permission contact picker helper using Android's standard system
 * ACTION_PICK intent on Phone.CONTENT_URI (temporary URI grant; no READ_CONTACTS needed).
 */
object ContactPickerHelper {

    private const val TAG = "ContactPickerHelper"

    fun createPickPhoneIntent(): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    fun extractFromUri(context: Context, uri: Uri?): PickedPhoneContact? {
        if (uri == null) return null
        return runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                val phone = if (phoneIdx >= 0) cursor.getString(phoneIdx).orEmpty().trim() else ""
                if (name.isBlank() && phone.isBlank()) null else PickedPhoneContact(name, phone)
            }
        }.onFailure {
            Log.w(TAG, "Failed to read picked contact URI", it)
        }.getOrNull()
    }
}
