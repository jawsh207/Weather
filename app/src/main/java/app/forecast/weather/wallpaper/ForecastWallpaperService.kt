package app.forecast.weather.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import app.forecast.weather.data.Backdrop
import app.forecast.weather.data.Body
import app.forecast.weather.data.ForecastStore
import app.forecast.weather.data.Motif
import app.forecast.weather.data.SKY_SCRIM
import app.forecast.weather.data.WeatherKind
import app.forecast.weather.data.backdropFor
import app.forecast.weather.data.isDaylight
import app.forecast.weather.data.Astronomy
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * A live wallpaper that shows the current sky from the saved forecast. It doesn't animate: it paints
 * one still picture with the same colours and motifs as the app's sky. It repaints when it becomes
 * visible and then every ten minutes while it stays visible, so day and night and the weather stay
 * right without moving pictures using battery.
 */
class ForecastWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = SkyEngine()

    private inner class SkyEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val repaint = Runnable { paint() }
        private val store by lazy { ForecastStore(applicationContext) }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) paint() else handler.removeCallbacks(repaint)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            paint()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(repaint)
            super.onSurfaceDestroyed(holder)
        }

        /** Paints the sky for the saved forecast, then schedules the next repaint while visible. */
        private fun paint() {
            handler.removeCallbacks(repaint)
            val forecast = store.load()
            val backdrop = if (forecast != null) {
                backdropFor(forecast.current.kind, isDaylight(forecast))
            } else {
                backdropFor(WeatherKind.PartlyCloudy, isDay = true)
            }
            val canvas = surfaceHolder.lockCanvas()
            if (canvas != null) {
                try {
                    paintSky(canvas, backdrop, resources.displayMetrics.density)
                } finally {
                    surfaceHolder.unlockCanvasAndPost(canvas)
                }
            }
            if (isVisible) handler.postDelayed(repaint, RECHECK_MS)
        }
    }

    private companion object {
        const val RECHECK_MS = 10 * 60 * 1000L
    }
}

/** Fixed random positions for the still motifs, so each repaint looks the same. */
private const val SEED = 20261130
private const val STARS = 70
private const val CLOUDS = 9
private const val FEW_CLOUDS = 3
private const val DROPS = 90
private const val FLAKES = 60
private const val BANDS = 5

/** The lit part of the moon, drawn the same way as the app's moon: a half-disc with an elliptical edge set by the phase. */
private fun paintMoonPhase(canvas: Canvas, cx: Float, cy: Float, r: Float, age: Double, paint: Paint) {
    val c = cos(2 * PI * age).toFloat()
    val side = if (age < 0.5) 1f else -1f
    val edge = r * abs(c)
    val path = Path()
    path.moveTo(cx, cy - r)
    path.arcTo(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 180f * side)
    path.arcTo(RectF(cx - edge, cy - r, cx + edge, cy + r), 90f, if (c >= 0f) -180f * side else 180f * side)
    path.close()
    paint.style = Paint.Style.FILL
    canvas.drawPath(path, paint)
    // A few faint craters, kept to the lit part so the dark side stays plain.
    canvas.save()
    canvas.clipPath(path)
    paint.color = Color.argb(0x33, 0x94, 0xA0, 0xB8)
    MOON_CRATERS.forEach { (x, y, k) -> canvas.drawCircle(cx + x * r, cy + y * r, r * k, paint) }
    canvas.restore()
}

/**
 * Where the sun and moon sit, as fractions of the screen's width and height, matching the sky
 * behind the forecast (low enough to clear the app's search bar).
 */
private const val BODY_X = 0.75f

/** See [BODY_X]. */
private const val BODY_Y = 0.2f

/** Crater positions and sizes on the moon, as fractions of its radius from the centre. */
private val MOON_CRATERS = listOf(Triple(-0.35f, -0.2f, 0.22f), Triple(0.12f, 0.28f, 0.16f), Triple(0.3f, -0.38f, 0.1f))

/** Paints one still frame: the gradient, the motif, then the same darkening the app uses. */
private fun paintSky(canvas: Canvas, b: Backdrop, density: Float) {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, h, b.top.toInt(), b.bottom.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    val rnd = Random(SEED)
    when (b.body) {
        Body.Sun -> paintSunGlow(canvas, w, h, paint)
        Body.Moon -> {
            paint.style = Paint.Style.FILL
            val cx = w * BODY_X
            val cy = h * BODY_Y
            val r = w * 0.09f
            paint.color = Color.argb(46, 239, 243, 255)
            canvas.drawCircle(cx, cy, r, paint)
            paint.color = Color.argb(255, 239, 243, 255)
            paintMoonPhase(canvas, cx, cy, r, Astronomy.moon(Instant.now()).age, paint)
        }
        Body.None -> Unit
    }
    when (b.motif) {
        Motif.Sun -> paintSunGlow(canvas, w, h, paint)
        Motif.Stars -> repeat(STARS) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(((0.4f + 0.6f * rnd.nextFloat()) * 255).toInt(), 255, 255, 255)
            canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.6f, (1f + rnd.nextFloat()) * density, paint)
        }
        Motif.Clouds, Motif.FewClouds -> repeat(if (b.motif == Motif.Clouds) CLOUDS else FEW_CLOUDS) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(56, 255, 255, 255)
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h * 0.5f
            val width = (160f + rnd.nextFloat() * 120f) * density
            drawCloudShape(canvas, x - width / 2f, y, width, paint)
        }
        Motif.Rain, Motif.Storm -> repeat(DROPS) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * density
            paint.color = Color.argb(128, 207, 230, 255)
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            canvas.drawLine(x, y, x - 6f * density, y + 16f * density, paint)
        }
        Motif.Snow -> repeat(FLAKES) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(217, 255, 255, 255)
            canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, (1.5f + rnd.nextFloat() * 2.5f) * density, paint)
        }
        Motif.Fog -> repeat(BANDS) {
            paint.style = Paint.Style.FILL
            val x = rnd.nextFloat() * w
            val y = h * (0.15f + rnd.nextFloat() * 0.7f)
            val band = w * 0.8f
            paint.shader = LinearGradient(
                x, 0f, x + band, 0f,
                intArrayOf(Color.TRANSPARENT, Color.argb(64, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(x, y, x + band, y + 60f * density, paint)
            paint.shader = null
        }
    }
    paint.style = Paint.Style.FILL
    paint.color = Color.argb((SKY_SCRIM * 255).roundToInt(), 0, 0, 0)
    canvas.drawRect(0f, 0f, w, h, paint)
}

/** One cloud, the same shape as the app's: three bumps on a flat base, about [width] wide. */
private fun drawCloudShape(canvas: Canvas, left: Float, top: Float, width: Float, paint: Paint) {
    val h = width * 0.42f
    paint.style = Paint.Style.FILL
    paint.color = Color.argb(56, 255, 255, 255)
    canvas.drawRoundRect(RectF(left, top + h * 0.45f, left + width, top + h), h * 0.275f, h * 0.275f, paint)
    listOf(Triple(0.26f, 0.52f, 0.36f), Triple(0.5f, 0.36f, 0.5f), Triple(0.76f, 0.56f, 0.32f)).forEach { (cx, cy, r) ->
        canvas.drawCircle(left + width * cx, top + h * cy, h * r, paint)
    }
}

/** The sun's glow, high on the right, as in the app's sky. */
private fun paintSunGlow(canvas: Canvas, w: Float, h: Float, paint: Paint) {
    val cx = w * BODY_X
    val cy = h * BODY_Y
    val r = w * 0.55f
    paint.shader = RadialGradient(
        cx, cy, r,
        Color.argb(255, 255, 241, 176), Color.argb(0, 255, 241, 176),
        Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(cx, cy, r, paint)
    paint.shader = null
}
