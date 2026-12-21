package com.duongbui.booxgomusic

import android.content.SharedPreferences

/** Đọc cả thiết lập EQ cũ, giúp nâng cấp không làm mất EQ đã chỉnh. */
fun SharedPreferences.soundCurve(): SoundCurve {
    getString("sound_curve",null)?.let { SoundCurve.decode(it)?.let { curve -> return curve } }
    val old=all.mapNotNull { (key,value) ->
        val hz=key.removePrefix("gain_").toIntOrNull()
        if(key.startsWith("gain_") && hz!=null && hz>0 && value is Int) hz to value else null
    }.toMap()
    return if(old.values.any { it!=0 }) SoundCurve("custom",old) else soundPresets.first().curve()
}
