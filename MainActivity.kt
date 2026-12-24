package app.zippush

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.widget.*
import org.json.JSONObject
import java.io.File

class MainActivity : Activity() {
    private val store by lazy { Store(this) }
    private var zipUri: Uri? = null
    private var project = ""
    private lateinit var title: TextView
    private lateinit var repo: EditText
    private lateinit var branch: EditText
    private lateinit var token: EditText
    private lateinit var email: EditText
    private lateinit var message: EditText
    private lateinit var strip: Switch
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var upload: Button
    private lateinit var theme: TextView

    override fun onCreate(state: Bundle?) {
        val ui = Ui(this)
        setTheme(if (ui.dark) android.R.style.Theme_Material_NoActionBar
            else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(state)
        System.setProperty("user.home", filesDir.absolutePath) // JGit lo necesita
        window.statusBarColor = ui.bg
        window.navigationBarColor = ui.bg
        if (!ui.dark) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(20), ui.dp(28), ui.dp(20), ui.dp(28))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ui.text("ZipPush", 30f, strong = true), LinearLayout.LayoutParams(0, -2, 1f))
        theme = ui.link(if (ui.dark) "Tema claro" else "Tema oscuro") { ui.switchTheme() }
        header.addView(theme)
        page.addView(header)
        page.addView(ui.text("Publica un ZIP en tu repositorio", 15f, ui.muted), ui.below(2))

        val picker = ui.clickableCard()
        title = ui.text("Ningún archivo seleccionado", 15f, strong = true)
        picker.addView(title)
        picker.addView(ui.text("Elegir ZIP", 14f, ui.accent, true), ui.below(8))
        picker.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
        }
        page.addView(picker, ui.below(24))

        val plain = InputType.TYPE_CLASS_TEXT
        val target = ui.card()
        target.addView(ui.text("Destino", 18f, strong = true))
        repo = ui.input(target, "Repositorio", "https://github.com/usuario/repo.git",
            plain or InputType.TYPE_TEXT_VARIATION_URI)
        branch = ui.input(target, "Rama", "main", plain or InputType.TYPE_TEXT_VARIATION_URI)
        token = ui.input(target, "Token", "github_pat_…", plain or InputType.TYPE_TEXT_VARIATION_PASSWORD)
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
        target.addView(eye, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.END })
        page.addView(target, ui.below(12))

        val commit = ui.card()
        commit.addView(ui.text("Commit", 18f, strong = true))
        email = ui.input(commit, "Correo", "tu@correo.com",
            plain or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        message = ui.input(commit, "Mensaje", "Describe el cambio",
            plain or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        strip = ui.toggle("Quitar carpeta raíz del ZIP")
        commit.addView(strip, ui.below(10))
        page.addView(commit, ui.below(12))

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(ui.accent)
            visibility = View.GONE
        }
        page.addView(progress, ui.below(12))
        status = ui.text("", 14f, ui.muted).apply { gravity = Gravity.CENTER }
        status.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                val t = s.toString()
                status.setTextColor(when {
                    listOf("Error", "Primero", "Completa").any { t.startsWith(it) } -> ui.red
                    t.startsWith("Subido") || t == "Datos guardados" -> ui.green
                    else -> ui.muted
                })
            }
        })
        page.addView(status, ui.below(8))

        upload = ui.button("Subir a GitHub", true).apply { setOnClickListener { confirm() } }
        page.addView(upload, ui.below(12))
        val keep = ui.button("Guardar datos", false)
        keep.setOnClickListener { if (save()) status.text = "Datos guardados" }
        page.addView(keep, ui.below(8))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ui.bg)
            isFillViewport = true
            addView(page)
        })
        state?.let { restore(it) }
    }

    private fun fields() = listOf(repo, branch, token, email, message)

    // Al cambiar de tema la pantalla se recrea: se conserva lo escrito
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("uri", zipUri?.toString())
        out.putString("project", project)
        out.putString("title", title.text.toString())
        out.putString("status", status.text.toString())
        out.putBoolean("strip", strip.isChecked)
        out.putStringArray("fields", fields().map { it.text.toString() }.toTypedArray())
    }

    private fun restore(state: Bundle) {
        zipUri = state.getString("uri")?.let { Uri.parse(it) }
        project = state.getString("project").orEmpty()
        title.text = state.getString("title")
        status.text = state.getString("status")
        strip.isChecked = state.getBoolean("strip")
        state.getStringArray("fields")?.let { v -> fields().forEachIndexed { i, f -> f.setText(v[i]) } }
    }

    @Deprecated("Suficiente para uso personal")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        val file = contentResolver.query(uri, null, null, null, null)?.use {
            it.moveToFirst()
            it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        } ?: return
        zipUri = uri
        project = projectName(file)
        title.text = "$file\nProyecto: $project"
        val d = store.load(project) ?: JSONObject()
        repo.setText(d.optString("repo"))
        branch.setText(d.optString("branch", "main"))
        token.setText(d.optString("token"))
        email.setText(d.optString("email"))
        strip.isChecked = d.optBoolean("strip", true)
        message.setText("Actualizar desde $file")
        status.text = if (d.length() == 0) "Proyecto nuevo: completa los datos" else "Datos recuperados"
    }

    /** "miapp-v1.2 (1).zip" y "miapp-main.zip" se reconocen como "miapp". */
    private fun projectName(file: String): String {
        val suffix = Regex("(\\s*\\(\\d+\\)|[-_ ]v?\\d+([._-]\\d+)*|[-_](main|master))$", RegexOption.IGNORE_CASE)
        val base = file.replace(Regex("\\.zip$", RegexOption.IGNORE_CASE), "")
        var name = base
        while (suffix.containsMatchIn(name)) name = name.replace(suffix, "")
        return name.ifBlank { base }.lowercase()
    }

    private fun EditText.value() = text.toString().trim()

    private fun save(): Boolean {
        if (zipUri == null) { status.text = "Primero elige un ZIP"; return false }
        if (!repo.value().startsWith("https://github.com/") || branch.value().isEmpty() ||
            token.value().isEmpty() || email.value().isEmpty()) {
            status.text = "Completa rama, token, correo y una URL https://github.com/..."
            return false
        }
        store.save(project, JSONObject().put("repo", repo.value()).put("branch", branch.value())
            .put("token", token.value()).put("email", email.value()).put("strip", strip.isChecked))
        return true
    }

    private fun confirm() {
        if (!save()) return
        AlertDialog.Builder(this)
            .setTitle("¿Reemplazar el contenido del repositorio?")
            .setMessage("${title.text}\n\n${repo.value()}\nRama: ${branch.value()}\n\nLo que no esté en el ZIP se eliminará.")
            .setPositiveButton("Subir") { _, _ -> run() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun run() {
        val uri = zipUri!!
        val url = repo.value(); val ref = branch.value(); val key = token.value()
        val mail = email.value(); val root = strip.isChecked
        val msg = message.value().ifEmpty { "Actualización" }
        upload.isEnabled = false
        upload.alpha = 0.5f
        theme.isEnabled = false
        upload.text = "Subiendo…"
        progress.visibility = View.VISIBLE
        status.text = "Subiendo..."
        Thread {
            val zip = File(cacheDir, "in.zip")
            val work = File(cacheDir, "repo")
            val result = try {
                contentResolver.openInputStream(uri)!!.use { i -> zip.outputStream().use { i.copyTo(it) } }
                GitUpdater.update(work, zip, url, ref, key, mail, msg, root)
            } catch (e: Throwable) {
                "Error: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                zip.delete()
                work.deleteRecursively()
            }
            runOnUiThread {
                status.text = result
                upload.isEnabled = true
                upload.alpha = 1f
                theme.isEnabled = true
                upload.text = "Subir a GitHub"
                progress.visibility = View.GONE
            }
        }.start()
    }
}
