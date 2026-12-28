import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream


val wispcraft = rootProject.file("target_teavm_javascript/javascript/wispcraft.js")
val via = rootProject.file("protocol/via.js")
val ffmpeg = rootProject.file("replaymod/ffmpeg/dist/ffmpeg-single.js")
val webgpu = listOf("shader", "memory", "textures", "pipelines", "context", "start").map { rootProject.file("src/main/java/reflex/webgpu/$it.js") }.let { listOf(rootProject.file("src/main/java/reflex/perf/terrain.js")) + it }
val letters = ('!'..'~').filter { it !in "<>&\"'\\`" }.take(85).joinToString("")

fun base85(bytes: ByteArray): String {
	val out = StringBuilder(bytes.size / 4 * 5 + 5)
	val five = CharArray(5)
	for (i in bytes.indices step 4) {
		var n = 0L
		for (j in 0 until 4) {
			n = n shl 8 or (if (i + j < bytes.size) bytes[i + j].toLong() and 255 else 0L)
		}
		for (j in 4 downTo 0) {
			five[j] = letters[(n % 85).toInt()]
			n /= 85
		}
		out.append(five)
	}
	return out.toString()
}

fun zip(bytes: ByteArray): ByteArray {
	val out = ByteArrayOutputStream()
	DeflaterOutputStream(out, Deflater(9)).use { it.write(bytes) }
	return out.toByteArray()
}

fun pack(html: String, id: String, end: String, read: (String) -> ByteArray, deflate: Boolean): String {
	val start = "<script type=\"text/plain\" id=\"$id\">"
	val from = html.indexOf(start)
	val to = html.indexOf(end, from)
	if (from < 0 || to < 0) {
		return html
	}
	var bytes = read(html.substring(from + start.length, to).trim())
	if (deflate) {
		bytes = zip(bytes)
	}
	val tag = "<script type=\"text/plain\" id=\"$id\" data-length=\"${bytes.size}\" data-letters=\"$letters\"${if (deflate) " data-deflate" else ""}>"
	return html.substring(0, from) + tag + "\n" + base85(bytes) + html.substring(to)
}

val replayAssets = tasks.register<Copy>("copyReplayAssets") {
	from(rootProject.file("replaymod/src/main/resources/assets"), rootProject.file("replaymod/jGui/src/main/resources/assets"))
	from(rootProject.file("litematica/src/main/resources/assets"), rootProject.file("litematica/malilib/src/main/resources/assets"))
	into(rootProject.file("desktopRuntime/resources/assets"))
}

tasks.matching { it.name.contains("Epk") || it.name.contains("EPK") }.configureEach {
	dependsOn(replayAssets)
}

tasks.matching { it.name.startsWith("make") && (it.name.endsWith("OfflineDownload") || it.name.endsWith("WasmClientBundle")) }.configureEach {
	doLast {
		outputs.files.asFileTree.filter { it.name.endsWith("html") && it.name.contains("Offline") }.forEach { file ->
			val before = file.readText()
			var html = pack(before, "launch_code", "\n</script>\n<script type=\"text/plain\" id=\"launch_assets\"", { it.toByteArray() }, true)
			if (html.contains("id=\"launch_assets\">\n\"data:")) {
				html = pack(html, "launch_assets", "\n</script>", { Base64.getDecoder().decode(it.trim('"').substringAfter("base64,")) }, false)
			}
			html = html.replace("id=\"wispcraft\">", "id=\"wispcraft\">\n" + wispcraft.readText())
			if (via.exists()) {
				val packed = pack("<script type=\"text/plain\" id=\"via\">\n</script>", "via", "\n</script>", { via.readBytes() }, true)
				html = html.replace("<script type=\"text/javascript\" id=\"wispcraft\">", packed + "\n<script type=\"text/javascript\" id=\"wispcraft\">")
			}
			if (ffmpeg.exists()) {
				html = html.replace("<script type=\"text/javascript\" id=\"wispcraft\">", "<script type=\"text/plain\" id=\"ffmpeg-single\">" + ffmpeg.readText() + "</script>\n<script type=\"text/javascript\">window.ffmpegSingle = document.getElementById(\"ffmpeg-single\");</script>\n<script type=\"text/javascript\" id=\"wispcraft\">")
			}
			val script = webgpu.joinToString("\n") { it.readText() }
			html = html.replace("<script type=\"text/javascript\" id=\"wispcraft\">", "<script type=\"text/javascript\" id=\"webgpu\">\n(function() {\n\"use strict\";\n$script\n})();\n</script>\n<script type=\"text/javascript\" id=\"wispcraft\">")
			file.writeText(html)
			println("${file.name}: ${before.length / 1000000} mb -> ${html.length / 1000000} mb")
		}
	}
}
