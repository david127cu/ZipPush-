package app.zippush

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.view.animation.ViewAnimationUtils
import android.widget.*

/** Sistema visual: colores, medidas y componentes (claro, oscuro y neon). */
class Ui(private val a: Activity) {
    private val prefs = a.getSharedPreferences("ui", 0)

    /** "light", "dark" o "neon". Sin preferencia guardada: modo noche del sistema. */
    val mode = prefs.getString("theme", null) ?: run {
        val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        if (prefs.getBoolean("dark", night)) "dark" else "light" // migra la preferencia antigua
    }
    val dark = mode != "light" // neon también se apoya en la base oscura

    /** Tema que se aplicará al pulsar el ícono (ciclo claro → oscuro → neon). */
    private val next = when (mode) { "light" -> "dark"; "dark" -> "neon"; else -> "light" }

    fun switchTheme() {
        prefs.edit().putString("theme", next).apply()
        a.recreate()
    }

    /** Ícono del *siguiente* tema (el que se aplicará al tocarlo); al pulsarlo se alterna. */
    fun themeIcon(action: () -> Unit): ImageView {
        val icon = when (next) {
            "light" -> R.drawable.ic_theme_light
            "dark" -> R.drawable.ic_theme_dark
            else -> R.drawable.ic_theme_neon
        }
        val label = when (next) {
            "light" -> "Tema claro"
            "dark" -> "Tema oscuro"
            else -> "Tema neon"
        }
        return ImageView(a).apply {
            setImageResource(icon)
            contentDescription = "Cambiar a $label: pulsa para cambiar de tema"
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                .apply { gravity = Gravity.CENTER_VERTICAL }
            setPadding(dp(6), dp(6), dp(6), dp(6))
            foreground = RippleDrawable(
                ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x22000000), null, null)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
    }

    /** Ícono de ajustes (engranaje); abre la pantalla de ajustes. */
    fun settingsIcon(action: () -> Unit): ImageView = ImageView(a).apply {
        setImageResource(R.drawable.ic_settings)
        setColorFilter(muted)
        contentDescription = "Ajustes"
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            .apply { gravity = Gravity.CENTER_VERTICAL }
        setPadding(dp(9), dp(9), dp(9), dp(9))
        foreground = RippleDrawable(
            ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x22000000), null, null)
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
    }

    private fun c(light: String, dark: String, neon: String) = Color.parseColor(
        when (mode) { "light" -> light; "neon" -> neon; else -> dark })
    val bg = c("#F6F7F9", "#0E1014", "#060312")
    val surface = c("#FFFFFF", "#171A21", "#120A2A")
    val ink = c("#111318", "#F3F4F6", "#EDEBFF")
    val muted = c("#667085", "#98A1B2", "#8C86B8")
    val line = c("#E4E7EC", "#2A2F3A", "#2C1E55")
    val accent = c("#2F5BEA", "#86A2FF", "#00F0FF") // cian neón
    val green = c("#067647", "#6CE9A6", "#39FF14")  // verde neón
    val red = c("#B42318", "#FDA29B", "#FF2D6F")    // rosa neón
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()

    fun below(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun shape(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun ripple(fill: Int, stroke: Int, radius: Int) = RippleDrawable(
        ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x33000000),
        shape(fill, stroke, radius), null)

    fun text(value: String, size: Float, color: Int = ink, strong: Boolean = false) =
        TextView(a).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (strong) typeface = medium
        }

    fun card() = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(surface, line, 20)
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    fun clickableCard() = card().apply {
        background = ripple(surface, line, 20)
        isClickable = true
        isFocusable = true
    }

    /** Fila clicable para listas; se resalta cuando está activa. */
    fun row(label: String, active: Boolean, action: () -> Unit) =
        text(label, 15f, strong = true).apply {
            setTextColor(if (active) accent else ink)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            minHeight = dp(48)
            background = ripple(if (active) line else surface, if (active) accent else line, 12)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    fun input(parent: LinearLayout, label: String, example: String, type: Int): EditText {
        val caption = text(label, 13f, muted, true)
        parent.addView(caption, below(14))
        val edit = EditText(a).apply {
            id = View.generateViewId()
            inputType = type
            hint = example
            textSize = 15f
            setTextColor(ink)
            setHintTextColor((muted and 0x00FFFFFF) or 0x99000000.toInt())
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), shape(bg, accent, 12))
                addState(intArrayOf(), shape(bg, line, 12))
            }
            minHeight = dp(48)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        caption.labelFor = edit.id
        parent.addView(edit, below(6))
        return edit
    }

    fun toggle(label: String) = Switch(a).apply {
        text = label
        textSize = 14f
        setTextColor(ink)
        minHeight = dp(48)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(accent, muted))
        trackTintList = ColorStateList(states, intArrayOf(accent, line))
    }

    fun link(label: String, action: () -> Unit) = text(label, 14f, accent, true).apply {
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(8), 0, dp(8), 0)
        setOnClickListener { action() }
    }

    fun button(label: String, primary: Boolean) = Button(a).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        typeface = medium
        gravity = Gravity.CENTER
        stateListAnimator = null
        minHeight = dp(54)
        setTextColor(if (primary) bg else ink)
        background = if (primary) ripple(ink, ink, 16) else ripple(bg, line, 16)
    }
}