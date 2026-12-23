package com.example.core

import android.content.Context

data class InvoiceTaxMetadata(
    val enabled: Boolean = false,
    val ntn: String = "",
    val strn: String = "",
    val fbrPosId: String = ""
) {
    val hasAnyValue: Boolean
        get() = enabled && (ntn.isNotBlank() || strn.isNotBlank() || fbrPosId.isNotBlank())
}

/**
 * Local device preferences for optional FBR / tax invoice metadata (NTN, STRN, POS ID)
 * printed on receipts and live previews without modifying Firestore document schemas.
 */
object InvoiceMetadataPrefs {
    private const val PREFS = "at_pos_prefs"
    private const val KEY_ENABLED = "fbr_meta_enabled"
    private const val KEY_NTN = "fbr_meta_ntn"
    private const val KEY_STRN = "fbr_meta_strn"
    private const val KEY_POS_ID = "fbr_meta_pos_id"

    fun load(context: Context): InvoiceTaxMetadata {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return InvoiceTaxMetadata(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            ntn = prefs.getString(KEY_NTN, "").orEmpty(),
            strn = prefs.getString(KEY_STRN, "").orEmpty(),
            fbrPosId = prefs.getString(KEY_POS_ID, "").orEmpty()
        )
    }

    fun save(context: Context, meta: InvoiceTaxMetadata) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, meta.enabled)
            .putString(KEY_NTN, meta.ntn.trim())
            .putString(KEY_STRN, meta.strn.trim())
            .putString(KEY_POS_ID, meta.fbrPosId.trim())
            .apply()
    }
}
