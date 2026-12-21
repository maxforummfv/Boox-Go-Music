package com.duongbui.booxgomusic

import kotlin.math.ln
import kotlin.math.roundToInt

// Một đường EQ chung (milli-dB theo chuẩn Android: 100 mB = 1 dB).
// Nội suy theo log tần số để preset dùng được trên nhiều bộ EQ khác nhau.
data class SoundCurve(val name: String, val points: Map<Int, Int>) {
    fun gainAt(hz: Int): Int {
        val sorted = points.filterKeys { it > 0 }.toSortedMap()
        if (sorted.isEmpty()) return 0
        sorted[hz]?.let { return it }
        val low = sorted.entries.lastOrNull { it.key < hz } ?: return sorted.values.first()
        val high = sorted.entries.firstOrNull { it.key > hz } ?: return sorted.values.last()
        val fraction = ln(hz.toDouble() / low.key) / ln(high.key.toDouble() / low.key)
        return (low.value + fraction * (high.value - low.value)).roundToInt()
    }
    fun basicValues(): List<Int> = basicFrequencies.map { (gainAt(it) / 100f).roundToInt() }
    fun withBasic(index: Int, db: Int): SoundCurve {
        val values = basicValues().toMutableList()
        values[index] = db
        // Chỉnh cơ bản chủ động tạo lại đường cong ba vùng, không cộng dồn EQ hai lần.
        return basic("custom", values[0], values[1], values[2])
    }
    fun withBand(bands: List<Int>, hz: Int, gain: Int, min: Int, max: Int): SoundCurve =
        SoundCurve("custom", bands.associateWith { if (it == hz) gain.coerceIn(min,max) else gainAt(it).coerceIn(min,max) })
    fun encode(): String = name + ";" + points.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" }

    companion object {
        val basicFrequencies = listOf(100, 1500, 9000)
        fun basic(name: String, bass: Int, vocal: Int, treble: Int) =
            SoundCurve(name, basicFrequencies.zip(listOf(bass,vocal,treble).map { it.coerceIn(-15,15)*100 }).toMap())
        fun decode(raw: String): SoundCurve? = try {
            val parts = raw.split(';', limit=2)
            val points = parts[1].split(',').associate {
                val pair=it.split(':',limit=2)
                pair[0].toInt().also { hz -> require(hz > 0) } to pair[1].toInt().coerceIn(-1500,1500)
            }
            SoundCurve(parts[0],points).takeIf { points.isNotEmpty() }
        } catch (_: Exception) { null }
    }
}
data class SoundPreset(val key: String, val title: String, val subtitle: String, val bass: Int, val vocal: Int, val treble: Int) {
    fun curve() = SoundCurve.basic(key,bass,vocal,treble)
}
val soundPresets = listOf(
    SoundPreset("flat","Mặc định","Âm thanh nguyên bản",0,0,0),
    SoundPreset("pop","Pop","Sáng, giàu năng lượng",3,1,3),
    SoundPreset("rock","Rock","Trầm mạnh, cao rõ",5,-1,4),
    SoundPreset("acoustic","Acoustic","Mộc mạc, tự nhiên",1,3,2),
    SoundPreset("vocal","Vocal","Nổi bật giọng hát",-1,5,1)
)

// Tạo khoảng dự phòng khi tăng dải tần. Người dùng vẫn có thể hạ Preamp thêm.
// Không đảm bảo tuyệt đối không clipping (phụ thuộc implementation EQ của máy).
fun safePreamp(manualDb: Int, gainsMb: Collection<Int>): Int {
    val peak = (gainsMb.maxOrNull() ?: 0).coerceAtLeast(0)
    return minOf(manualDb.coerceIn(-15,0),-((peak+99)/100)).coerceIn(-15,0)
}

// Các bước rời rạc theo thời gian phát, không đọc PCM hoặc chạy visualizer nền.
fun playbackPhase(positionMs: Long, standard: Boolean): Int =
    ((positionMs.coerceAtLeast(0L) / (if(standard) 500L else 1000L)) % 12).toInt()
