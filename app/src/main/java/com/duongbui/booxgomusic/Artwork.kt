package com.duongbui.booxgomusic

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import java.io.File
import android.util.LruCache

/** Ảnh nhúng dùng thumbnail đã cache; nếu thiếu thì vẽ đĩa nhạc tĩnh. */
class Artwork(private val context: Context, private val store: MusicStore) {
    private val cache = object : LruCache<String,Bitmap>(8*1024*1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val mono = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    fun bind(view: ImageView, song: Song?): Boolean {
        view.scaleType=ImageView.ScaleType.CENTER_CROP
        view.colorFilter=mono
        val file=song?.cover?.takeIf { it.isNotBlank() }
        val bitmap = file?.let { cache.get(it) ?: BitmapFactory.decodeFile(File(store.coverDir,it).path)?.also { b -> cache.put(it,b) } }
        if (bitmap != null) view.setImageBitmap(bitmap) else {
            view.colorFilter=null
            view.setImageDrawable(DiscDrawable())
        }
        return bitmap != null
    }
    fun clear() { cache.evictAll() }

    private class DiscDrawable : Drawable() {
        private val p=Paint(3)
        override fun draw(canvas: Canvas) {
            canvas.save()
            val w=bounds.width().toFloat(); val h=bounds.height().toFloat()
            canvas.translate(bounds.left+bounds.width()/2f,bounds.top+bounds.height()/2f)
            val radius=minOf(w,h)*0.42f
            // Đĩa khắc nét xám sáng: rãnh đủ xa và đủ đậm cho E-Ink.
            // Nền trắng nhẹ giúp thumbnail còn rõ trên hàng đang phát màu tối.
            p.style=Paint.Style.FILL;p.color=0xfffafafa.toInt();canvas.drawCircle(0f,0f,radius,p)
            p.style=Paint.Style.STROKE;p.color=0xff4b4b4b.toInt();p.strokeWidth=maxOf(1f,radius*.024f)
            canvas.drawCircle(0f,0f,radius,p)
            val rings=if(radius<40f)5 else 10
            p.strokeWidth=maxOf(.9f,radius*.012f)
            for(i in 0 until rings) {
                p.color=if(i%3==0)0xff656565.toInt() else 0xffa1a1a1.toInt()
                canvas.drawCircle(0f,0f,radius*(.39f+.56f*i/(rings-1)),p)
            }
            p.style=Paint.Style.FILL;p.color=0xffd6d6d6.toInt();canvas.drawCircle(0f,0f,radius*.31f,p)
            p.style=Paint.Style.STROKE;p.color=0xff747474.toInt();p.strokeWidth=maxOf(1f,radius*.012f)
            canvas.drawCircle(0f,0f,radius*.31f,p)
            canvas.drawCircle(0f,0f,radius*.22f,p)
            if(radius>40f) {
                // Nhãn giữa gồm hai nét mảnh, giống tem đĩa LP.
                canvas.drawLine(-radius*.14f,-radius*.105f,radius*.14f,-radius*.105f,p)
                canvas.drawLine(-radius*.10f,radius*.105f,radius*.10f,radius*.105f,p)
            }
            p.style=Paint.Style.FILL;p.color=0xff333333.toInt();canvas.drawCircle(0f,0f,radius*.047f,p)
            canvas.restore()
        }
        override fun setAlpha(alpha: Int){p.alpha=alpha}
        override fun setColorFilter(filter: ColorFilter?) {p.colorFilter=filter}
        @Deprecated("Drawable opacity API") override fun getOpacity()=PixelFormat.TRANSLUCENT
    }
}

/** Chỉ lấy một vùng tranh núi từ ảnh concept chính chủ, không dùng ảnh giao diện làm ảnh nền toàn trang. */
class HeaderArt(context: Context) : View(context) {
    companion object {
        private var bitmap: Bitmap?=null
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha=160 }
    init {
        if (bitmap==null) try {
            bitmap=context.assets.open("header_reference.png").use(BitmapFactory::decodeStream)
        } catch (_: Exception){}
    }
    override fun onDraw(canvas: Canvas) {
        val b=bitmap ?: return
        val src=Rect((b.width*.48f).toInt(),(b.height*.037f).toInt(),(b.width*.83f).toInt(),(b.height*.118f).toInt())
        canvas.drawBitmap(b,src,Rect(0,0,width,height),paint)
    }
}

/** Vùng vẽ nhỏ, độc lập ảnh album và hàng danh sách. Không tự chạy timer. */
class PlayingMark(context: Context, private val foreground: Int, private val record: Boolean = false,
                  private val badge: Boolean = false) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0
    fun frame(next: Int) {
        if (phase != next) { phase = next; invalidate() }
    }
    override fun onDraw(canvas: Canvas) {
        val w=width.toFloat(); val h=height.toFloat()
        if(w<=0 || h<=0)return
        val unit=minOf(w,h)
        paint.color=foreground
        paint.style=Paint.Style.FILL
        if(record) {
            // Chỉ chấm và cung ngắn quanh tem giữa đĩa, không xoay bitmap lớn.
            val radius=unit*.36f
            val cx=w*.5f; val cy=h*.5f
            paint.strokeWidth=maxOf(1f,unit*.055f); paint.strokeCap=Paint.Cap.ROUND;paint.style=Paint.Style.STROKE
            val angle=phase*30f-90f
            canvas.drawArc(cx-radius,cy-radius,cx+radius,cy+radius,angle,32f,false,paint)
            paint.style=Paint.Style.FILL
            val theta=Math.toRadians((angle+40).toDouble())
            canvas.drawCircle(cx+radius*kotlin.math.cos(theta).toFloat(),cy+radius*kotlin.math.sin(theta).toFloat(),unit*.06f,paint)
        }else{
            if(badge){
                paint.color=0xfff6f6f6.toInt()
                canvas.drawRoundRect(0f,0f,w,h,unit*.14f,unit*.14f,paint)
                paint.color=foreground
            }
            val heights=arrayOf(floatArrayOf(.35f,.66f,.44f),floatArrayOf(.60f,.34f,.72f),floatArrayOf(.43f,.75f,.35f),floatArrayOf(.72f,.46f,.58f))
            val pattern=heights[phase%heights.size]
            val stroke=unit*.12f
            for(i in 0..2){
                val x=w*(.28f+i*.22f)
                val top=h*(.5f-pattern[i]/2)
                val bottom=h*(.5f+pattern[i]/2)
                canvas.drawRoundRect(x-stroke/2,top,x+stroke/2,bottom,stroke/2,stroke/2,paint)
            }
        }
    }
}
