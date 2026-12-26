package app.zippush

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject

/** Ajustes: lista de ZIPs recordados por la app y edición de sus datos. */
class SettingsActivity : Activity() {
    private val store by lazy { Store(this) }
    private lateinit var ui: Ui
    private lateinit var list: LinearLayout
    private lateinit var editor: LinearLayout
    private var selected: String? = null

    override fun onCreate(state: Bundle?) {
        ui = Ui(this)
        setTheme(if (ui.dark) android.R.style.Theme_Material_NoActionBar
            else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(state)
        window.statusBarColor = ui.bg
        window.navigationBarColor = ui.bg
        if (!ui.dark) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(20), ui.dp(28), ui.dp(20), ui.dp(28))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ui.text("Ajustes", 30f, strong = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(ui.link("Volver") { finish() })
        page.addView(header)

        val zips = ui.card()
        zips.addView(ui.text("Zips", 18f, strong = true))
        zips.addView(ui.text("Proyectos que la aplicación recuerda", 13f, ui.muted), ui.below(2))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        zips.addView(list, ui.below(12))
        editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        zips.addView(editor, ui.below(4))
        page.addView(zips, ui.below(16))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ui.bg)
            isFillViewport = true
            addView(page)
        })
        selected = state?.getString("selected")
        refresh()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("selected", selected)
    }

    /** Reconstruye la lista y muestra el editor del proyecto seleccionado. */
    private fun refresh() {
        list.removeAllViews()
        val names = store.projects()
        if (names.isEmpty()) list.addView(ui.text("Aún no hay proyectos recordados", 14f, ui.muted))
        names.forEach { name ->
            list.addView(ui.row(name, name == selected) { select(name) }, ui.below(6))
        }
        val sel = selected
        if (sel != null) showEditor(sel)
        else { editor.removeAllViews(); editor.visibility = View.GONE }
    }

    private fun select(name: String) {
        selected = name
        refresh()
    }

    /** Campos editables con los datos del proyecto seleccionado. */
    private fun showEditor(project: String) {
        editor.removeAllViews()
        editor.visibility = View.VISIBLE
        editor.addView(ui.text("Datos de $project", 15f, strong = true))
        val plain = InputType.TYPE_CLASS_TEXT
        val repo = ui.input(editor, "Repositorio", "https://github.com/usuario/repo.git",
            plain or InputType.TYPE_TEXT_VARIATION_URI)
        val branch = ui.input(editor, "Rama", "main", plain or InputType.TYPE_TEXT_VARIATION_URI)
        val token = ui.input(editor, "Token", "github_pat_…",
            plain or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        var visible = false
        lateinit var eye: TextView
        eye = ui.link("Ver token") {
            visible = !visible
            val cursor = token.selectionEnd
            token.transformationMethod =
                if (visible) null else PasswordTransformationMethod.getInstance()
            token.setSelection(cursor.coerceAtLeast(0))
            eye.text = if (visible) "Ocultar token" else "Ver token"
        }
        editor.addView(eye, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.END })
        val email = ui.input(editor, "Correo", "tu@correo.com",
            plain or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)

        val d = store.load(project) ?: JSONObject()
        repo.setText(d.optString("repo"))
        branch.setText(d.optString("branch", "main"))
        token.setText(d.optString("token"))
        email.setText(d.optString("email"))

        val status = ui.text("", 14f, ui.muted).apply { gravity = Gravity.CENTER }
        editor.addView(status, ui.below(8))
        val save = ui.button("Guardar datos", false)
        save.setOnClickListener {
            if (!repo.value().startsWith("https://github.com/") || branch.value().isEmpty() ||
                token.value().isEmpty() || email.value().isEmpty()) {
                status.text = "Completa rama, token, correo y una URL https://github.com/..."
                status.setTextColor(ui.red)
                return@setOnClickListener
            }
            store.save(project, JSONObject().put("repo", repo.value()).put("branch", branch.value())
                .put("token", token.value()).put("email", email.value()))
            status.text = "Datos guardados"
            status.setTextColor(ui.green)
        }
        editor.addView(save, ui.below(8))
    }
}

private fun EditText.value() = text.toString().trim()