package com.duongbui.booxgomusic

import java.text.Normalizer
import java.util.Locale
import kotlin.math.pow

/** Mô hình thuần, có thể kiểm thử không cần máy Android. */
data class Song(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val folder: String,
    val root: String,
    val duration: Long,
    val format: String,
    val cover: String = "",
    val modified: Long = 0,
    val size: Long = 0
)
data class FolderSource(val uri: String, val label: String)
data class Playlist(val id: String, val name: String, val ids: List<String>)
data class SongEdit(val title: String, val artist: String, val album: String)

fun normalized(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
fun matches(song: Song, query: String): Boolean =
    normalized(listOf(song.title, song.artist, song.album, song.folder).joinToString(" ")).contains(normalized(query.trim()))
fun formatTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000L
    return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds/3600, seconds/60%60, seconds%60)
    else String.format(Locale.ROOT, "%02d:%02d", seconds/60, seconds%60)
}
fun volumeWithPreamp(volume: Int, gain: Int): Float =
    (volume.coerceIn(0, 100) / 100f * 10.0.pow(gain.coerceIn(-15, 0) / 20.0)).toFloat().coerceIn(0f, 1f)
fun toggleFavorite(current: Set<String>, id: String): Set<String> =
    if (id in current) current - id else current + id

/** Chạy sát mốc giây của bộ phát, không phụ thuộc tốc độ làm mới màn hình. */
fun nextProgressTick(position: Long): Long = (1000L-position.coerceAtLeast(0L)%1000L).coerceIn(50L,1000L)

/** Số đo dp thực tế, không tỷ lệ cố định theo pixel vật lý của Boox. */
data class NowLayout(val twoPane: Boolean,val shortScreen: Boolean,val playerWidth: Float,val queueWidth: Float,val cover: Float,val compactPortrait:Boolean)

// Điện thoại dọc hẹp/dài, không áp dụng bố cục này cho máy đọc sách tỷ lệ 4:3.
fun compactPortrait(width:Float,height:Float): Boolean =
    width>0f && width<600f && height>=width*1.45f

/** Giới hạn header + player không quá 40% diện tích ứng dụng theo chiều cao thực.
 * Đơn vị do caller chọn (px hoặc dp), không dùng độ phân giải vật lý cố định. */
fun compactPlayerHeightLimit(bodyHeight:Int,headerHeight:Int,footerHeight:Int): Int {
    val body=bodyHeight.coerceAtLeast(0)
    val header=headerHeight.coerceAtLeast(0)
    val footer=footerHeight.coerceAtLeast(0)
    return (((body.toLong()+header+footer)*2/5-header).coerceIn(0L,body.toLong())).toInt()
}
fun nowLayout(width:Float,height:Float): NowLayout {
    val available=(width-if(width<360)20f else 28f).coerceAtLeast(200f)
    val split=width>=540f && width>height
    val player=if(split)(available-17f)*1.04f/2.04f else available
    val queue=if(split)(available-17f)/2.04f else available
    val compact=compactPortrait(width,height)
    val cover=if(compact) minOf(player*.285f,height*.15f).coerceIn(64f,106f)
        else (player*(if(player<340) .31f else .36f)).coerceIn(75f,if(height<500)150f else 258f)
    return NowLayout(split,!split && height<515f,player,queue,cover,compact)
}
