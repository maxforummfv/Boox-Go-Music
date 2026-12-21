package com.duongbui.booxgomusic

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** UI native, không WebView. Phần phát nhạc chạy riêng ở PlaybackService. */
@UnstableApi
class MainActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var store: MusicStore
    private lateinit var art: Artwork
    private lateinit var font: Typeface
    private lateinit var root: FrameLayout
    private lateinit var shell: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var wallpaper: ImageView
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var scanning = false
    private var songs: List<Song> = emptyList()
    private var selectedPage = Page.NOW
    private var settingsFrom = Page.NOW
    private var libraryMode = "Bài hát"
    private var libraryGroup: String? = null
    private var selectedPlaylist: String? = null
    private var searchVisible = false
    private var searchQuery = ""
    private var eqScroll = 0
    private var settingsScroll: ScrollView?=null
    private var trackAdapter: TrackAdapter?=null
    private var list: ListView?=null
    private var heroImage: ImageView?=null
    private var heroRecordMark: PlayingMark?=null
    private var heroCoverMark: PlayingMark?=null
    private var heroHasCover=false
    private var eqAdvanced=false
    private var heroName: TextView?=null
    private var heroArtist: TextView?=null
    private var heroMeta: TextView?=null
    private var heroHeart: ImageButton?=null
    private var playControl: ImageButton?=null
    private var shuffleControl: ImageButton?=null
    private var repeatControl: ImageButton?=null
    private var nowCount: TextView?=null
    private var seek: SeekBar?=null
    private var elapsed: TextView?=null
    private var remaining: TextView?=null
    private var miniName: TextView?=null
    private var miniArtist: TextView?=null
    private var miniArt: ImageView?=null
    private var miniPlay: ImageButton?=null
    private var activeId: String?=null
    private var isSeeking=false
    private var themeBitmap: Bitmap?=null
    private var themePreview: ImageView?=null
    private var displaySong: Song?=null
    private var currentFavs: Set<String> = emptySet()

    private enum class Page { LIBRARY, PLAYLIST, FAVORITES, NOW, SETTINGS }
    companion object {
        private const val PICK_FOLDER=101
        private const val PICK_THEME=102
        private const val INK=0xff252525.toInt()
        private const val MUTED=0xff555555.toInt()
        private const val RULE=0xffb8b8b8.toInt()
        private const val WHITE=0xffffffff.toInt()
    }

    private val refresh = object : Runnable {
        override fun run() {
            if (!shouldTick()) return
            updateTime()
            updateMotion()
            scheduleTimeTick()
        }
    }
    // Chỉ cập nhật vùng thời gian khi đang nghe và nhìn thấy trang Đang phát.
    // Đồng bộ theo vị trí thật của ExoPlayer, không dùng đồng hồ tự cộng dồn.
    private fun shouldTick() = started && hasWindowFocus() && selectedPage==Page.NOW && controller?.isPlaying==true && !isSeeking
    private fun scheduleTimeTick() {
        handler.removeCallbacks(refresh)
        if(shouldTick()) handler.postDelayed(refresh, nextProgressTick(controller?.currentPosition ?: 0L))
    }
    private val playbackListener=object: Player.Listener {
        override fun onEvents(player: Player,events: Player.Events) {
            if (!started) return
            val current=player.currentMediaItem?.mediaId
            if (current!=activeId || events.contains(Player.EVENT_TIMELINE_CHANGED) || events.contains(Player.EVENT_MEDIA_METADATA_CHANGED)) {
                activeId=current
                syncPlayer()
                if (selectedPage==Page.NOW) { trackAdapter?.replace(queue()); nowCount?.text="${queue().size} bài" }
            } else {
                updateButtons();updateTime()
                if(events.contains(Player.EVENT_IS_PLAYING_CHANGED)) trackAdapter?.notifyDataSetChanged()
            }
            updateMotion()
            scheduleTimeTick()
        }
        override fun onPlayerError(error: PlaybackException) { if(started) toast("Không phát được bài này. Hãy kiểm tra file và quyền thư mục.") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store=MusicStore.get(this);art=Artwork(this,store)
        font=try { Typeface.createFromAsset(assets,"Bokerlam.ttf") } catch (_: Exception) { Typeface.SERIF }
        songs=store.songs();currentFavs=store.favorites()
        loadTheme()
        root=FrameLayout(this).apply { setBackgroundColor(WHITE) }
        wallpaper=ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})
            setImageBitmap(themeBitmap)
        }
        root.addView(wallpaper,FrameLayout.LayoutParams(-1,-1))
        shell=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        root.addView(shell,FrameLayout.LayoutParams(-1,-1))
        setContentView(root)
        window.navigationBarColor=WHITE;window.statusBarColor=WHITE
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        render()
        if (Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED &&
            !store.prefs.getBoolean("asked_notifications",false)) {
            store.prefs.edit().putBoolean("asked_notifications",true).apply()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),200)
        }
    }

    override fun onStart() {
        super.onStart()
        started=true
        songs=store.songs();currentFavs=store.favorites()
        val token=SessionToken(this,ComponentName(this,PlaybackService::class.java))
        val future=MediaController.Builder(this,token).buildAsync()
        controllerFuture=future
        future.addListener({
            if (!started || controllerFuture!==future) return@addListener
            try {
                controller=future.get()
                controller?.addListener(playbackListener)
                activeId=controller?.currentMediaItem?.mediaId
                syncPlayer()
                if(selectedPage==Page.NOW) {trackAdapter?.replace(queue());nowCount?.text="${queue().size} bài"}
            } catch (_:Exception) { toast("Chưa kết nối được bộ phát nhạc.") }
        }, mainExecutor)
        scheduleTimeTick()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(started) {
            if(hasFocus) { updateTime(); updateMotion() }
            scheduleTimeTick()
        }
    }

    override fun onStop() {
        started=false
        handler.removeCallbacks(refresh)
        controller?.removeListener(playbackListener);controller=null
        controllerFuture?.let(MediaController::releaseFuture);controllerFuture=null
        super.onStop()
    }
    override fun onDestroy() {
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        worker.shutdown()
        handler.removeCallbacksAndMessages(null)
        themeBitmap?.recycle()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig);render(false) }
    @Deprecated("Back button compatibility")
    override fun onBackPressed() {
        when {
            selectedPage==Page.SETTINGS -> changePage(settingsFrom)
            selectedPage==Page.LIBRARY && libraryGroup!=null -> {libraryGroup=null;render()}
            selectedPage==Page.PLAYLIST && selectedPlaylist!=null -> {selectedPlaylist=null;render()}
            selectedPage!=Page.NOW -> changePage(Page.NOW)
            else -> super.onBackPressed()
        }
    }

    override fun onKeyDown(keyCode: Int,event: KeyEvent?): Boolean {
        // Chỉ bắt phím trang nếu người dùng bật; không chiếm phím của NeoReader khi app chạy nền.
        if(store.prefs.getBoolean("page_keys",false) && event?.repeatCount==0) {
            if(keyCode==KeyEvent.KEYCODE_PAGE_UP){previous();return true}
            if(keyCode==KeyEvent.KEYCODE_PAGE_DOWN){next();return true}
        }
        return super.onKeyDown(keyCode,event)
    }

    private fun dp(v: Float)= (v*resources.displayMetrics.density).roundToInt()
    private fun dp(v: Int)=dp(v.toFloat())
    private fun screenWidthDp()=resources.configuration.screenWidthDp.toFloat()
    private fun screenHeightDp()=resources.configuration.screenHeightDp.toFloat()
    private fun textScale()=when(store.prefs.getInt("text_scale",1)){0->1f;2->1.28f;else->1.13f}
    private fun layoutPlan()=nowLayout(screenWidthDp(),screenHeightDp())
    private fun isCompactPortrait()=compactPortrait(screenWidthDp(),screenHeightDp())
    private fun headerHeightDp()=if(isCompactPortrait())54 else if(screenHeightDp()<450)57 else if(screenWidthDp()<380)68 else 78
    private fun navHeightDp()=if(isCompactPortrait())60 else if(screenHeightDp()<450)57 else 72
    // LinearLayout truyền chiều cao còn lại của body vào onMeasure. Lấy chính
    // kích thước được đo, không tính theo pixel quảng cáo hay model thiết bị.
    private fun compactHeightSpec(heightMeasureSpec:Int):Int {
        val header=dp(headerHeightDp())+dp(1)
        val footer=dp(navHeightDp())+dp(1)
        val available=if(View.MeasureSpec.getMode(heightMeasureSpec)==View.MeasureSpec.UNSPECIFIED)
            (dp(screenHeightDp())-header-footer).coerceAtLeast(0)
        else View.MeasureSpec.getSize(heightMeasureSpec)
        val limit=compactPlayerHeightLimit(available,header,footer)
        return View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST)
    }
    private fun listWidthDp()=if(selectedPage==Page.NOW) layoutPlan().queueWidth else screenWidthDp()-28f
    private fun txt(s: String,size: Float=16f,color: Int=INK,lines: Int=1,italic: Boolean=false): TextView =
        TextView(this).apply {
            text=s;setTextColor(color);textSize=size*textScale()
            typeface=if(italic)Typeface.create(font,Typeface.ITALIC) else font
            includeFontPadding=true;maxLines=lines;ellipsize=TextUtils.TruncateAt.END;gravity=Gravity.CENTER_VERTICAL
        }
    private fun vertical()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
    private fun horizontal()=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL }
    private fun panelColor(): Int = if (themeBitmap==null) WHITE else Color.argb((store.prefs.getInt("veil",82)*255/100).coerceIn(0,255),255,255,255)
    private fun pad(v: View,l:Int,t:Int,r:Int,b:Int){v.setPadding(dp(l),dp(t),dp(r),dp(b))}
    private fun addRule(parent: LinearLayout,color: Int=RULE){parent.addView(View(this).apply {setBackgroundColor(color)},LinearLayout.LayoutParams(-1,dp(1)))}
    private fun weight(parent: LinearLayout,child: View){parent.addView(child,if(parent.orientation==LinearLayout.HORIZONTAL)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,0,1f))}
    private fun spacer(parent: LinearLayout,size: Int){parent.addView(View(this),if(parent.orientation==LinearLayout.VERTICAL)LinearLayout.LayoutParams(1,dp(size)) else LinearLayout.LayoutParams(dp(size),1))}
    private fun clicked(v: View,action: ()->Unit) {
        v.isClickable=true;v.isFocusable=true
        val states=StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed),GradientDrawable().apply{setColor(0x22555555);cornerRadius=dp(3).toFloat()})
            addState(intArrayOf(),GradientDrawable().apply{setColor(Color.TRANSPARENT)})
        }
        v.foreground=states
        v.setOnClickListener{action()}
    }
    private fun icon(kind: String,label: String,size: Int=25,touch: Int=48,color: Int=INK,action: ()->Unit): ImageButton =
        ImageButton(this).apply {
            setImageDrawable(MusicIcon(kind,color));scaleType=ImageView.ScaleType.FIT_CENTER
            background=GradientDrawable().apply{setColor(Color.TRANSPARENT)}
            val inset=((touch-size)/2).coerceAtLeast(0)
            pad(this,inset,inset,inset,inset)
            layoutParams=LinearLayout.LayoutParams(dp(touch),dp(touch))
            contentDescription=label
            clicked(this,action)
        }
    private fun outline(label:String, size: Float=15f,action: ()->Unit): TextView = txt(label,size,INK,2).apply {
        gravity=Gravity.CENTER;pad(this,12,9,12,9)
        minHeight=dp(44)
        background=GradientDrawable().apply{setColor(panelColor());setStroke(dp(1),0xff777777.toInt());cornerRadius=dp(4).toFloat()}
        clicked(this,action)
    }
    private fun toast(text: String) { Toast.makeText(this,text,Toast.LENGTH_SHORT).show() }
    private fun currentSong(): Song? = songs.firstOrNull { it.id==controller?.currentMediaItem?.mediaId } ?: songs.firstOrNull { it.id==store.prefs.getString("resume_id",null) } ?: songs.firstOrNull()
    private fun queue(): List<Song> {
        val map=songs.associateBy { it.id }
        val c=controller
        val items=if(c!=null && c.mediaItemCount>0) (0 until c.mediaItemCount).mapNotNull {map[c.getMediaItemAt(it).mediaId]} else store.queueIds().mapNotNull(map::get)
        return items.ifEmpty { songs }
    }

    private fun changePage(page: Page) {
        if(page==Page.SETTINGS && selectedPage!=Page.SETTINGS) {settingsFrom=selectedPage;eqScroll=0}
        if(page!=Page.SETTINGS && selectedPage==Page.SETTINGS) settingsScroll=null
        selectedPage=page
        render(true)
    }
    private fun clearRefs() {
        trackAdapter=null;list=null;heroImage=null;heroRecordMark=null;heroCoverMark=null;heroHasCover=false;heroName=null;heroArtist=null;heroMeta=null;heroHeart=null;playControl=null;shuffleControl=null;repeatControl=null
        seek=null;elapsed=null;remaining=null;nowCount=null;miniName=null;miniArtist=null;miniArt=null;miniPlay=null;settingsScroll=null;themePreview=null
        displaySong=null;isSeeking=false
    }
    /** Layout không cuộn toàn màn hình: header + thanh nav cố định, list tự cuộn. */
    private fun render(animate: Boolean=false) {
        if(!::shell.isInitialized)return
        eqScroll=settingsScroll?.scrollY ?: eqScroll
        handler.removeCallbacks(refresh)
        if(::body.isInitialized) body.animate().cancel()
        clearRefs();shell.removeAllViews()
        shell.setPadding(dp(if(screenWidthDp()<360)10 else 14),0,dp(if(screenWidthDp()<360)10 else 14),0)
        makeHeader()
        addRule(shell,INK)
        body=vertical().apply { setBackgroundColor(panelColor()) }
        shell.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        when(selectedPage) {
            Page.NOW->makeNow()
            Page.LIBRARY->makeLibrary()
            Page.PLAYLIST->makePlaylists()
            Page.FAVORITES->makeFavorites()
            Page.SETTINGS->makeSettings()
        }
        addRule(shell,INK);makeNav()
        syncPlayer()
        if(animate) {
            // E-Ink chuyển trang ngay, chỉ cập nhật các vùng nhỏ khi đang nghe.
            // Tiêu chuẩn giữ hiệu ứng chuyển trang ngắn cho màn hình thường.
            when(store.prefs.getInt("animation",1)) {
                2 -> { body.alpha=.52f;body.translationY=dp(6).toFloat()
                    body.animate().alpha(1f).translationY(0f).setDuration(220).start() }
            }
        }
    }

    private fun makeHeader() {
        val header=FrameLayout(this).apply{setBackgroundColor(panelColor())}
        val compact=isCompactPortrait()
        shell.addView(header,LinearLayout.LayoutParams(-1,dp(headerHeightDp())))
        val decor=HeaderArt(this)
        if(!compact && screenWidthDp()>=480 && screenHeightDp()>=450) {
            val artWidth=(screenWidthDp()*.33f).coerceAtMost(186f)
            header.addView(decor,FrameLayout.LayoutParams(dp(artWidth),dp(57),Gravity.CENTER_VERTICAL or Gravity.END).apply {rightMargin=dp(73)})
        }
        val row=horizontal();header.addView(row,FrameLayout.LayoutParams(-1,-1))
        val mark=ImageView(this).apply{setImageDrawable(MusicIcon("wave",INK));scaleType=ImageView.ScaleType.FIT_CENTER;pad(this,2,2,2,2)}
        row.addView(mark,LinearLayout.LayoutParams(dp(if(compact)24 else 29),dp(if(compact)24 else 30)))
        spacer(row,if(compact)6 else 8)
        val brand=vertical()
        val title=txt("Boox Go Music",if(compact)17.5f else if(screenWidthDp()<360)19f else if(screenWidthDp()<420)22f else 26f,INK,1,true).apply {
            // Thương hiệu luôn nằm gọn trong vùng header kể cả khi tăng cỡ chữ.
            setAutoSizeTextTypeUniformWithConfiguration(15, (textSize/resources.displayMetrics.scaledDensity).roundToInt().coerceAtLeast(16),1,TypedValue.COMPLEX_UNIT_SP)
        }
        brand.addView(title,LinearLayout.LayoutParams(-1,dp(if(compact)29 else if(screenHeightDp()<450)33 else 43)));brand.addView(txt("A Music Player by Dương Bùi",if(compact)9.5f else if(screenWidthDp()<390)10.5f else 12.5f,MUTED,1,true).apply {
            setAutoSizeTextTypeUniformWithConfiguration(9,(textSize/resources.displayMetrics.scaledDensity).roundToInt().coerceAtLeast(10),1,TypedValue.COMPLEX_UNIT_SP)
        },LinearLayout.LayoutParams(-1,dp(if(compact)16 else 21)))
        weight(row,brand)
        row.addView(icon("search","Tìm nhạc",if(compact)20 else 23,42){searchVisible=true;searchQuery="";libraryGroup=null;libraryMode="Bài hát";changePage(Page.LIBRARY)})
        row.addView(icon("settings","Cài đặt",if(compact)20 else 23,42){ if(selectedPage==Page.SETTINGS)changePage(settingsFrom) else changePage(Page.SETTINGS)})
    }
    private fun makeNav() {
        val nav=horizontal().apply{setBackgroundColor(panelColor())}
        val compact=isCompactPortrait()
        shell.addView(nav,LinearLayout.LayoutParams(-1,dp(navHeightDp())))
        listOf(Triple(Page.NOW,"headphones","Đang phát"),Triple(Page.PLAYLIST,"list","Playlist"),Triple(Page.FAVORITES,"heart","Yêu thích"),Triple(Page.LIBRARY,"library","Thư viện")).forEach { (page,kind,label) ->
            val item=vertical().apply {gravity=Gravity.CENTER;pad(this,0,5,0,3)}
            val color=if(selectedPage==page) INK else MUTED
            val img=ImageView(this).apply{setImageDrawable(MusicIcon(if(page==Page.FAVORITES&&selectedPage==page)"heartfill" else kind,color))}
            item.addView(img,LinearLayout.LayoutParams(dp(if(compact)22 else 26),dp(if(compact)22 else 26)))
            item.addView(txt(label,if(compact)11.5f else if(screenWidthDp()<390)12.5f else 14.5f,color).apply{
                gravity=Gravity.CENTER
                setAutoSizeTextTypeUniformWithConfiguration(10,(textSize/resources.displayMetrics.scaledDensity).roundToInt().coerceAtLeast(11),1,TypedValue.COMPLEX_UNIT_SP)
            },LinearLayout.LayoutParams(-1,dp(if(compact)20 else 23)))
            spacer(item,2)
            item.addView(View(this).apply{setBackgroundColor(if(selectedPage==page)INK else Color.TRANSPARENT)},LinearLayout.LayoutParams(dp(51),dp(2)))
            nav.addView(item,LinearLayout.LayoutParams(0,-1,1f));item.contentDescription=label;clicked(item){changePage(page)}
        }
    }

    /** Hero bất đối xứng. Khu transport có chiều cao riêng và lề dưới 10dp, không thể đè đường phân cách. */
    private fun makeNow() {
        val plan=layoutPlan()
        val compact=plan.compactPortrait
        val compactShort=compact && screenHeightDp()<600f
        // Màn di động đủ cao: giữ transport cố định, chỉ vùng ảnh/thông tin có thể
        // cuộn nếu font hệ thống lớn. Màn cực thấp: cuộn cả player để truy cập mọi nút.
        val player=if(compact && !compactShort) object:LinearLayout(this){
            init { orientation=VERTICAL }
            override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
                super.onMeasure(widthMeasureSpec,compactHeightSpec(heightMeasureSpec))
            }
        } else vertical()
        val queuePanel=vertical()
        if(compact){
            if(compactShort){
                val scroll=object:ScrollView(this){
                    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
                        super.onMeasure(widthMeasureSpec,compactHeightSpec(heightMeasureSpec))
                    }
                }.apply{isFillViewport=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(player)}
                body.addView(scroll,LinearLayout.LayoutParams(-1,-2))
            }else body.addView(player,LinearLayout.LayoutParams(-1,-2))
            addRule(body,INK);weight(body,queuePanel)
        } else if(plan.twoPane) {
            // Màn ngang: người nghe vẫn thấy điều khiển và danh sách cùng lúc.
            val split=horizontal().apply{gravity=Gravity.TOP}
            weight(body,split)
            val playerScroll=ScrollView(this).apply{isFillViewport=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(player)}
            split.addView(playerScroll,LinearLayout.LayoutParams(0,-1,1.04f))
            spacer(split,8)
            split.addView(View(this).apply{setBackgroundColor(INK)},LinearLayout.LayoutParams(dp(1),-1))
            spacer(split,8)
            split.addView(queuePanel,LinearLayout.LayoutParams(0,-1,1f))
        } else if(plan.shortScreen) {
            // Màn dọc thấp: cuộn khu điều khiển độc lập, không che hàng phát nhạc.
            val playerScroll=ScrollView(this).apply{isFillViewport=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(player)}
            body.addView(playerScroll,LinearLayout.LayoutParams(-1,0,2.5f))
            addRule(body,INK);body.addView(queuePanel,LinearLayout.LayoutParams(-1,0,1f))
        } else {
            body.addView(player,LinearLayout.LayoutParams(-1,-2))
            addRule(body,INK);weight(body,queuePanel)
        }
        val hero=horizontal().apply {pad(this,6,if(compact)4 else 12,6,if(compact)3 else 8)}
        if(compact && !compactShort){
            val heroScroll=ScrollView(this).apply{
                isFillViewport=false;overScrollMode=View.OVER_SCROLL_NEVER
                addView(hero,FrameLayout.LayoutParams(-1,-2))
            }
            player.addView(heroScroll,LinearLayout.LayoutParams(-1,-2,1f))
        }else player.addView(hero,LinearLayout.LayoutParams(-1,-2))
        heroImage=ImageView(this).apply {background=GradientDrawable().apply{setColor(0x11ffffff);setStroke(dp(1),0xffaaaaaa.toInt())}}
        val coverSize=plan.cover
        // Hai vùng overlay có kích thước cố định; ảnh nằm nguyên vị trí.
        val coverFrame=FrameLayout(this)
        coverFrame.addView(heroImage,FrameLayout.LayoutParams(-1,-1))
        heroRecordMark=PlayingMark(this,INK,record=true).apply{visibility=View.GONE}
        heroCoverMark=PlayingMark(this,INK,badge=true).apply{visibility=View.GONE}
        val markSize=dp((coverSize*.23f).coerceIn(22f,60f))
        coverFrame.addView(heroRecordMark,FrameLayout.LayoutParams(markSize,markSize,Gravity.CENTER))
        coverFrame.addView(heroCoverMark,FrameLayout.LayoutParams(dp(28),dp(28),Gravity.BOTTOM or Gravity.END).apply{setMargins(0,0,dp(5),dp(5))})
        hero.addView(coverFrame,LinearLayout.LayoutParams(dp(coverSize),dp(coverSize)))
        spacer(hero,if(compact)10 else if(plan.playerWidth<350)8 else 14)
        val details=vertical().apply {gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(coverSize)}
        hero.addView(details,LinearLayout.LayoutParams(0,-2,1f))
        val h=horizontal()
        val label=txt("ĐANG PHÁT",if(compact)9f else 11f,MUTED).apply {letterSpacing=.10f}
        weight(h,label)
        heroHeart=icon("heart","Thêm vào yêu thích",if(compact)19 else 22,44){ currentSong()?.let { toggleHeart(it.id) } }
        heroHeart?.let(h::addView)
        h.addView(icon("more","Tùy chọn bài hát",if(compact)17 else 20,40){currentSong()?.let{songMenu(it)}})
        details.addView(h,LinearLayout.LayoutParams(-1,dp(44)))
        heroName=txt("Chưa có nhạc",if(compact)16.5f else if(plan.playerWidth<340)19f else if(plan.playerWidth>520)26f else 23f,INK,if(compact)2 else if(plan.playerWidth<410)3 else 2,true)
        heroArtist=txt("",if(compact)12.5f else 17f,MUTED,if(compact)1 else 2)
        heroMeta=txt("",if(compact)10.5f else 12f,MUTED,if(compact)1 else 2)
        if(compact){heroName?.includeFontPadding=false;heroArtist?.includeFontPadding=false;heroMeta?.includeFontPadding=false}
        details.addView(heroName);spacer(details,if(compact)2 else 3);details.addView(heroArtist)
        spacer(details,if(compact)3 else 8);addRule(details,0xffc0c0c0.toInt());spacer(details,if(compact)3 else 7);details.addView(heroMeta)

        val controls=vertical().apply{pad(this,7,1,7,if(compact)4 else 10)}
        player.addView(controls,LinearLayout.LayoutParams(-1,-2))
        seek=SeekBar(this).apply {
            max=10000;styleSlider(this);pad(this,8,0,8,0);contentDescription="Vị trí phát nhạc"
            setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar?) {isSeeking=true;handler.removeCallbacks(refresh)}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val c=controller;val duration=c?.duration ?: 0L
                    if(c!=null && duration>0) c.seekTo(duration*(seekBar?.progress ?: 0)/10000)
                    isSeeking=false
                    // Không giật về vị trí cũ trong thời gian controller nhận lệnh seek.
                    handler.removeCallbacks(refresh)
                    handler.postDelayed({if(started){updateTime();scheduleTimeTick()}},180)
                }
                override fun onProgressChanged(bar: SeekBar?,value: Int,fromUser: Boolean) {
                    if(fromUser){val d=controller?.duration?.takeIf{it>0} ?: currentSong()?.duration ?: 0;val pos=d*value/10000;elapsed?.text=formatTime(pos);remaining?.text="−"+formatTime(d-pos)}
                }
            })
        }
        controls.addView(seek,LinearLayout.LayoutParams(-1,dp(if(compact)23 else 25)))
        val time=horizontal()
        elapsed=txt("00:00",if(compact)11.5f else 13f,MUTED);remaining=txt("−00:00",if(compact)11.5f else 13f,MUTED)
        weight(time,elapsed!!);time.addView(remaining)
        controls.addView(time,LinearLayout.LayoutParams(-1,-2))
        // Hàng nút là vùng riêng 68dp; nút Play chỉ 58dp. Không tràn khỏi hàng.
        val transport=horizontal().apply{gravity=Gravity.CENTER}
        controls.addView(transport,LinearLayout.LayoutParams(-1,dp(if(compact)54 else 70)))
        fun transportSlot(button: ImageButton){
            val frame=FrameLayout(this);val params=button.layoutParams as LinearLayout.LayoutParams
            frame.addView(button,FrameLayout.LayoutParams(params.width,params.height,Gravity.CENTER))
            transport.addView(frame,LinearLayout.LayoutParams(0,-1,1f))
        }
        shuffleControl=icon("shuffle","Phát ngẫu nhiên",if(compact)23 else 27,48,MUTED){ controller?.let{it.shuffleModeEnabled=!it.shuffleModeEnabled};updateButtons() }
        transportSlot(shuffleControl!!)
        transportSlot(icon("back","Bài trước",if(compact)24 else 28,48){previous()})
        playControl=icon("play","Phát hoặc tạm dừng",if(compact)26 else 30,if(compact)48 else 58,WHITE){togglePlay()}.apply {
            background=GradientDrawable().apply{shape=GradientDrawable.OVAL;setColor(0xff333333.toInt());setStroke(dp(1),0xff333333.toInt())}
        }
        transportSlot(playControl!!)
        transportSlot(icon("next","Bài tiếp",if(compact)24 else 28,48){next()})
        repeatControl=icon("repeat","Lặp lại",if(compact)23 else 27,48,MUTED){controller?.let{it.repeatMode=(it.repeatMode+1)%3};updateButtons()}
        transportSlot(repeatControl!!)
        val head=horizontal().apply{pad(this,3,if(compact)0 else 2,0,if(compact)0 else 2)}
        head.addView(icon("list","Danh sách phát",if(compact)19 else 22,if(compact)40 else 43){changePage(Page.PLAYLIST)})
        weight(head,txt("Danh sách phát",if(compact)16.5f else if(plan.queueWidth<360)17f else 21f,INK,if(compact)1 else 2))
        nowCount=txt("${queue().size} bài",if(compact)11.5f else 13f,MUTED)
        head.addView(nowCount)
        head.addView(icon("right","Mở thư viện",16,36){changePage(Page.LIBRARY)})
        queuePanel.addView(head,LinearLayout.LayoutParams(-1,-2))
        if(songs.isEmpty()) {
            val empty=vertical().apply{gravity=Gravity.CENTER;pad(this,12,12,12,12)}
            empty.addView(txt("Chưa có bài hát",19f,MUTED,2).apply{gravity=Gravity.CENTER})
            spacer(empty,10);empty.addView(outline("Chọn thư mục nhạc"){pickFolder()})
            weight(queuePanel,empty)
        } else makeSongList(queuePanel,queue())
    }
    private fun makeTitle(label:String,actionLabel:String?=null,action:(()->Unit)?=null) {
        val top=horizontal().apply{pad(this,4,5,4,5)}
        if(selectedPage==Page.SETTINGS)top.addView(icon("left","Quay lại",23,44){changePage(settingsFrom)})
        weight(top,txt(label,25f,INK,2))
        if(actionLabel!=null && action!=null)top.addView(outline(actionLabel,14f,action))
        body.addView(top,LinearLayout.LayoutParams(-1,dp(62)))
    }
    private fun makeLibrary() {
        makeTitle("Thư viện","+ Nhạc"){pickFolder()}
        val tabs=horizontal()
        listOf("Bài hát","Album","Nghệ sĩ","Thư mục").forEach { mode->
            val col=vertical().apply{gravity=Gravity.CENTER}
            col.addView(txt(mode,14f,if(libraryMode==mode)INK else MUTED).apply {gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(36)))
            col.addView(View(this).apply{setBackgroundColor(if(libraryMode==mode)INK else Color.TRANSPARENT)},LinearLayout.LayoutParams(-1,dp(2)))
            tabs.addView(col,LinearLayout.LayoutParams(0,-2,1f));clicked(col){libraryMode=mode;libraryGroup=null;render()}
        }
        body.addView(tabs);addRule(body)
        if(searchVisible){
            val row=horizontal()
            val field=EditText(this).apply {
                typeface=font;textSize=16f;setSingleLine(true);setText(searchQuery);setSelection(text.length);hint="Tìm tên bài, nghệ sĩ…"
                addTextChangedListener(object: TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?,start:Int,count:Int,after:Int){}
                    override fun onTextChanged(s: CharSequence?,start:Int,before:Int,count:Int){searchQuery=s.toString();if(libraryMode=="Bài hát"||libraryGroup!=null)trackAdapter?.replace(libraryTracks())}
                    override fun afterTextChanged(s: Editable?){}
                })
            }
            weight(row,field);row.addView(icon("close","Đóng tìm kiếm",22,44){searchVisible=false;searchQuery="";(getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(field.windowToken,0);render()})
            body.addView(row)
        }
        if(libraryMode!="Bài hát" && libraryGroup==null) {
            val groups=songs.filter { matches(it,searchQuery) }.groupBy { groupValue(it) }.toSortedMap(compareBy { normalized(it) })
            val scroll=ScrollView(this);val col=vertical()
            groups.forEach{(name,items) -> col.addView(groupRow(name,"${items.size} bài",if(libraryMode=="Thư mục")"folder" else "disc"){libraryGroup=name;render()});addRule(col)}
            if(groups.isEmpty()) col.addView(txt("Chưa có bài hát",17f,MUTED,2))
            scroll.addView(col);weight(body,scroll)
        } else {
            libraryGroup?.let { body.addView(groupRow(it,"","left"){libraryGroup=null;render()}) }
            makeSongList(body,libraryTracks())
        }
        makeMini()
    }
    private fun groupValue(s:Song)=when(libraryMode){"Album"->s.album;"Nghệ sĩ"->s.artist;"Thư mục"->s.folder;else->""}
    private fun libraryTracks()=songs.filter{matches(it,searchQuery)&&(libraryGroup==null || groupValue(it)==libraryGroup)}
    private fun groupRow(name:String,count:String,kind:String,action:()->Unit): LinearLayout {
        val row=horizontal().apply{pad(this,6,5,5,5);minimumHeight=dp(58)}
        row.addView(ImageView(this).apply{setImageDrawable(MusicIcon(kind,INK))},LinearLayout.LayoutParams(dp(24),dp(24)))
        spacer(row,10);weight(row,txt(name,17f,INK,2));row.addView(txt(count,13f,MUTED));spacer(row,6)
        row.addView(ImageView(this).apply{setImageDrawable(MusicIcon("right",MUTED))},LinearLayout.LayoutParams(dp(16),dp(16)));clicked(row,action);return row
    }
    private fun makeFavorites() {
        makeTitle("Yêu thích")
        makeSongList(body,songs.filter { it.id in currentFavs })
        makeMini()
    }
    private fun makePlaylists() {
        val p=store.playlists().firstOrNull { it.id==selectedPlaylist }
        if(p==null){
            makeTitle("Playlist","+ Tạo"){newPlaylist()}
            val col=vertical();val scroll=ScrollView(this)
            store.playlists().forEach { item ->
                val row=horizontal()
                val count=item.ids.count{id->songs.any{it.id==id}}
                val g=groupRow(item.name,"${count} bài","list"){selectedPlaylist=item.id;render()}
                row.addView(g,LinearLayout.LayoutParams(0,-2,1f))
                row.addView(icon("more","Tùy chọn playlist",20,44){playlistMenu(item)})
                col.addView(row);addRule(col)
            }
            if(store.playlists().isEmpty()) col.addView(txt("Chưa có playlist. Tạo danh sách nhạc của riêng ông.",16f,MUTED,3).apply{pad(this,8,14,8,14)})
            scroll.addView(col);weight(body,scroll)
        }else{
            val top=horizontal()
            top.addView(icon("left","Danh sách playlist",22,44){selectedPlaylist=null;render()})
            weight(top,txt(p.name,22f,INK,2))
            top.addView(outline("+ Bài",14f){playlistChooseSongs(p)})
            body.addView(top)
            val map=songs.associateBy { it.id }
            makeSongList(body,p.ids.mapNotNull(map::get))
        }
        makeMini()
    }
    private fun makeMini() {
        addRule(body,INK)
        val row=horizontal().apply{pad(this,4,6,2,6)}
        miniArt=ImageView(this)
        row.addView(miniArt,LinearLayout.LayoutParams(dp(47),dp(47)));spacer(row,9)
        val col=vertical()
        miniName=txt("Chưa có nhạc",16f,INK,1)
        miniArtist=txt("",13f,MUTED,1)
        col.addView(miniName);col.addView(miniArtist)
        clicked(col){changePage(Page.NOW)};row.addView(col,LinearLayout.LayoutParams(0,-2,1f))
        miniPlay=icon("play","Phát hoặc tạm dừng",25,48){togglePlay()}
        row.addView(miniPlay)
        row.addView(icon("next","Bài tiếp",25,48){next()})
        body.addView(row,LinearLayout.LayoutParams(-1,dp(65)))
    }

    private fun makeSongList(parent: LinearLayout,items: List<Song>) {
        val lv=ListView(this).apply{
            setBackgroundColor(Color.TRANSPARENT)
            cacheColorHint=Color.TRANSPARENT;isVerticalScrollBarEnabled=true
            divider=android.graphics.drawable.ColorDrawable(RULE);dividerHeight=dp(1)
            isFastScrollEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER;choiceMode=ListView.CHOICE_MODE_NONE
        }
        val a=TrackAdapter(items);lv.adapter=a
        trackAdapter=a;list=lv
        weight(parent,lv)
    }
    /** Mỗi hàng có nút tim riêng luôn hiển thị, không mở menu. ListView tái sử dụng view. */
    private inner class TrackAdapter(private var items: List<Song>): BaseAdapter(){
        fun replace(newItems:List<Song>){items=newItems;notifyDataSetChanged()}
        fun snapshot()=items
        override fun getCount()=items.size
        override fun getItem(pos:Int)=items[pos]
        override fun getItemId(pos:Int)=items[pos].id.hashCode().toLong()
        override fun hasStableIds()=true
        override fun getView(position:Int,convertView:View?,parent:ViewGroup?):View{
            val row=(convertView as? TrackRow) ?: TrackRow()
            val song=items[position]
            row.bind(song,position,song.id==controller?.currentMediaItem?.mediaId)
            row.setOnClickListener{startTrack(song,items)}
            return row
        }
    }
    private inner class TrackRow: LinearLayout(this@MainActivity){
        private val compact=selectedPage==Page.NOW && isCompactPortrait()
        private val index=txt("",if(compact)10.5f else 12f,MUTED,1,true).apply{gravity=Gravity.CENTER}
        private val pulse=PlayingMark(this@MainActivity,WHITE).apply{visibility=View.GONE}
        private var rowNumber=0
        private var rowActive=false
        private val image=ImageView(this@MainActivity).apply {scaleType=ImageView.ScaleType.CENTER_CROP}
        private val title=txt("",if(compact)14f else 16f,INK,1)
        private val artist=txt("",if(compact)11.5f else 12.8f,MUTED,1)
        private val duration=txt("",if(compact)11f else 12.5f,MUTED)
        private val heart=icon("heart","Yêu thích",if(compact)19 else 21,44){ bound?.let{toggleHeart(it.id)} }
        private val more=icon("more","Tùy chọn",if(compact)16 else 18,34){ bound?.let{songMenu(it)} }
        private var bound:Song?=null
        init{
            orientation=HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;pad(this,3,3,0,3)
            minimumHeight=dp(if(compact) (if(store.prefs.getBoolean("compact_rows",false))50 else 55)
                else if(store.prefs.getBoolean("compact_rows",false))57 else 67)
            val indexFrame=FrameLayout(this@MainActivity)
            indexFrame.addView(index,FrameLayout.LayoutParams(-1,-1))
            indexFrame.addView(pulse,FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER))
            addView(indexFrame,LayoutParams(dp(if(compact)21 else 25),dp(30)));spacer(this,if(compact)3 else 4)
            val imageSize=dp(if(compact)35 else 43)
            addView(image,LayoutParams(imageSize,imageSize));spacer(this,if(compact)6 else 9)
            val text=vertical();text.addView(title);text.addView(artist);addView(text,LayoutParams(0,-2,1f))
            if(listWidthDp()>=335) {spacer(this,3);addView(duration,LayoutParams(-2,-2))}
            addView(heart);addView(more)
            isClickable=true;isFocusable=false
        }
        fun bind(song:Song,pos:Int,active:Boolean){
            bound=song
            val fg=if(active) WHITE else INK;val secondary=if(active)0xffeeeeee.toInt() else MUTED
            setBackgroundColor(if(active) (if(themeBitmap==null) 0xff393939.toInt() else 0xe6393939.toInt()) else Color.TRANSPARENT)
            rowNumber=pos+1;rowActive=active
            index.setTextColor(secondary);motion(currentPhase(), motionEnabled())
            title.text=song.title;title.setTextColor(fg);artist.text=song.artist;artist.setTextColor(secondary)
            duration.text=if(song.duration>0)formatTime(song.duration) else "–:–";duration.setTextColor(secondary)
            art.bind(image,song)
            val checked=song.id in currentFavs
            heart.setImageDrawable(MusicIcon(if(checked)"heartfill" else "heart",fg));heart.contentDescription=if(checked)"Bỏ yêu thích ${song.title}" else "Thêm yêu thích ${song.title}"
            more.setImageDrawable(MusicIcon("more",fg));more.contentDescription="Tùy chọn ${song.title}"
        }
        fun motion(phase:Int, animate:Boolean) {
            val playing=rowActive && bound?.id==controller?.currentMediaItem?.mediaId && controller?.isPlaying==true
            val moving=playing && animate
            val desired=if(moving)View.VISIBLE else View.GONE
            if(pulse.visibility!=desired)pulse.visibility=desired
            val indexVisibility=if(moving)View.INVISIBLE else View.VISIBLE
            if(index.visibility!=indexVisibility)index.visibility=indexVisibility
            val label=if(playing)"♪" else String.format("%02d",rowNumber)
            if(index.text!=label)index.text=label
            if(moving)pulse.frame(phase)
        }
    }
    private fun currentPhase()=playbackPhase(controller?.currentPosition ?: 0L,false)
    private fun motionEnabled()=selectedPage==Page.NOW && store.prefs.getInt("animation",1)!=0
    private fun updateMotion(){
        val enabled=motionEnabled() && controller?.isPlaying==true
        val phase=currentPhase()
        fun show(mark:PlayingMark?, visible:Boolean){
            mark ?: return
            val next=if(visible)View.VISIBLE else View.GONE
            if(mark.visibility!=next)mark.visibility=next
            if(visible)mark.frame(phase)
        }
        show(heroRecordMark,enabled&&!heroHasCover)
        show(heroCoverMark,enabled&&heroHasCover)
        // Chỉ invalidate biểu tượng trong các hàng đang nhìn thấy; không refresh adapter mỗi giây.
        list?.let { lv -> for(i in 0 until lv.childCount) (lv.getChildAt(i) as? TrackRow)?.motion(phase,enabled) }
    }

    private fun toggleHeart(id:String) {
        val checked=store.favorite(id);currentFavs=store.favorites()
        heroHeart?.setImageDrawable(MusicIcon(if(currentSong()?.id in currentFavs)"heartfill" else "heart",INK))
        if(selectedPage==Page.FAVORITES)trackAdapter?.replace(songs.filter{it.id in currentFavs}) else trackAdapter?.notifyDataSetChanged()
        // Chỉ đổi biểu tượng, không phát nhạc khi chạm tim.
        toast(if(checked)"Đã thêm yêu thích" else "Đã bỏ yêu thích")
    }

    private fun syncPlayer() {
        val s=currentSong()
        if(s?.id!=displaySong?.id || s!=displaySong || heroName?.text=="Chưa có nhạc") {
            heroName?.text=s?.title ?: "Chưa có nhạc"
            heroArtist?.text=s?.artist ?: ""
            heroMeta?.text=s?.let { "${it.format} · ${it.album}" } ?: "Chọn thư mục chứa nhạc"
            heroImage?.let{heroHasCover=art.bind(it,s)}
            miniName?.text=s?.title ?: "Chưa có nhạc";miniArtist?.text=s?.artist ?: ""
            miniArt?.let{art.bind(it,s)}
            displaySong=s
        }
        heroHeart?.setImageDrawable(MusicIcon(if(s?.id in currentFavs)"heartfill" else "heart",INK))
        heroHeart?.contentDescription=if(s?.id in currentFavs)"Bỏ yêu thích" else "Thêm yêu thích"
        updateButtons();updateTime();trackAdapter?.notifyDataSetChanged();updateMotion();scheduleTimeTick()
    }
    private fun updateButtons() {
        val c=controller;val playing=c?.isPlaying==true
        playControl?.setImageDrawable(MusicIcon(if(playing)"pause" else "play",WHITE))
        playControl?.contentDescription=if(playing)"Tạm dừng" else "Phát nhạc"
        miniPlay?.setImageDrawable(MusicIcon(if(playing)"pause" else "play",INK))
        shuffleControl?.setImageDrawable(MusicIcon("shuffle",if(c?.shuffleModeEnabled==true)INK else 0xff777777.toInt()))
        shuffleControl?.isSelected=c?.shuffleModeEnabled==true
        repeatControl?.setImageDrawable(MusicIcon(if(c?.repeatMode==Player.REPEAT_MODE_ONE)"repeat1" else "repeat",if(c?.repeatMode!=null&&c.repeatMode!=0)INK else 0xff777777.toInt()))
    }
    private fun updateTime() {
        if(isSeeking)return
        val c=controller
        val d=c?.duration?.takeIf{it>0} ?: currentSong()?.duration ?: 0L
        val pos=c?.currentPosition?.coerceAtLeast(0) ?: 0L
        val progress=if(d>0)(pos.coerceAtMost(d)*10000/d).toInt() else 0
        seek?.let { if(it.progress!=progress) it.setProgress(progress,false)
            val enabled=c?.currentMediaItem!=null&&d>0
            if(it.isEnabled!=enabled)it.isEnabled=enabled }
        val e=formatTime(pos);val r="−"+formatTime((d-pos).coerceAtLeast(0L))
        elapsed?.let {if(it.text!=e)it.text=e};remaining?.let{if(it.text!=r)it.text=r}
    }
    private fun startTrack(song:Song,items:List<Song>) {
        val c=controller ?: return toast("Bộ phát đang kết nối, thử lại sau.")
        val source=items.ifEmpty{listOf(song)}
        val i=source.indexOfFirst{it.id==song.id}.coerceAtLeast(0)
        c.setMediaItems(source.map { it.toMediaItem(store) },i,0L);c.prepare();c.play()
    }
    private fun togglePlay() {
        val c=controller ?: return toast("Bộ phát đang kết nối.")
        if(c.isPlaying || c.playWhenReady){c.pause();return}
        if(c.mediaItemCount==0) {currentSong()?.let{startTrack(it,queue())} ?: pickFolder();return}
        if(c.playbackState==Player.STATE_IDLE)c.prepare()
        if(c.playbackState==Player.STATE_ENDED)c.seekToDefaultPosition(0)
        c.play()
    }
    private fun previous() {controller?.let {if(it.hasPreviousMediaItem())it.seekToPreviousMediaItem() else it.seekTo(0L);if(!it.isPlaying)it.play()}}
    private fun next(){controller?.let {if(it.hasNextMediaItem()){it.seekToNextMediaItem();it.play()} else if(it.repeatMode!=Player.REPEAT_MODE_OFF && it.mediaItemCount>0){it.seekToDefaultPosition(0);it.play()}}}

    private fun songMenu(song:Song){
        val labels=mutableListOf(if(song.id in currentFavs)"Bỏ yêu thích" else "Thêm yêu thích","Thêm vào playlist","Chỉnh thông tin hiển thị")
        val p=store.playlists().firstOrNull { it.id==selectedPlaylist }
        if(selectedPage==Page.PLAYLIST&&p!=null) labels.add("Bỏ khỏi playlist này")
        AlertDialog.Builder(this).setTitle(song.title).setItems(labels.toTypedArray()){_,i->
            when(i){0->toggleHeart(song.id);1->addToPlaylist(song);2->editSong(song);3->{if(p!=null){store.savePlaylists(store.playlists().map{if(it.id==p.id)it.copy(ids=it.ids-song.id) else it});render()}}}
        }.setNegativeButton("Đóng",null).show()
    }
    private fun editSong(song:Song) {
        val col=vertical().apply{pad(this,18,4,18,4)}
        fun field(label:String,value:String): EditText {col.addView(txt(label,13f,MUTED));return EditText(this).apply{typeface=font;setText(value);setSingleLine(true);col.addView(this)}}
        val name=field("Tên bài",song.title);val artist=field("Nghệ sĩ",song.artist);val album=field("Album",song.album)
        AlertDialog.Builder(this).setTitle("Sửa thông tin hiển thị").setView(col).setPositiveButton("Lưu"){_,_->
            store.saveEdit(song.id,SongEdit(name.text.toString().ifBlank{song.title},artist.text.toString(),album.text.toString()))
            songs=store.songs();render()
        }.setNegativeButton("Hủy",null).show()
    }
    private fun newPlaylist(addId: String?=null) {
        val input=EditText(this).apply{typeface=font;hint="Tên playlist";setSingleLine()}
        AlertDialog.Builder(this).setTitle("Tạo playlist").setView(input).setPositiveButton("Tạo"){_,_->
            val name=input.text.toString().trim();if(name.isBlank())return@setPositiveButton
            val p=Playlist(UUID.randomUUID().toString(),name,listOfNotNull(addId))
            store.savePlaylists(store.playlists()+p)
            if(addId==null){selectedPlaylist=p.id;changePage(Page.PLAYLIST)}else toast("Đã thêm vào playlist")
        }.setNegativeButton("Hủy",null).show()
    }
    private fun addToPlaylist(song: Song) {
        val ps=store.playlists()
        val labels=ps.map{it.name+(if(song.id in it.ids)" ✓" else "")}+"+ Tạo playlist mới"
        AlertDialog.Builder(this).setTitle("Chọn playlist").setItems(labels.toTypedArray()){_,i->
            if(i==ps.size)newPlaylist(song.id) else {val p=ps[i];store.savePlaylists(ps.map{if(it.id==p.id)it.copy(ids=(it.ids+song.id).distinct()) else it});toast("Đã thêm vào playlist")}
        }.show()
    }
    private fun playlistChooseSongs(p:Playlist) {
        val checked=songs.map{it.id in p.ids}.toBooleanArray()
        AlertDialog.Builder(this).setTitle("Chọn bài hát").setMultiChoiceItems(songs.map{it.title}.toTypedArray(),checked){_,i,b->checked[i]=b}
            .setPositiveButton("Lưu"){_,_->store.savePlaylists(store.playlists().map{if(it.id==p.id)it.copy(ids=songs.filterIndexed{i,_->checked[i]}.map{it.id}) else it});render()}
            .setNegativeButton("Hủy",null).show()
    }
    private fun playlistMenu(p:Playlist){
        AlertDialog.Builder(this).setTitle(p.name).setItems(arrayOf("Đổi tên","Xóa playlist")){_,i->
            if(i==0){val input=EditText(this).apply{setText(p.name);selectAll()}
                AlertDialog.Builder(this).setTitle("Đổi tên").setView(input).setPositiveButton("Lưu"){_,_->val name=input.text.toString().trim();if(name.isNotEmpty()){store.savePlaylists(store.playlists().map{if(it.id==p.id)it.copy(name=name) else it});render()}}.setNegativeButton("Hủy",null).show()
            }else AlertDialog.Builder(this).setMessage("Xóa danh sách này? File nhạc không bị xóa.").setPositiveButton("Xóa"){_,_->store.savePlaylists(store.playlists().filterNot{it.id==p.id});render()}.setNegativeButton("Hủy",null).show()
        }.show()
    }

    private fun makeSettings() {
        makeTitle("Cài đặt")
        val scroll=ScrollView(this).apply{isFillViewport=false;overScrollMode=View.OVER_SCROLL_NEVER}
        settingsScroll=scroll
        val col=vertical().apply{pad(this,6,0,6,10)}
        scroll.addView(col);weight(body,scroll)
        section(col,"Thư mục nhạc","folder"){
            val desc=txt("Quét các thư mục đã chọn, kể cả thư mục con. Nhạc và quyền truy cập được lưu lại.",15f,MUTED,6);addView(desc)
            for(f in store.sources()){
                val row=horizontal();pad(row,0,4,0,4)
                val info=vertical();info.addView(txt(f.label,17f,INK,2));info.addView(txt("${songs.count{it.root==f.uri}} bài",14f,MUTED))
                weight(row,info)
                row.addView(icon("trash","Bỏ nguồn ${f.label}",21,44){removeFolder(f)})
                addView(row);addRule(this)
            }
            val actions=horizontal()
            actions.addView(outline("+ Thư mục"){pickFolder()},LinearLayout.LayoutParams(0,-2,1f))
            spacer(actions,8)
            actions.addView(outline(if(scanning)"Đang quét…" else "Quét lại"){if(!scanning)scanLibrary()},LinearLayout.LayoutParams(0,-2,1f))
            addView(actions)
            switchRow(this,"Hiện bài nhạc mẫu",store.prefs.getBoolean("show_demo",true)){show->
                store.prefs.edit().putBoolean("show_demo",show).apply()
                if(!show)controller?.let{c->
                    if(c.currentMediaItem?.mediaId==MusicStore.DEMO_ID)c.pause()
                    for(i in c.mediaItemCount-1 downTo 0)if(c.getMediaItemAt(i).mediaId==MusicStore.DEMO_ID)c.removeMediaItem(i)
                }
                songs=store.songs();render(false)
            }
        }
        section(col,"Tinh chỉnh âm thanh","wave", "Reset" to { resetEqualizer() }) {
            makeSoundSettings(this)
        }
        section(col,"Theme & giao diện","disc") {
            val preview=ImageView(this@MainActivity).apply{
                scaleType=ImageView.ScaleType.CENTER_CROP
                colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})
                setImageBitmap(themeBitmap)
                setBackgroundColor(0xffeeeeee.toInt())
            }
            themePreview=preview
            addView(preview,LinearLayout.LayoutParams(-1,dp(70)))
            val r=horizontal()
            r.addView(outline("Chọn hình từ máy"){pickTheme()},LinearLayout.LayoutParams(0,-2,1f));spacer(r,8)
            r.addView(outline("Nền mặc định"){resetTheme()},LinearLayout.LayoutParams(0,-2,1f))
            spacer(this,5); addView(r)
            sliderRow(this,"Độ phủ trắng",35,100,store.prefs.getInt("veil",82),"%",false,commit={render(false)}){value->
                store.prefs.edit().putInt("veil",value).apply()
                body.setBackgroundColor(panelColor())
            }
            addView(txt("Giảm độ phủ để nhìn xuyên qua vùng đang phát, danh sách và điều khiển; chữ và nút vẫn giữ tương phản.",15f,MUTED,6))
            optionRow(this,"Cỡ chữ",arrayOf("Nhỏ","Vừa","Lớn"),store.prefs.getInt("text_scale",1)){store.prefs.edit().putInt("text_scale",it).apply();render(false)}
            switchRow(this,"Danh sách gọn",store.prefs.getBoolean("compact_rows",false)){store.prefs.edit().putBoolean("compact_rows",it).apply()}
            optionRow(this,"Hiệu ứng",arrayOf("Tắt","E-Ink","Tiêu chuẩn"),store.prefs.getInt("animation",1)){store.prefs.edit().putInt("animation",it).apply();render(true)}
            addView(txt("Tắt: không chuyển động. E-Ink: dấu phát nhạc cập nhật theo giây. Tiêu chuẩn: thêm chuyển trang nhẹ. Hiệu ứng dừng khi tạm dừng hoặc chạy nền.",14f,MUTED,6))
        }
        section(col,"Phát nhạc & hẹn giờ","timer"){
            addView(txt("Phát nền bằng MediaSession; điều khiển từ tai nghe và thanh thông báo. Tự tạm dừng khi tai nghe bị rút/ngắt và âm thanh chuyển sang loa.",15f,MUTED,8))
            switchRow(this,"Phím lật trang chuyển bài (thử nghiệm)",store.prefs.getBoolean("page_keys",false)){store.prefs.edit().putBoolean("page_keys",it).apply()}
            val until=store.prefs.getLong("sleep_until",0L)
            val sleepLabel=if(until>System.currentTimeMillis()) "Còn ${((until-System.currentTimeMillis())/60000+1)} phút" else "Tắt"
            val timerRow=horizontal()
            weight(timerRow,txt("Hẹn giờ dừng",16f))
            timerRow.addView(outline(sleepLabel,14f){selectSleep()})
            addView(timerRow)
        }
        col.addView(txt("Boox Go Music · 0.1.3 alpha\nA Music Player by Dương Bùi",12f,MUTED,2).apply{gravity=Gravity.CENTER;pad(this,0,17,0,10)})
        scroll.post { scroll.scrollTo(0,eqScroll) }
    }
    private fun section(parent: LinearLayout,title:String,kind:String,action:Pair<String,()->Unit>?=null,block:LinearLayout.()->Unit) {
        addRule(parent)
        val part=vertical().apply{pad(this,0,10,0,12)}
        val header=horizontal()
        header.addView(ImageView(this).apply{setImageDrawable(MusicIcon(kind,INK))},LinearLayout.LayoutParams(dp(24),dp(24)))
        spacer(header,7);weight(header,txt(title,22f,INK,3))
        action?.let{header.addView(outline(it.first,14f,it.second))}
        part.addView(header);spacer(part,5);part.block();parent.addView(part)
    }
    private fun switchRow(parent: LinearLayout, label:String, checked:Boolean, onChange:(Boolean)->Unit) {
        val row=horizontal();row.minimumHeight=dp(54);weight(row,txt(label,17f,INK,3))
        val box=CheckBox(this).apply {buttonTintList=ColorStateList.valueOf(INK);isChecked=checked;contentDescription=label;setOnCheckedChangeListener{_,b->onChange(b)}}
        row.addView(box,LinearLayout.LayoutParams(dp(46),dp(46)));parent.addView(row)
    }
    private fun optionRow(parent: LinearLayout,label:String,values:Array<String>,index:Int,change:(Int)->Unit) {
        val row=horizontal();row.minimumHeight=dp(54);weight(row,txt(label,17f,INK,2))
        row.addView(outline(values[index.coerceIn(values.indices)],14f){
            AlertDialog.Builder(this).setTitle(label).setSingleChoiceItems(values,index){d,i->d.dismiss();change(i)}.setNegativeButton("Hủy",null).show()
        });parent.addView(row)
    }
    private fun styleSlider(bar:SeekBar) {
        // Track vẽ riêng để BOOX không làm mất đường mảnh của theme Android.
        fun track(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(2).toFloat();setSize(dp(100),dp(4))}
        val layers=LayerDrawable(arrayOf(
            track(0xffa4a4a4.toInt()),
            ClipDrawable(track(INK),Gravity.LEFT,ClipDrawable.HORIZONTAL)
        )).apply{
            setId(0,android.R.id.background);setId(1,android.R.id.progress)
            for(i in 0..1){setLayerHeight(i,dp(4));setLayerGravity(i,Gravity.CENTER_VERTICAL or Gravity.FILL_HORIZONTAL)}
        }
        bar.progressTintList=null;bar.progressBackgroundTintList=null;bar.thumbTintList=null
        bar.progressDrawable=layers
        bar.thumb=GradientDrawable().apply{shape=GradientDrawable.OVAL;setColor(INK);setSize(dp(16),dp(16))}
        bar.thumbOffset=dp(8);bar.splitTrack=false
        pad(bar,10,0,10,0)
    }

    private fun makeSoundSettings(parent:LinearLayout) {
        val prefs=store.prefs
        val bandCenters=eqBands()
        val available=prefs.getBoolean("eq_available",false)&&bandCenters.isNotEmpty()
        switchRow(parent,"Bật tinh chỉnh âm thanh",prefs.getBoolean("eq_enabled",true)){
            prefs.edit().putBoolean("eq_enabled",it).apply()
        }
        if(!available) parent.addView(txt("Thiết lập được lưu. Hãy phát nhạc để kiểm tra EQ của máy; một số thiết bị không hỗ trợ.",14f,MUTED,4))
        val mode=horizontal()
        listOf("Cơ bản","Chuyên sâu").forEachIndexed { i,label->
            val tab=txt(label,17f,if(eqAdvanced==(i==1))INK else MUTED).apply{gravity=Gravity.CENTER;minHeight=dp(42)}
            val col=vertical();col.addView(tab,LinearLayout.LayoutParams(-1,-2))
            col.addView(View(this).apply{setBackgroundColor(if(eqAdvanced==(i==1))INK else RULE)},LinearLayout.LayoutParams(-1,dp(if(eqAdvanced==(i==1))2 else 1)))
            mode.addView(col,LinearLayout.LayoutParams(0,-2,1f));clicked(col){eqAdvanced=i==1;render(false)}
        }
        parent.addView(mode);spacer(parent,8)
        var curve=prefs.soundCurve()
        val lo=(prefs.getInt("eq_min",-1500)/100).coerceIn(-15,0)
        val hi=(prefs.getInt("eq_max",1500)/100).coerceIn(0,15)
        fun save(value:SoundCurve, enable:Boolean=false) {
            curve=value
            val editor=prefs.edit().putString("sound_curve",curve.encode())
            if(enable)editor.putBoolean("eq_enabled",true)
            editor.apply()
        }
        if(!eqAdvanced) {
            val choice=txt("Phong cách âm thanh",17f,INK)
            parent.addView(choice)
            val selected=txt(if(curve.name=="custom")"Đang dùng: Tùy chỉnh" else "Đang dùng: ${soundPresets.firstOrNull{it.key==curve.name}?.title ?: "Tùy chỉnh"}",14f,MUTED)
            parent.addView(selected)
            // 4 preset + mặc định. Hai cột giúp chữ lớn và dễ chọn trên màn dọc.
            val cards=mutableListOf<Pair<TextView,SoundPreset>>()
            fun repaint(){
                selected.text=if(curve.name=="custom")"Đang dùng: Tùy chỉnh" else "Đang dùng: ${soundPresets.firstOrNull{it.key==curve.name}?.title ?: "Tùy chỉnh"}"
                cards.forEach{(v,preset)->val active=curve.name==preset.key
                    v.text=(if(active)"✓  " else "")+preset.title+"\n"+preset.subtitle
                    v.setTextColor(if(active)WHITE else INK)
                    v.background=GradientDrawable().apply{setColor(if(active)0xff454545.toInt() else panelColor());setStroke(dp(1),if(active)INK else RULE);cornerRadius=dp(4).toFloat()}
                    v.isSelected=active
                }
            }
            for(group in soundPresets.chunked(2)){
                val row=horizontal()
                for(preset in group){
                    if(row.childCount>0)spacer(row,8)
                    val v=txt("",15f,INK,4).apply{gravity=Gravity.CENTER_VERTICAL;pad(this,10,8,10,8);minHeight=dp(67)}
                    cards.add(v to preset);clicked(v){save(preset.curve(),true);prefs.edit().putInt("preamp",0).apply();render(false)}
                    row.addView(v,LinearLayout.LayoutParams(0,-2,1f))
                }
                if(group.size==1){spacer(row,8);row.addView(View(this),LinearLayout.LayoutParams(0,1,1f))}
                parent.addView(row);spacer(parent,6)
            }
            repaint()
            val labels=listOf("Bass · Âm trầm","Vocal · Giọng hát","Treble · Âm cao")
            val values=curve.basicValues()
            labels.forEachIndexed{index,label->
                sliderRow(parent,label,lo,hi,values[index],"dB",true,commit={render(false)}){v->
                    save(curve.withBasic(index,v));repaint()
                }
            }
            parent.addView(txt("Chỉnh cơ bản tạo lại đường EQ ba vùng. Mở Chuyên sâu để tinh chỉnh từng dải tần.",14f,MUTED,4))
        } else {
            if(available){
                for(hz in bandCenters){
                    val name=if(hz>=1000)String.format(java.util.Locale.ROOT,"%.1f kHz",hz/1000f) else "$hz Hz"
                    sliderRow(parent,name,lo,hi,(curve.gainAt(hz)/100f).roundToInt(),"dB",true){v->
                        save(curve.withBand(bandCenters,hz,v*100,lo*100,hi*100))
                    }
                }
            } else parent.addView(txt("Chưa nhận được các dải tần EQ của thiết bị.",15f,MUTED,3))
            sliderRow(parent,"Preamp",-15,0,prefs.getInt("preamp",0),"dB",false){prefs.edit().putInt("preamp",it).apply()}
            parent.addView(txt("Tự giảm gain khi tăng EQ để hạn chế méo tiếng; Preamp cho phép giảm thêm.",14f,MUTED,4))
        }
        sliderRow(parent,"Âm lượng",0,100,prefs.getInt("volume",100),"%",false){prefs.edit().putInt("volume",it).apply()}
    }
    private fun sliderRow(parent: LinearLayout,label:String,min:Int,max:Int,current:Int,unit:String,signed:Boolean,commit:(()->Unit)?=null,change:(Int)->Unit) {
        val row=horizontal()
        val labelWidth=if(screenWidthDp()<360)108 else if(screenWidthDp()<480)126 else 158
        row.addView(txt(label,15f,INK,3),LinearLayout.LayoutParams(dp(labelWidth),-2))
        val value=txt("",15f,MUTED).apply{gravity=Gravity.END}
        fun show(n:Int) {value.text=(if(signed&&n>0)"+" else "")+n+(if(unit=="%")unit else " $unit")}
        show(current.coerceIn(min,max))
        val bar=SeekBar(this).apply{
            this.max=(max-min).coerceAtLeast(1);styleSlider(this);progress=current.coerceIn(min,max)-min
            contentDescription=label
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){commit?.invoke()}
                override fun onProgressChanged(bar:SeekBar?,progress:Int,fromUser:Boolean){if(fromUser){val n=(progress+min).coerceIn(min,max);show(n);change(n)}}
            })
        }
        row.addView(bar,LinearLayout.LayoutParams(0,dp(48),1f));row.addView(value,LinearLayout.LayoutParams(dp(if(screenWidthDp()<360)57 else 70),-2));parent.addView(row)
    }
    private fun eqBands():List<Int> = try {val a=JSONArray(store.prefs.getString("eq_bands","[]"));(0 until a.length()).map{a.getInt(it)}} catch(_:Exception){emptyList()}
    private fun resetEqualizer(){
        val e=store.prefs.edit()
        store.prefs.all.keys.filter{it.startsWith("gain_")}.forEach{e.remove(it)}
        e.putString("sound_curve",soundPresets.first().curve().encode()).putInt("preamp",0).putBoolean("eq_enabled",true).apply()
        render(false);toast("Đã khôi phục âm thanh mặc định")
    }
    private fun selectSleep() {
        val times=intArrayOf(0,15,30,60,90)
        AlertDialog.Builder(this).setTitle("Hẹn giờ tắt nhạc").setItems(times.map{if(it==0)"Tắt" else "$it phút"}.toTypedArray()){_,i->
            val t=times[i];store.prefs.edit().putLong("sleep_until",if(t==0)0L else System.currentTimeMillis()+t*60000L).apply()
            render(false)
        }.show()
    }

    private fun pickFolder() {
        if(scanning)return toast("Đang quét thư viện, đợi một chút.")
        try {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION),PICK_FOLDER)
        } catch(_:Exception){toast("Máy không mở được trình chọn thư mục của Android.")}
    }
    private fun pickTheme() {
        try {startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="image/*";addCategory(Intent.CATEGORY_OPENABLE);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},PICK_THEME)}
        catch(_:Exception){toast("Không có trình chọn ảnh.")}
    }
    @Deprecated("SAF activity result")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK)return
        val uri=data?.data ?: return
        if(requestCode==PICK_FOLDER){
            try {
                contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                store.addSource(FolderSource(uri.toString(),store.folderLabel(uri)))
                scanLibrary(uri.toString())
            } catch(_:Exception){toast("Android chưa cấp quyền đọc thư mục. Hãy chọn thư mục nhạc cụ thể.")}
        }else if(requestCode==PICK_THEME) {
            worker.execute{
                try {
                    val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opt)}
                    var sample=1;while(maxOf(opt.outWidth,opt.outHeight)/sample>2100)sample*=2
                    val b=contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})} ?: throw IllegalStateException()
                    val temp=File(filesDir,"theme.tmp")
                    try {FileOutputStream(temp).use{b.compress(Bitmap.CompressFormat.JPEG,87,it)};if(!temp.renameTo(store.themeFile))throw IllegalStateException()}finally{b.recycle();temp.delete()}
                    runOnUiThread {if(!isDestroyed){store.prefs.edit().putInt("veil",70).apply();loadTheme();wallpaper.setImageBitmap(themeBitmap);render(false);toast("Đã đổi theme")}}
                }catch(_:Exception){runOnUiThread{ if(!isDestroyed)toast("Không đọc được ảnh nền.") }}
            }
        }
    }
    private fun loadTheme() {themeBitmap=if(store.themeFile.isFile)BitmapFactory.decodeFile(store.themeFile.path) else null}
    private fun resetTheme() {store.themeFile.delete();themeBitmap=null;wallpaper.setImageDrawable(null);store.prefs.edit().putInt("veil",82).apply();render(false)}
    private fun removeFolder(f:FolderSource){
        if(scanning)return
        AlertDialog.Builder(this).setTitle("Bỏ thư mục?").setMessage("Chỉ bỏ nguồn thư viện. File nhạc gốc vẫn giữ nguyên.")
            .setPositiveButton("Bỏ"){_,_->
                val affected=songs.filter{it.root==f.uri}.map{it.id}.toSet()
                if(controller?.currentMediaItem?.mediaId in affected){controller?.stop();controller?.clearMediaItems()}
                store.removeSource(f.uri);songs=store.songs();art.clear();render(false);scanLibrary()
            }.setNegativeButton("Hủy",null).show()
    }
    private fun scanLibrary(openLibraryFor:String?=null){
        if(scanning)return
        if(store.sources().isEmpty()){toast("Hãy chọn thư mục nhạc.");return}
        scanning=true;render(false);toast("Đang quét nhạc…")
        worker.execute {
            try {
                val result=store.scan()
                runOnUiThread {
                    if(!isDestroyed){
                        scanning=false;songs=store.songs();art.clear();currentFavs=store.favorites()
                        // Chỉ tự chuyển sau khi thư mục mới thực sự quét thành công.
                        if(openLibraryFor!=null && openLibraryFor !in result.failedSources){
                            libraryMode="Bài hát";libraryGroup=null;searchVisible=false;searchQuery=""
                            changePage(Page.LIBRARY)
                        }else render(false)
                        val message=if(result.added>0)"Đã thêm ${result.added} bài · ${result.count} bài trong thư viện"
                            else "Không có bài mới · ${result.count} bài trong thư viện"
                        toast(if(result.errors.isEmpty())message else "$message · Không truy cập được: ${result.errors.joinToString()}")
                    }
                }
            } catch(_:Exception){runOnUiThread{if(!isDestroyed){scanning=false;render(false);toast("Không quét được thư viện. Thử lại.")}}}
        }
    }
    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?,key: String?) {
        if(key=="eq_bands"||key=="eq_available"||key=="sleep_until") {
            if(started && selectedPage==Page.SETTINGS) handler.post{if(started&&selectedPage==Page.SETTINGS)render(false)}
        }
    }
}
