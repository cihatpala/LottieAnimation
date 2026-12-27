package com.cihat.egitim.lottieanimation.data.remote

import com.google.firebase.firestore.DocumentSnapshot

/** Firestore refuses documents over 1 MiB; this leaves room for field names. */
internal const val MAX_DOCUMENT_BYTES = 900_000
internal const val QUESTION_OVERHEAD_BYTES = 220

internal fun utf8Size(vararg values: String): Int = values.sumOf { it.toByteArray().size }

internal fun DocumentSnapshot.int(field: String): Int = getLong(field)?.toInt() ?: 0

internal fun Map<*, *>.string(key: String): String = this[key] as? String ?: ""
internal fun Map<*, *>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
internal fun Map<*, *>.strings(key: String): List<String> = (this[key] as? List<*>).orEmpty().filterIsInstance<String>()
