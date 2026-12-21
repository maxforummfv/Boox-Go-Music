package com.duongbui.booxgomusic

import android.graphics.*
import android.graphics.drawable.Drawable
import kotlin.math.min

/** Icon vector đơn giản, không ảnh raster và không animation lặp. */
class MusicIcon(private val kind: String,private val color: Int=0xff333333.toInt()) : Drawable() {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth=1.7f; strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND }
    override fun draw(c: Canvas) {
        c.save()
        val size=min(bounds.width(),bounds.height()).toFloat()
        c.translate(bounds.exactCenterX()-size/2,bounds.exactCenterY()-size/2);c.scale(size/24,size/24)
        p.color=color;p.style=Paint.Style.STROKE
        fun line(vararg pts: Float) { val path=Path();path.moveTo(pts[0],pts[1]); for(i in 2 until pts.size step 2)path.lineTo(pts[i],pts[i+1]);c.drawPath(path,p) }
        fun circle(x:Float,y:Float,r:Float,fill:Boolean=false){p.style=if(fill)Paint.Style.FILL else Paint.Style.STROKE;c.drawCircle(x,y,r,p);p.style=Paint.Style.STROKE}
        fun rect(l:Float,t:Float,r:Float,b:Float,fill:Boolean=false){p.style=if(fill)Paint.Style.FILL else Paint.Style.STROKE;c.drawRect(l,t,r,b,p);p.style=Paint.Style.STROKE}
        fun polygon(vararg pts:Float){val path=Path();path.moveTo(pts[0],pts[1]);for(i in 2 until pts.size step 2)path.lineTo(pts[i],pts[i+1]);path.close();p.style=Paint.Style.FILL;c.drawPath(path,p);p.style=Paint.Style.STROKE}
        when(kind){
            "play"->polygon(7f,3f,21f,12f,7f,21f)
            "pause"->{rect(6f,4f,10f,20f,true);rect(14f,4f,18f,20f,true)}
            "next"->{polygon(4f,4f,17f,12f,4f,20f);rect(18f,4f,20f,20f,true)}
            "back"->{polygon(20f,4f,7f,12f,20f,20f);rect(4f,4f,6f,20f,true)}
            "heart","heartfill"->{val path=Path().apply { moveTo(12f,21f);cubicTo(-5f,10f,5f,-1f,12f,7f);cubicTo(19f,-1f,29f,10f,12f,21f);close() };p.style=if(kind=="heartfill")Paint.Style.FILL else Paint.Style.STROKE;c.drawPath(path,p)}
            "search"->{circle(10f,10f,6.5f);line(15f,15f,21f,21f)}
            "settings"->{val path=Path(); for(i in 0 until 24){val a=Math.PI*2*i/24;val r=if(i%3==1)10f else 8f;val x=(12+r*kotlin.math.cos(a)).toFloat();val y=(12+r*kotlin.math.sin(a)).toFloat();if(i==0)path.moveTo(x,y) else path.lineTo(x,y)};path.close();c.drawPath(path,p);circle(12f,12f,3f)}
            "wave"->{listOf(7f,13f,19f,13f,7f).forEachIndexed { i,h ->line(3f+i*4.5f,12-h/2,3f+i*4.5f,12+h/2) }}
            "shuffle"->{line(3f,6f,6f,6f,18f,18f,21f,18f);line(17f,14f,21f,18f,17f,22f);line(3f,18f,6f,18f,10f,14f);line(14f,10f,18f,6f,21f,6f);line(17f,2f,21f,6f,17f,10f)}
            "repeat","repeat1"->{line(4f,9f,4f,6f,20f,6f);line(16f,2f,20f,6f,16f,10f);line(20f,15f,20f,18f,4f,18f);line(8f,14f,4f,18f,8f,22f);if(kind=="repeat1")line(12f,9f,12f,15f)}
            "headphones"->{c.drawArc(3f,2f,21f,20f,180f,180f,false,p);rect(3f,12f,8f,21f);rect(16f,12f,21f,21f)}
            "library"->{rect(3f,3f,7f,21f);rect(9f,3f,13f,21f);line(15f,4f,19f,3f,23f,20f,19f,21f,15f,4f)}
            "list"->{line(3f,5f,18f,5f);line(3f,10f,15f,10f);line(3f,15f,10f,15f);line(18f,17f,18f,8f,22f,6f);circle(15f,18f,2.6f,true)}
            "folder"->line(3f,6f,10f,6f,12f,9f,21f,9f,21f,20f,3f,20f,3f,6f)
            "timer"->{circle(12f,14f,8f);line(9f,2f,15f,2f);line(12f,2f,12f,6f);line(12f,10f,12f,14f,15f,16f)}
            "more"->{circle(12f,5f,1.4f,true);circle(12f,12f,1.4f,true);circle(12f,19f,1.4f,true)}
            "left"->line(15f,5f,8f,12f,15f,19f)
            "right"->line(9f,5f,16f,12f,9f,19f)
            "plus"->{line(5f,12f,19f,12f);line(12f,5f,12f,19f)}
            "close"->{line(6f,6f,18f,18f);line(18f,6f,6f,18f)}
            "trash"->{line(4f,6f,20f,6f);line(9f,6f,9f,3f,15f,3f,15f,6f);line(6f,6f,7f,21f,17f,21f,18f,6f);line(10f,10f,10f,17f);line(14f,10f,14f,17f)}
            "disc"->{circle(12f,12f,9f);circle(12f,12f,2f)}
            else -> circle(12f,12f,8f)
        }
        c.restore()
    }
    override fun setAlpha(alpha: Int){p.alpha=alpha}
    override fun setColorFilter(filter: ColorFilter?){p.colorFilter=filter}
    @Deprecated("Drawable opacity API") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
