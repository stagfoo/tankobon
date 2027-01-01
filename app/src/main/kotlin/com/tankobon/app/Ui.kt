package com.tankobon.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.StateListAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The look: stagfoo-design (github.com/stagfoo/stagfoo-design, values from its tokens/tokens.json).
 * Bloom (light): pink checker with pastel bloom, frosted white glass, purple pills.
 * Night (dark): obsidian with a 16px grid, lime accent, violet highlight.
 * The mood follows the system's dark mode.
 */
object Ui {
    class Mood(
        val bg: Int, val bgAlt: Int, val surface: Int, val glass: Int, val rim: Int,
        val ink: Int, val inkSoft: Int, val line: Int, val accent: Int, val onAccent: Int,
        val highlight: Int, val good: Int, val bloom: IntArray, val checker: Boolean,
    )

    private fun c(hex: String) = Color.parseColor(hex)
    private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color.argb((a * 255).toInt(), r, g, b)

    val BLOOM = Mood(
        bg = c("#FFE3EF"), bgAlt = c("#FFCFE4"), surface = Color.WHITE, glass = rgba(255, 255, 255, 0.62f),
        rim = rgba(255, 255, 255, 0.92f), ink = c("#3F3A52"), inkSoft = c("#8A879B"), line = c("#F3D3E2"),
        accent = c("#8E6FE0"), onAccent = Color.WHITE, highlight = c("#FF6FA5"), good = c("#5EC96B"),
        bloom = intArrayOf(c("#FFE08A"), c("#9BE8FF"), c("#BAFFD9"), c("#FFB3E0")), checker = true,
    )
    val NIGHT = Mood(
        bg = c("#0D0D11"), bgAlt = c("#16161F"), surface = c("#1E1E2A"), glass = rgba(18, 18, 24, 0.85f),
        rim = rgba(255, 255, 255, 0.12f), ink = Color.WHITE, inkSoft = c("#A0A0B5"), line = c("#2E2E42"),
        accent = c("#C6FF00"), onAccent = c("#0D0D11"), highlight = c("#7F4FEC"), good = c("#2EE9A6"),
        bloom = intArrayOf(c("#7F4FEC"), c("#00E1FF"), c("#2EE9A6"), c("#FF6EC1")), checker = false,
    )

    var m = BLOOM; private set
    val INK get() = m.ink
    val SOFT get() = m.inkSoft

    private var outfit = Typeface.DEFAULT
    private var outfitBold = Typeface.DEFAULT_BOLD
    private var outfitHeavy = Typeface.DEFAULT_BOLD
    private var mono = Typeface.MONOSPACE

    /** Picks the mood from the system's dark mode and loads the bundled fonts. Call before building views. */
    fun init(ctx: Context) {
        val night = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        m = if (night) NIGHT else BLOOM
        fun outfitAt(w: Int) = runCatching {
            Typeface.Builder(ctx.assets, "fonts/Outfit.ttf").setFontVariationSettings("'wght' $w").build()
        }.getOrNull()
        outfit = outfitAt(500) ?: outfit
        outfitBold = outfitAt(700) ?: outfitBold
        outfitHeavy = outfitAt(800) ?: outfitHeavy
        mono = runCatching { Typeface.createFromAsset(ctx.assets, "fonts/SpaceMono-Bold.ttf") }.getOrNull() ?: mono
    }

    fun dp(ctx: Context, v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)
    fun dp(ctx: Context, v: Int) = dp(ctx, v.toFloat()).toInt()

    /** [color] with [a] of its alpha. */
    private fun alpha(color: Int, a: Float) = Color.argb((Color.alpha(color) * a).toInt(), Color.red(color), Color.green(color), Color.blue(color))
    /** A state layer (Material): [over] washed over [base] at [a]. */
    private fun wash(base: Int, over: Int, a: Float) = Color.rgb(
        (Color.red(base) * (1 - a) + Color.red(over) * a).toInt(),
        (Color.green(base) * (1 - a) + Color.green(over) * a).toInt(),
        (Color.blue(base) * (1 - a) + Color.blue(over) * a).toInt())

    /** The page: bloom's checker with pastel bloom, or night's tech grid with a faint glow. */
    class Pattern(ctx: Context) : Drawable() {
        private val mood = m
        private val cell = dp(ctx, if (mood.checker) 22f else 16f)
        private val fill = Paint().apply { color = mood.bgAlt }
        private val grid = Paint().apply { color = mood.line; strokeWidth = dp(ctx, 1f) }
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(c: Canvas) {
            val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
            c.drawColor(mood.bg)
            if (mood.checker) {
                var y = 0f; var row = 0
                while (y < h) {
                    var x = if (row % 2 == 0) 0f else cell
                    while (x < w) { c.drawRect(x, y, x + cell, y + cell, fill); x += cell * 2 }
                    y += cell; row++
                }
            } else {
                var x = 0f; while (x < w) { c.drawLine(x, 0f, x, h, grid); x += cell }
                var y = 0f; while (y < h) { c.drawLine(0f, y, w, y, grid); y += cell }
            }
            // Soft blobs of bloom in the corners.
            val r = maxOf(w, h) * 0.45f
            if (r <= 0f) return
            val spots = listOf(0f to 0f, w to h * 0.35f, 0f to h * 0.75f, w * 0.7f to h)
            spots.forEachIndexed { i, (x, y) ->
                val col = mood.bloom[i % mood.bloom.size]
                glow.shader = RadialGradient(x, y, r, alpha(col, if (mood.checker) 0.55f else 0.18f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(x, y, r, glow)
            }
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE
    }

    fun page(ctx: Context): Drawable = Pattern(ctx)

    private fun shape(ctx: Context, fill: Int, stroke: Int, radius: Float, width: Float) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(ctx, radius)
        if (width > 0) setStroke(dp(ctx, width).toInt(), stroke)
    }

    /** Frosted glass with a thick rim and the signature 26px corners. */
    fun glass(ctx: Context) = shape(ctx, m.glass, m.rim, 26f, 2f)

    /** A glass header: screen titles. */
    fun band(ctx: Context, title: String, sub: String? = null) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = glass(ctx)
        setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12))
        addView(text(ctx, title, 22f, m.ink, bold = true).apply {
            typeface = outfitHeavy; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        if (sub != null) addView(text(ctx, sub, 14f, m.inkSoft))
    }

    /** ACCENT is the one main action on a screen; SOLID is a big everyday button (page turns); PLAIN is the rest. */
    enum class Kind { PLAIN, SOLID, ACCENT }

    private val standard = PathInterpolator(0.2f, 0f, 0f, 1f)

    /** Squash to 0.96 while pressed (stagfoo motion: press 0.96, fast 120ms). */
    private fun squash(): StateListAnimator = StateListAnimator().apply {
        fun to(s: Float) = AnimatorSet().apply {
            playTogether(ObjectAnimator.ofFloat(null, View.SCALE_X, s), ObjectAnimator.ofFloat(null, View.SCALE_Y, s))
            duration = 120; interpolator = standard
        }
        addState(intArrayOf(android.R.attr.state_pressed), to(0.96f))
        addState(intArrayOf(), to(1f))
    }

    private data class Look(val fill: Int, val stroke: Int, val width: Float, val fg: Int)

    /** A pill. Pressing washes it with ink and squashes it; d-pad focus adds a 3px highlight ring. */
    fun button(ctx: Context, label: String, kind: Kind = Kind.PLAIN, size: Float = 18f, onClick: () -> Unit) = Button(ctx).apply {
        text = label; isAllCaps = false; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); typeface = outfitBold
        elevation = 0f; stateListAnimator = squash()
        minHeight = dp(ctx, 56); minimumHeight = dp(ctx, 56)
        setPadding(dp(ctx, 18), dp(ctx, 8), dp(ctx, 18), dp(ctx, 8))
        val (fill, stroke, width, fg) = when (kind) {
            Kind.PLAIN -> Look(m.glass, m.rim, 2f, m.ink)
            Kind.SOLID -> Look(m.surface, m.line, 1.5f, m.ink)
            Kind.ACCENT -> Look(m.accent, m.accent, 0f, m.onAccent)
        }
        val solid = if (Color.alpha(fill) < 255) wash(m.bg, fill, Color.alpha(fill) / 255f) else fill
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(ctx, wash(solid, fg, 0.10f), stroke, 999f, width))
            addState(intArrayOf(android.R.attr.state_focused), shape(ctx, wash(solid, fg, 0.10f), m.highlight, 999f, 3f))
            addState(intArrayOf(), shape(ctx, fill, stroke, 999f, width))
        }
        setTextColor(fg)
        setOnClickListener { onClick() }
    }

    fun text(ctx: Context, s: String, size: Float, color: Int = m.ink, bold: Boolean = false) = TextView(ctx).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color)
        typeface = if (bold) outfitBold else outfit
        setLineSpacing(0f, 1.15f)
    }

    /** Space Mono, upper case, tracked out: counters, keys and field labels ("3 / 12 READ"). */
    fun label(ctx: Context, s: String, size: Float = 12f, color: Int = m.inkSoft) = TextView(ctx).apply {
        text = s.uppercase(); setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color)
        typeface = mono; letterSpacing = 0.06f
    }

    /** A big counter in Space Mono ("12 / 48"). */
    fun counter(ctx: Context, s: String, size: Float) = TextView(ctx).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(m.ink); typeface = mono
    }

    /** A card (covers on the shelf, lists): surface with a fine line; the selected one gets the highlight ring. */
    fun card(ctx: Context, selected: Boolean = false) =
        if (selected) shape(ctx, m.surface, m.highlight, 16f, 3f) else shape(ctx, m.surface, m.line, 16f, 1.5f)

    /** Seek bars and the like: accent track, highlight thumb. */
    val trackTint: ColorStateList get() = ColorStateList.valueOf(m.accent)
    val thumbTint: ColorStateList get() = ColorStateList.valueOf(m.highlight)

    // ---- colour from a name (same FNV-1a as stagfoo-design's sf.js / name_colour.dart) ----

    fun nameHash(s: String): Long {
        var h = 0x811c9dc5L
        s.trim().lowercase().codePoints().forEach { h = ((h xor it.toLong()) * 0x01000193L) and 0xFFFFFFFFL }
        return h
    }

    fun hueOf(name: String) = (nameHash(name) % 360).toInt()

    /** The look of a cover with no picture: a pastel (bloom) or deep (night) colour from its title. */
    fun coverColour(title: String) =
        Color.HSVToColor(floatArrayOf(hueOf(title).toFloat(), if (m.checker) 0.35f else 0.55f, if (m.checker) 0.98f else 0.45f))

    // ---- the critter (Tankobon's mascot in 3D, rendered from stagfoo-design by scripts/critters.mjs) ----

    /** It moves, unless animations are turned off in Android's settings: then it stands still. */
    fun critter(ctx: Context, mood: CritterArt, sizeDp: Int = 120) = ImageView(ctx).apply {
        val art = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources, mood.res))
        setImageDrawable(art); contentDescription = "Tankobon's critter"
        if (ValueAnimator.areAnimatorsEnabled()) (art as? AnimatedImageDrawable)?.start()
        // One scale for every state, so it doesn't grow or shrink between screens.
        fun size(px: Int) = dp(ctx, sizeDp) * px / CritterArt.entries.maxOf { it.height }
        layoutParams = LinearLayout.LayoutParams(size(mood.width), size(mood.height)).apply { gravity = Gravity.CENTER_HORIZONTAL }
    }

    /** An empty, waiting or error screen: the critter, a heading, a line, and the action that fixes it. */
    fun state(ctx: Context, mood: CritterArt, title: String, message: String, action: View? = null, sizeDp: Int = 120) =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = shape(ctx, m.surface, m.line, 26f, 1.5f)
            setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 20))
            addView(critter(ctx, mood, sizeDp))
            addView(text(ctx, title, 20f, m.ink, bold = true).apply { gravity = Gravity.CENTER }, lp())
            addView(gap(ctx, 6))
            addView(text(ctx, message, 16f, m.inkSoft).apply { gravity = Gravity.CENTER }, lp())
            if (action != null) { addView(gap(ctx, 16)); addView(action, lp()) }
        }

    fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, weight: Float = 0f) =
        LinearLayout.LayoutParams(w, h, weight)

    fun row(ctx: Context, gapDp: Int, vararg views: View) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        views.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) marginStart = dp(ctx, gapDp)
            })
        }
    }

    fun gap(ctx: Context, h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(ctx, h)) }
}

/**
 * Lays its one child out turned by [degrees] (0, 90, -90 or 180), with width and height
 * swapped for quarter turns. Touches are turned with it, so buttons still work.
 */
class Turned(ctx: Context) : FrameLayout(ctx) {
    var degrees = 0
        set(v) { if (field != v) { field = v; requestLayout() } }

    private val quarter get() = degrees == 90 || degrees == -90

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec); val h = MeasureSpec.getSize(heightSpec)
        setMeasuredDimension(w, h)
        val (cw, ch) = if (quarter) h to w else w to h
        getChildAt(0)?.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val c = getChildAt(0) ?: return
        val w = r - l; val h = b - t
        c.layout(0, 0, c.measuredWidth, c.measuredHeight)
        c.pivotX = 0f; c.pivotY = 0f
        c.rotation = degrees.toFloat()
        when (degrees) {
            90 -> { c.translationX = w.toFloat(); c.translationY = 0f }
            -90 -> { c.translationX = 0f; c.translationY = h.toFloat() }
            180 -> { c.translationX = w.toFloat(); c.translationY = h.toFloat() }
            else -> { c.translationX = 0f; c.translationY = 0f }
        }
    }
}
