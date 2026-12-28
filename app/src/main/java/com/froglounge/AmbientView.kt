package com.froglounge

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

/**
 * A transparent overlay that draws ambient life (fireflies, a hopping frog) ON TOP of the
 * dashboard. It never participates in layout. This is the first pass; the full roster
 * (Barnacle, Kermit, Gorf, George, the gecko, birds, chameleon, gorilla) and ambient
 * sound land in later phases.
 */
class AmbientView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val flies = ArrayList<Fly>()
    private val frog = Frog()

    private class Fly(var x: Float, var y: Float, val phase: Float, val speed: Float, val drift: Float)
    private class Frog { var x = 0f; var hop = 0f; var dir = 1f }

    private val anim = object : Runnable {
        override fun run() {
            t += 0.016f
            step()
            invalidate()
            postOnAnimationDelayed(this, 16L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post { seed() }
        removeCallbacks(anim)
        postOnAnimation(anim)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(anim)
    }

    private fun seed() {
        flies.clear()
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        repeat(14) {
            flies.add(
                Fly(
                    Random.nextFloat() * w,
                    Random.nextFloat() * h * 0.7f,
                    Random.nextFloat() * 6.28f,
                    0.2f + Random.nextFloat() * 0.5f,
                    Random.nextFloat() * 0.6f - 0.3f
                )
            )
        }
        frog.x = w * 0.2f
    }

    private fun step() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w < 2f || h < 2f) return
        if (flies.isEmpty()) seed()
        for (f in flies) {
            f.y -= f.speed
            f.x += sin((t + f.phase) * 0.9f) * f.drift
            if (f.y < -10f) {
                f.y = h * 0.7f
                f.x = Random.nextFloat() * w
            }
        }
        frog.x += frog.dir * 0.8f
        frog.hop = sin(t * 4f).coerceAtLeast(0f)
        if (frog.x > w * 0.95f) frog.dir = -1f
        if (frog.x < w * 0.05f) frog.dir = 1f
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()

        // fireflies
        for (f in flies) {
            val a = 0.35f + 0.65f * ((sin((t + f.phase) * 2.2f) + 1f) / 2f)
            paint.color = Color.argb((a * 180).toInt().coerceIn(0, 255), 251, 230, 160)
            canvas.drawCircle(f.x, f.y, 3.2f, paint)
        }

        // a little frog hopping along the bottom
        val fy = h - 26f - frog.hop * 22f
        paint.color = Color.rgb(0x59, 0xA0, 0x5E)
        canvas.drawOval(frog.x - 14f, fy - 10f, frog.x + 14f, fy + 10f, paint)
        canvas.drawCircle(frog.x - 7f, fy - 10f, 5f, paint)
        canvas.drawCircle(frog.x + 7f, fy - 10f, 5f, paint)
        paint.color = Color.rgb(0x12, 0x2E, 0x1D)
        canvas.drawCircle(frog.x - 7f, fy - 11f, 2f, paint)
        canvas.drawCircle(frog.x + 7f, fy - 11f, 2f, paint)
    }
}
