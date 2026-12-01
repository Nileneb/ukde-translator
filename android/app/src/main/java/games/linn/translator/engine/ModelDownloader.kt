package games.linn.translator.engine

import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * One-time download of the model bundle described by `manifest.json` (scripts/make_manifest.py).
 * Resumes partial files via HTTP Range and verifies every file's SHA-256 before it is used.
 */
class ModelDownloader(private val baseUrl: String, private val paths: ModelPaths) {

    data class Progress(val doneBytes: Long, val totalBytes: Long, val file: String)

    private data class Entry(val path: String, val size: Long, val sha256: String)

    fun download(onProgress: (Progress) -> Unit) {
        val manifest = JSONObject(fetchText("$baseUrl/manifest.json"))
        val files = manifest.getJSONArray("files").let { a ->
            List(a.length()) { a.getJSONObject(it).run { Entry(getString("path"), getLong("size"), getString("sha256")) } }
        }
        val total = files.sumOf { it.size }
        var done = 0L
        for (e in files) {
            val target = File(paths.root, e.path)
            if (target.length() == e.size && sha256(target) == e.sha256) {
                done += e.size
                onProgress(Progress(done, total, e.path))
                continue
            }
            val part = File(target.path + ".part")
            target.parentFile!!.mkdirs()
            fetchFile("$baseUrl/${e.path}", part, e.size) { n -> onProgress(Progress(done + n, total, e.path)) }
            val actual = sha256(part)
            if (actual != e.sha256) {
                part.delete()
                error("checksum mismatch for ${e.path}: $actual")
            }
            check(part.renameTo(target)) { "rename failed: $part" }
            done += e.size
        }
        File(paths.root, "manifest.json").writeText(manifest.toString())
    }

    private fun fetchText(url: String): String {
        val c = open(url, 0)
        return c.inputStream.use { it.readBytes().decodeToString() }.also { c.disconnect() }
    }

    private fun fetchFile(url: String, part: File, size: Long, onBytes: (Long) -> Unit) {
        var offset = part.length().takeIf { it < size } ?: 0L
        val c = open(url, offset)
        // WHY: a server that ignores Range answers 200 with the whole file; appending would corrupt it.
        if (c.responseCode == HttpURLConnection.HTTP_OK) offset = 0
        RandomAccessFile(part, "rw").use { out ->
            out.setLength(offset)
            out.seek(offset)
            c.inputStream.use { input ->
                val buf = ByteArray(1 shl 16)
                var written = offset
                var lastReport = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    written += n
                    if (written - lastReport > 1 shl 20) { onBytes(written); lastReport = written }
                }
                onBytes(written)
            }
        }
        c.disconnect()
    }

    private fun open(url: String, offset: Long): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        if (offset > 0) c.setRequestProperty("Range", "bytes=$offset-")
        val code = c.responseCode
        check(code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_PARTIAL) { "HTTP $code for $url" }
        return c
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s ->
            val buf = ByteArray(1 shl 20)
            while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
