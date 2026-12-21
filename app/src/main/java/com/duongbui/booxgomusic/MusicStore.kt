package com.duongbui.booxgomusic

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Lưu dữ liệu nội bộ; ứng dụng không thay đổi file nhạc gốc. */
class MusicStore private constructor(private val app: Context) {
    val prefs: SharedPreferences = app.getSharedPreferences("boox_music", Context.MODE_PRIVATE)
    private val libraryFile = AtomicFile(File(app.filesDir, "library.json"))
    val coverDir = File(app.filesDir, "covers").apply { mkdirs() }
    val themeFile = File(app.filesDir, "theme.jpg")
    @Volatile private var cached: List<Song> = readLibrary()

    companion object {
        @Volatile private var instance: MusicStore? = null
        fun get(context: Context): MusicStore = instance ?: synchronized(this) {
            instance ?: MusicStore(context.applicationContext).also { instance = it }
        }
        const val DEMO_ID = "boox:demo:chronicle"
        private val audioFormats = setOf("mp3","m4a","aac","flac","wav","ogg","opus","mp4","mka","alac")
    }

    private fun readArray(raw: String?): JSONArray = try { JSONArray(raw ?: "[]") } catch (_: Exception) { JSONArray() }
    private fun strings(array: JSONArray): List<String> = (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
    private fun songJson(s: Song) = JSONObject().put("id",s.id).put("uri",s.uri).put("title",s.title)
        .put("artist",s.artist).put("album",s.album).put("folder",s.folder).put("root",s.root)
        .put("duration",s.duration).put("format",s.format).put("cover",s.cover).put("modified",s.modified).put("size",s.size)
    private fun parseSong(o: JSONObject): Song = Song(o.optString("id"), o.optString("uri"), o.optString("title"),
        o.optString("artist"), o.optString("album"), o.optString("folder"), o.optString("root"),
        o.optLong("duration"), o.optString("format"), o.optString("cover"), o.optLong("modified"), o.optLong("size"))
    private fun readLibrary(): List<Song> = try {
        val a = JSONArray(libraryFile.readFully().toString(Charsets.UTF_8))
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let(::parseSong) }
    } catch (_: Exception) { emptyList() }
    @Synchronized private fun writeLibrary(songs: List<Song>) {
        val bytes = JSONArray().also { a -> songs.forEach { a.put(songJson(it)) } }.toString().toByteArray()
        val stream = libraryFile.startWrite()
        try { stream.write(bytes); libraryFile.finishWrite(stream); cached = songs }
        catch (e: Exception) { libraryFile.failWrite(stream); throw e }
    }

    // Dùng URI asset trực tiếp; không cần quyền bộ nhớ, không copy ra thư mục người dùng.
    // Metadata của file mẫu không chứa tag/cover, thời lượng đã đọc từ file gốc.
    private val demo = Song(DEMO_ID,"asset:///chronicle_of_signers.mp3","Chronicle of Signers",
        "Nhạc mẫu","Boox Go Music","Nhạc mẫu","internal_demo",87840L,"MP3")
    fun songs(): List<Song> {
        val edits = try { JSONObject(prefs.getString("song_edits","{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val catalog=if(prefs.getBoolean("show_demo",true)) cached+demo else cached
        return catalog.map { s -> val o = edits.optJSONObject(s.id)
            if (o == null) s else s.copy(title=o.optString("title",s.title),artist=o.optString("artist",s.artist),album=o.optString("album",s.album))
        }
    }
    fun find(id: String?): Song? = if (id == null) null else songs().firstOrNull { it.id == id }
    fun saveEdit(id: String, edit: SongEdit) {
        val o = try { JSONObject(prefs.getString("song_edits","{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        o.put(id, JSONObject().put("title", edit.title).put("artist",edit.artist).put("album",edit.album))
        prefs.edit().putString("song_edits",o.toString()).apply()
    }
    fun sources(): List<FolderSource> {
        val a = readArray(prefs.getString("sources","[]"))
        return (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { FolderSource(it.optString("uri"),it.optString("label")) }
        }.filter { it.uri.isNotEmpty() }
    }
    @Synchronized fun addSource(source: FolderSource) {
        val next = (sources().filterNot { it.uri == source.uri } + source)
        saveSources(next)
    }
    private fun saveSources(list: List<FolderSource>) {
        prefs.edit().putString("sources",JSONArray().also { a -> list.forEach { a.put(JSONObject().put("uri",it.uri).put("label",it.label)) } }.toString()).apply()
    }
    @Synchronized fun removeSource(uri: String) {
        saveSources(sources().filterNot { it.uri == uri })
        writeLibrary(cached.filterNot { it.root == uri })
        // Không xóa file gốc. Quyền folder vẫn có thể dùng khi một bài đang phát.
    }

    fun favorites(): Set<String> = prefs.getStringSet("favorites",emptySet())?.toSet() ?: emptySet()
    @Synchronized fun favorite(id: String): Boolean {
        val next = toggleFavorite(favorites(),id)
        prefs.edit().putStringSet("favorites",next).apply()
        return id in next
    }
    fun playlists(): List<Playlist> {
        val a = readArray(prefs.getString("playlists","[]"))
        return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let {
            Playlist(it.optString("id"),it.optString("name"),strings(it.optJSONArray("ids") ?: JSONArray()))
        }}
    }
    @Synchronized fun savePlaylists(list: List<Playlist>) {
        val a = JSONArray(); list.forEach { p -> a.put(JSONObject().put("id",p.id).put("name",p.name).put("ids",JSONArray(p.ids))) }
        prefs.edit().putString("playlists",a.toString()).apply()
    }
    fun folderLabel(uri: Uri): String {
        return try {
            val doc = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            app.contentResolver.query(doc,arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),null,null,null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: DocumentsContract.getTreeDocumentId(uri).substringAfterLast('/')
        } catch (_: Exception) { "Thư mục nhạc" }
    }

    data class ScanResult(val count: Int, val added: Int, val errors: List<String>, val failedSources: Set<String>)
    /** Quét một lần trên luồng nền. Dùng ngày/size để tránh đọc metadata lại. */
    @Synchronized fun scan(): ScanResult {
        val old = cached.associateBy { it.id }
        val found = LinkedHashMap<String,Song>()
        val errors = mutableListOf<String>()
        val failedSources = mutableSetOf<String>()
        for (source in sources()) {
            val tree = Uri.parse(source.uri)
            try {
                scanTree(tree, DocumentsContract.getTreeDocumentId(tree), source.label, source, old, found, HashSet())
            } catch (e: Exception) {
                errors.add(source.label)
                failedSources.add(source.uri)
                // Giữ cache khi quyền bị thu hồi hoặc thẻ nhớ tạm thời không sẵn sàng.
                cached.filter { it.root == source.uri }.forEach { found.putIfAbsent(it.id,it) }
            }
        }
        val next = found.values.sortedBy { normalized(it.title) }
        writeLibrary(next)
        val valid = next.mapNotNull { it.cover.takeIf(String::isNotBlank) }.toHashSet()
        coverDir.listFiles()?.filter { it.name !in valid }?.forEach { it.delete() }
        return ScanResult(next.size,next.count { it.id !in old },errors,failedSources)
    }
    private fun scanTree(tree: Uri, docId: String, path: String, source: FolderSource, old: Map<String,Song>,
                         found: MutableMap<String,Song>, visited: MutableSet<String>) {
        if (!visited.add(docId)) return
        val child = DocumentsContract.buildChildDocumentsUriUsingTree(tree,docId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_LAST_MODIFIED, DocumentsContract.Document.COLUMN_SIZE)
        // Thu thập danh sách trước khi đệ quy để không giữ nhiều Cursor của nhà cung cấp.
        data class Item(val id: String,val name: String,val mime: String,val modified: Long,val size: Long)
        val children: List<Item> = app.contentResolver.query(child,projection,null,null,null)?.use { c ->
            buildList<Item> { while(c.moveToNext()) add(Item(c.getString(0), c.getString(1) ?: "", c.getString(2) ?: "",
                if(c.isNull(3)) 0 else c.getLong(3),if(c.isNull(4)) 0 else c.getLong(4))) }
        } ?: throw IllegalStateException("Không truy cập được thư mục")
        for (item in children) {
            if (item.mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                scanTree(tree,item.id,"$path/${item.name}",source,old,found,visited)
            } else {
                val extension = item.name.substringAfterLast('.',"").lowercase()
                if (!item.mime.startsWith("audio/") && extension !in audioFormats) continue
                val id = "${tree.authority}:${item.id}"
                if (found.containsKey(id)) continue
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree,item.id)
                val previous = old[id]
                val song = if(previous != null && previous.modified == item.modified && previous.size == item.size &&
                    (item.modified > 0 || item.size > 0) && (previous.cover.isBlank() || File(coverDir,previous.cover).exists()))
                    previous.copy(root=source.uri,folder=path,uri=uri.toString())
                else readTags(id,uri,item.name,path,source.uri,item.modified,item.size)
                found[id] = song
            }
        }
    }

    private fun readTags(id: String,uri: Uri,name: String,path: String,root: String,modified: Long,size: Long): Song {
        val retriever = MediaMetadataRetriever()
        var title = name.substringBeforeLast('.',name)
        var artist = "Không rõ nghệ sĩ"; var album = "Không rõ album"; var duration = 0L; var cover = ""
        try {
            retriever.setDataSource(app,uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: title
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: artist
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() } ?: album
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val data = retriever.embeddedPicture
            if (data != null && data.size <= 20 * 1024 * 1024) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data,0,data.size,options)
                var sample = 1
                while (maxOf(options.outWidth,options.outHeight)/sample > 700) sample *= 2
                BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply { inSampleSize=sample })?.let { bitmap ->
                    val filename = MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) } + ".jpg"
                    try { FileOutputStream(File(coverDir,filename)).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG,85,out) }; cover=filename }
                    finally { bitmap.recycle() }
                }
            }
        } catch (_: Exception) { /* File hỏng vẫn hiện tên file, player sẽ báo lỗi nếu không phát được. */ }
        finally { try { retriever.release() } catch (_: Exception) {} }
        return Song(id,uri.toString(),title,artist,album,path,root,duration,name.substringAfterLast('.',"Audio").uppercase(),cover,modified,size)
    }

    fun queueIds(): List<String> = strings(readArray(prefs.getString("resume_queue","[]")))
    fun savePlayback(ids: List<String>,current: String?,position: Long,shuffle: Boolean,repeat: Int) {
        prefs.edit().putString("resume_queue",JSONArray(ids).toString()).putString("resume_id",current)
            .putLong("resume_pos",position.coerceAtLeast(0)).putBoolean("shuffle",shuffle).putInt("repeat",repeat).apply()
    }
}
