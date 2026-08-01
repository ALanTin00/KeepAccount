package com.example.keepaccount.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.keepaccount.R

internal fun copyOcrTextToClipboard(context: Context, text: String): Boolean {
    if (text.isBlank()) return false
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(R.string.ocr_clipboard_label),
            text,
        ),
    )
    return true
}
