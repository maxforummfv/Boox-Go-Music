package com.duongbui.booxgomusic

import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import org.json.JSONArray

fun Song.toMediaItem(store: MusicStore): MediaItem {
    val meta = MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
    if (cover.isNotBlank()) {
        val image = File(store.coverDir,cover)
        if (image.isFile) meta.setArtworkUri(Uri.fromFile(image))
    }
    return MediaItem.Builder().setMediaId(id).setUri(Uri.parse(uri)).setMediaMetadata(meta.build()).build()
}

/** Dịch vụ Media3: phát độc lập với Activity, có điều khiển hệ thống và tai nghe. */
@UnstableApi
class PlaybackService : MediaSessionService(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var player: ExoPlayer
    private lateinit var store: MusicStore
    private var session: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var activeSessionId = C.AUDIO_SESSION_ID_UNSET
    private val handler = Handler(Looper.getMainLooper())
    private var ready = false

    private val sleepTask = Runnable {
        if (::player.isInitialized) {
            player.pause()
            store.prefs.edit().putLong("sleep_until",0L).apply()
            savePosition()
        }
    }
    private val checkpoint = object : Runnable {
        override fun run() {
            if (player.isPlaying) {
                savePosition()
                handler.postDelayed(this, 30_000L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = MusicStore.get(this)
        val attributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(attributes,true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { configureEqualizer(audioSessionId) }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                handler.removeCallbacks(checkpoint)
                if (isPlaying) handler.postDelayed(checkpoint,30_000L)
                savePosition()
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { savePosition() }
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo,newPosition: Player.PositionInfo,reason: Int) { savePosition() }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { savePosition() }
            override fun onRepeatModeChanged(repeatMode: Int) { savePosition() }
        })
        val pendingIntent = PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        session = MediaSession.Builder(this,player).setSessionActivity(pendingIntent)
            .setCallback(object : MediaSession.Callback {
                // MediaController gửi ID; dịch vụ chỉ chấp nhận các bài thuộc thư viện được người dùng cấp quyền.
                override fun onAddMediaItems(mediaSession: MediaSession,controller: MediaSession.ControllerInfo,
                                             mediaItems: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
                    val catalog = store.songs().associateBy { it.id }
                    return Futures.immediateFuture(mediaItems.mapNotNull { catalog[it.mediaId]?.toMediaItem(store) }.toMutableList())
                }
            }).build()
        restore()
        ready = true
        applySound()
        configureEqualizer(player.audioSessionId)
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        scheduleSleep()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    private fun restore() {
        val all = store.songs().associateBy { it.id }
        val items = store.queueIds().mapNotNull { all[it]?.toMediaItem(store) }
        player.shuffleModeEnabled = store.prefs.getBoolean("shuffle",false)
        player.repeatMode = store.prefs.getInt("repeat",Player.REPEAT_MODE_OFF).coerceIn(0,2)
        if (items.isNotEmpty()) {
            val index = items.indexOfFirst { it.mediaId == store.prefs.getString("resume_id",null) }.coerceAtLeast(0)
            player.setMediaItems(items,index,store.prefs.getLong("resume_pos",0L).coerceAtLeast(0L))
            // Không prepare/play khi khôi phục, tránh tự khởi động âm thanh và tiêu hao pin.
        }
    }

    private fun savePosition() {
        if (!ready || player.mediaItemCount == 0) return
        store.savePlayback((0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId },
            player.currentMediaItem?.mediaId,player.currentPosition,player.shuffleModeEnabled,player.repeatMode)
    }

    private fun configureEqualizer(id: Int) {
        if (id == activeSessionId && equalizer != null) return
        equalizer?.release()
        equalizer = null
        activeSessionId = id
        if (id == C.AUDIO_SESSION_ID_UNSET || id <= 0) return
        try {
            val effect = Equalizer(0,id)
            equalizer = effect
            val centers = JSONArray()
            for (i in 0 until effect.numberOfBands.toInt()) centers.put(effect.getCenterFreq(i.toShort()) / 1000)
            val range = effect.bandLevelRange
            store.prefs.edit().putBoolean("eq_available",true).putString("eq_bands",centers.toString())
                .putInt("eq_min",range[0].toInt()).putInt("eq_max",range[1].toInt()).apply()
            applySound()
        } catch (_: Exception) {
            equalizer?.release(); equalizer=null
            store.prefs.edit().putBoolean("eq_available",false).apply()
        }
    }

    private fun applySound() {
        val prefs = store.prefs
        val enabled = prefs.getBoolean("eq_enabled",true)
        player.volume = volumeWithPreamp(prefs.getInt("volume",100),if(enabled)prefs.getInt("preamp",0) else 0)
        val effect = equalizer ?: return
        try {
            effect.enabled = enabled
            if (enabled) {
                val range = effect.bandLevelRange
                for (i in 0 until effect.numberOfBands.toInt()) {
                    val hz = effect.getCenterFreq(i.toShort()) / 1000
                    val gain = prefs.getInt("gain_$hz",0).coerceIn(range[0].toInt(),range[1].toInt())
                    effect.setBandLevel(i.toShort(),gain.toShort())
                }
            }
        } catch (_: Exception) { prefs.edit().putBoolean("eq_available",false).apply() }
    }

    private fun scheduleSleep() {
        handler.removeCallbacks(sleepTask)
        val until = store.prefs.getLong("sleep_until",0L)
        if (until != 0L) handler.postDelayed(sleepTask, (until-System.currentTimeMillis()).coerceAtLeast(0L))
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        if (key == null) return
        if (key == "sleep_until") scheduleSleep()
        if (key.startsWith("gain_") || key in setOf("eq_enabled","preamp","volume")) applySound()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState==Player.STATE_ENDED) stopSelf()
    }

    override fun onDestroy() {
        savePosition()
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        handler.removeCallbacksAndMessages(null)
        equalizer?.release()
        session?.release()
        player.release()
        session = null
        super.onDestroy()
    }
}
