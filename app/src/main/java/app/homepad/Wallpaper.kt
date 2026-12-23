package app.homepad

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min

/** Which point of the picture sits in the middle of the screen (0 to 1), and how far past filling it is zoomed. */
class Framing(var x: Float = 0.5f, var y: Float = 0.5f, var zoom: Float = 1f) {
    val untouched get() = x == 0.5f && y == 0.5f && zoom == 1f
}

/**
 * Moves the system wallpaper. ZUI ignores wallpaper offsets and always centres the picture, scaled
 * to fill the screen, so the picture is cut to have the chosen point in its middle instead. The
 * uncut picture is kept, so moving it again loses nothing.
 */
object Wall {
    private const val MAX_SIDE = 4096

    private fun source(c: Context) = File(c.filesDir, "wallpaper.src")
    private fun prefs(c: Context) = c.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    /** Hands over the uncut picture and its current framing, or null when there is no picture to move. */
    fun open(ctx: Context, done: (Bitmap?, Framing) -> Unit) {
        val c = ctx.applicationContext
        Bg.run {
            var f = Framing()
            val b = try {
                val wm = WallpaperManager.getInstance(c)
                val p = prefs(c)
                if (wm.wallpaperInfo != null) null
                else {
                    // Another id means the wallpaper was changed elsewhere since, so the kept picture is stale.
                    if (source(c).exists() && p.getInt("id", -1) == wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM))
                        f = Framing(p.getFloat("x", 0.5f), p.getFloat("y", 0.5f), p.getFloat("zoom", 1f))
                    else {
                        p.edit().clear().commit()
                        wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)!!.use { fd ->
                            java.io.FileInputStream(fd.fileDescriptor).use { i -> source(c).outputStream().use { i.copyTo(it) } }
                        }
                    }
                    decode(source(c))
                }
            } catch (_: Exception) {
                null
            }
            Bg.ui { done(b, f) }
        }
    }

    private fun decode(f: File): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var n = 1
        while (max(o.outWidth, o.outHeight) / n > MAX_SIDE) n *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = n })
    }

    /** [w] and [h] are the screen the framing was chosen on. */
    fun apply(ctx: Context, b: Bitmap, f: Framing, w: Int, h: Int, done: (Boolean) -> Unit) {
        val c = ctx.applicationContext
        Bg.run {
            val ok = try {
                val wm = WallpaperManager.getInstance(c)
                // A lock screen that shares the home wallpaper keeps sharing it; one with its own is left alone.
                val which = WallpaperManager.FLAG_SYSTEM or
                    (if (wm.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0) WallpaperManager.FLAG_LOCK else 0)
                val id = (if (f.untouched) source(c).inputStream() else cut(b, f, w, h)).use { wm.setStream(it, null, true, which) }
                if (id > 0) prefs(c).edit().putInt("id", id).putFloat("x", f.x).putFloat("y", f.y).putFloat("zoom", f.zoom).commit()
                id > 0
            } catch (_: Exception) {
                false
            }
            Bg.ui { done(ok) }
        }
    }

    /**
     * The visible part, plus as much as there is equally on both sides across the screen's short
     * way: it stays hidden here, but it is what the other orientation shows.
     */
    private fun cut(b: Bitmap, f: Framing, w: Int, h: Int): InputStream {
        val s = max(w / b.width.toFloat(), h / b.height.toFloat()) * f.zoom
        val cx = f.x * b.width
        val cy = f.y * b.height
        val hw = if (w < h) min(cx, b.width - cx) else w / s / 2
        val hh = if (w < h) h / s / 2 else min(cy, b.height - cy)
        val cw = (hw * 2).toInt().coerceIn(1, b.width)
        val ch = (hh * 2).toInt().coerceIn(1, b.height)
        val part = Bitmap.createBitmap(b, (cx - cw / 2f).toInt().coerceIn(0, b.width - cw), (cy - ch / 2f).toInt().coerceIn(0, b.height - ch), cw, ch)
        val out = ByteArrayOutputStream()
        part.compress(Bitmap.CompressFormat.JPEG, 95, out)
        if (part !== b) part.recycle()
        return ByteArrayInputStream(out.toByteArray())
    }
}

/** The wallpaper alone on the screen, exactly as it will sit: drag to move it, pinch to zoom. */
@SuppressLint("ViewConstructor")
class WallpaperView(private val act: HomeActivity, private val bmp: Bitmap, private val f: Framing) : FrameLayout(act) {
    private val m = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val d = resources.displayMetrics.density
    private var lastX = 0f
    private var lastY = 0f
    private var busy = false
    private val scale get() = max(width / bmp.width.toFloat(), height / bmp.height.toFloat()) * f.zoom

    private val pinch = ScaleGestureDetector(act, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(g: ScaleGestureDetector): Boolean {
            val before = scale
            f.zoom = (f.zoom * g.scaleFactor).coerceIn(1f, MAX_ZOOM)
            // The point between the fingers stays between them.
            val k = 1 / before - 1 / scale
            f.x += (g.focusX - width / 2f) * k / bmp.width
            f.y += (g.focusY - height / 2f) * k / bmp.height
            clamp()
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    private val hint = TextView(act).apply {
        text = "Drag to move, pinch to zoom"
        textSize = 15f
        setTextColor(Color.WHITE)
        background = pill()
        setPadding((18 * d).toInt(), (9 * d).toInt(), (18 * d).toInt(), (9 * d).toInt())
    }

    init {
        setWillNotDraw(false)
        addView(hint, LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.home.insetTop.toInt() + (16 * d).toInt() })
        val bar = LinearLayout(act).apply { background = pill() }
        fun btn(t: String, bold: Boolean, go: () -> Unit) = bar.addView(TextView(act).apply {
            text = t
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
            setOnClickListener { if (!busy) go() }
        }, LinearLayout.LayoutParams((104 * d).toInt(), (50 * d).toInt()))
        btn("Cancel", false) { act.closeOverlay() }
        btn("Reset", false) { f.x = 0.5f; f.y = 0.5f; f.zoom = 1f; invalidate() }
        btn("Done", true) { save() }
        addView(bar, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = act.home.insetBottom.toInt() + (28 * d).toInt() })
    }

    // Not frosted glass: that samples the wallpaper as it was before the move.
    private fun pill() = GradientDrawable().apply { cornerRadius = 25 * d; setColor(0xA6202024.toInt()) }

    private fun save() {
        busy = true
        hint.text = "Setting wallpaper…"
        Wall.apply(act, bmp, f, width, height) { ok ->
            if (ok) act.wallpaperMoved()
            else { busy = false; hint.text = "Could not set the wallpaper" }
        }
    }

    /** The picture always covers the screen. */
    private fun clamp() {
        if (width == 0) return
        val hx = (width / scale / 2 / bmp.width).coerceAtMost(0.5f)
        val hy = (height / scale / 2 / bmp.height).coerceAtMost(0.5f)
        f.x = f.x.coerceIn(hx, 1 - hx)
        f.y = f.y.coerceIn(hy, 1 - hy)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = clamp()

    override fun onDraw(c: Canvas) {
        val s = scale
        m.setScale(s, s)
        m.postTranslate(width / 2f - f.x * bmp.width * s, height / 2f - f.y * bmp.height * s)
        c.drawBitmap(bmp, m, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (busy) return true
        pinch.onTouchEvent(e)
        // The middle of all fingers moves the picture; when one lands or lifts, that middle jumps and must not.
        val up = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
        var x = 0f
        var y = 0f
        for (i in 0 until e.pointerCount) if (i != up) { x += e.getX(i); y += e.getY(i) }
        val n = e.pointerCount - if (up >= 0) 1 else 0
        x /= n
        y /= n
        if (e.actionMasked == MotionEvent.ACTION_MOVE) {
            f.x -= (x - lastX) / scale / bmp.width
            f.y -= (y - lastY) / scale / bmp.height
            clamp()
        }
        lastX = x
        lastY = y
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // Behind any save still running on the same thread.
        Bg.run { bmp.recycle() }
    }

    companion object { private const val MAX_ZOOM = 4f }
}
