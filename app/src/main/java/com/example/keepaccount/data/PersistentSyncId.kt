package com.example.keepaccount.data

import java.nio.charset.StandardCharsets
import java.util.UUID

internal fun newSyncId(): String = UUID.randomUUID().toString()

internal fun builtInCategorySyncId(id: Int): String = "builtin-category-$id"

internal fun deterministicSyncId(namespace: String, vararg parts: Any?): String {
    val value = buildString {
        append(namespace)
        parts.forEach { part ->
            append('\u001f')
            append(part?.toString().orEmpty())
        }
    }
    return UUID.nameUUIDFromBytes(value.toByteArray(StandardCharsets.UTF_8)).toString()
}

internal fun String?.normalizedSyncId(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_SYNC_ID_LENGTH }

internal const val MAX_SYNC_ID_LENGTH = 128
