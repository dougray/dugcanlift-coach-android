package com.dugcanlift.coach.data

import org.json.JSONObject

/** Reads [name] from [this], or null if absent or JSON null. Shared by [Models.kt]'s and
 * [BackupCodec]'s decoders so the two copies (previously identical, but drifting duplicates
 * waiting to happen) don't diverge. */
internal fun JSONObject.optStringOrNull(name: String): String? = if (has(name) && !isNull(name)) getString(name) else null

/** [optStringOrNull] for a whole number. */
internal fun JSONObject.optLongOrNull(name: String): Long? = if (has(name) && !isNull(name)) getLong(name) else null

/**
 * A copy that shares nothing with [this]: a nested object or array is a new one, so editing the
 * copy's bag of unmodelled keys can never reach the original's (Duplicate, spec 31). `JSONObject`
 * is mutable, and a `data class` copy would otherwise hand both records the same instance.
 */
internal fun JSONObject.deepCopy(): JSONObject = JSONObject(toString())
