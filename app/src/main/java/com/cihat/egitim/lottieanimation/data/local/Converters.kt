package com.cihat.egitim.lottieanimation.data.local

import androidx.room.TypeConverter
import org.json.JSONArray

class Converters {
    @TypeConverter
    fun fromOptions(options: List<String>): String = JSONArray(options).toString()

    @TypeConverter
    fun toOptions(json: String): List<String> {
        val array = JSONArray(json)
        return List(array.length()) { array.getString(it) }
    }
}
