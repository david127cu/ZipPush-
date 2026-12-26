package app.zippush

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Datos por proyecto, cifrados con una clave de Android Keystore. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("projects", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("zippush", null) as SecretKey?)?.let { return it }
        val spec = KeyGenParameterSpec.Builder("zippush",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").run { init(spec); generateKey() }
    }

    fun save(project: String, data: JSONObject) {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val bytes = c.iv + c.doFinal(data.toString().toByteArray())
        prefs.edit().putString(project, Base64.encodeToString(bytes, Base64.NO_WRAP)).apply()
    }

    fun load(project: String): JSONObject? = runCatching {
        val b = Base64.decode(prefs.getString(project, null)!!, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        JSONObject(String(c.doFinal(b, 12, b.size - 12)))
    }.getOrNull()

    /** Nombres de todos los proyectos recordados. */
    fun projects(): List<String> = prefs.all.keys.sorted()
}
