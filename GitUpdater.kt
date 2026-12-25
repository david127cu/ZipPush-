package app.zippush

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.RemoteRefUpdate.Status
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.File
import java.util.zip.ZipFile

object GitUpdater {
    fun update(work: File, zip: File, url: String, branch: String, token: String,
               email: String, message: String): String {
        work.deleteRecursively()
        val creds = UsernamePasswordCredentialsProvider("x-access-token", token)
        return Git.cloneRepository().setURI(url).setDirectory(work).setBranch(branch)
            .setCredentialsProvider(creds).call().use { git ->
                val repo = git.repository
                if (repo.resolve("HEAD") == null) repo.updateRef("HEAD").link("refs/heads/$branch")
                check(repo.branch == branch) { "La rama '$branch' no existe en el repositorio" }
                // Conserva los permisos de ejecución (gradlew, scripts)
                repo.config.setBoolean("core", null, "filemode", false)
                repo.config.save()

                work.listFiles()!!.filter { it.name != ".git" }.forEach { it.deleteRecursively() }
                unzip(zip, work)

                git.add().addFilepattern(".").call()
                git.add().setUpdate(true).addFilepattern(".").call() // eliminados
                if (!git.status().call().hasUncommittedChanges()) return@use "Sin cambios que subir"

                val me = PersonIdent("ZipPush", email)
                val commit = git.commit().setMessage(message).setAuthor(me).setCommitter(me).call()
                git.push().setRemote("origin").setCredentialsProvider(creds)
                    .setRefSpecs(RefSpec("HEAD:refs/heads/$branch")).call()
                    .flatMap { it.remoteUpdates }
                    .forEach {
                        check(it.status == Status.OK || it.status == Status.UP_TO_DATE) {
                            "GitHub rechazó el push: ${it.status} ${it.message.orEmpty()}"
                        }
                    }
                "Subido: ${commit.name.take(7)}"
            }
    }

    private fun unzip(source: File, dest: File) = ZipFile(source).use { zip ->
        val files = zip.entries().toList()
            .filter { !it.isDirectory && !it.name.startsWith("__MACOSX/") }
        check(files.isNotEmpty()) { "El ZIP está vacío" }
        // Detección automática: solo se quita la carpeta raíz si TODO el
        // contenido está dentro de una única carpeta de primer nivel.
        val root = files.first().name.substringBefore('/')
        val strip = root.isNotEmpty() && files.all { it.name.startsWith("$root/") }
        val base = dest.canonicalPath + File.separator
        for (entry in files) {
            val name = if (strip) entry.name.removePrefix("$root/") else entry.name
            if (name.split('/').any { it.equals(".git", true) }) continue
            val out = File(dest, name).canonicalFile
            check(out.path.startsWith(base)) { "Ruta no permitida en el ZIP: $name" }
            out.parentFile!!.mkdirs()
            zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
        }
    }
}
