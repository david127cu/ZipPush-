package app.zippush

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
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
    private lateinit var strip: CheckBox
    private lateinit var status: TextView
    private lateinit var upload: Button

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        System.setProperty("user.home", filesDir.absolutePath) // JGit lo necesita
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        fun button(text: String, action: () -> Unit) = Button(this).also {
            it.text = text
            it.setOnClickListener { action() }
            box.addView(it)
        }
        fun field(hint: String, type: Int = InputType.TYPE_TEXT_VARIATION_URI) = EditText(this).also {
            it.hint = hint
            it.inputType = InputType.TYPE_CLASS_TEXT or type
            box.addView(it)
        }
        button("Elegir ZIP") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
        }
        title = TextView(this).also { box.addView(it) }
        repo = field("https://github.com/usuario/repo.git")
        branch = field("Rama")
        token = field("Token", InputType.TYPE_TEXT_VARIATION_PASSWORD)
        email = field("Correo para el commit", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        strip = CheckBox(this).also { it.text = "Quitar carpeta raíz del ZIP"; box.addView(it) }
        message = field("Mensaje del commit", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        button("Guardar datos") { if (save()) status.text = "Datos guardados" }
        upload = button("Subir a GitHub") { confirm() }
        status = TextView(this).also { box.addView(it) }
        setContentView(ScrollView(this).apply { addView(box) })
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
            runOnUiThread { status.text = result; upload.isEnabled = true }
        }.start()
    }
}
