package com.inputa.next.feature.imports

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream
import kotlin.coroutines.cancellation.CancellationException

/** 文件导入失败时抛出，message 是英文 key，由界面层的 Text 统一翻译。 */
class ImportFileException(message: String) : Exception(message)

/**
 * 从 SAF 选中的文件里抽取纯文本，供导入课程的文本框使用。
 * 格式优先按扩展名判断，扩展名认不出来再看 mime；zip 只保留文本型条目，避免把图片等二进制读进内存。
 */
object DocumentTextExtractor {

    private const val UNSUPPORTED = "Unsupported file type. Supported: PDF, EPUB, DOCX, TXT, Markdown, HTML."
    private const val OPEN_FAILED = "Could not open the file."
    private const val NO_TEXT = "No text found in the file. Scanned or image-only files are not supported."
    private const val ENCODING = "Unsupported file encoding. Save the file as UTF-8 and try again."
    private const val PASSWORD = "This PDF is password protected."
    private const val TOO_LARGE =
        "This file is too large to import. Split it into smaller files or paste the text instead."

    /** 超过这个字节数直接拒绝：PDF/EPUB 解析会把整份内容读进内存，大文件必 OOM。 */
    private const val MAX_FILE_BYTES = 32L * 1024 * 1024

    /** 抽取后的正文上限；再长 LingQ 也切不动，留着只会拖垮输入与提交。 */
    private const val MAX_TEXT_CHARS = 400_000

    private enum class Format { Pdf, Epub, Docx, Text, Html }

    /** 进度未知（拿不到文件大小）时的占位值，界面按不确定进度条展示。 */
    const val PROGRESS_UNKNOWN = -1f

    data class Extracted(val name: String, val title: String, val text: String)

    /**
     * [onProgress] 收到 0f..1f 的字节进度；文件大小未知时保持 [PROGRESS_UNKNOWN]。
     * [isCancelled] 在每次读取前调用，返回 true 时抛 [CancellationException]，长文件可以中途放弃。
     */
    fun extract(
        context: Context,
        uri: Uri,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {},
    ): Extracted {
        val (name, totalBytes) = mediaInfo(context, uri)
        if (totalBytes > MAX_FILE_BYTES) throw ImportFileException(TOO_LARGE)
        val format = detectFormat(name, context.contentResolver.getType(uri))
            ?: throw ImportFileException(UNSUPPORTED)
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            val input = GuardedInputStream(stream, totalBytes, onProgress, isCancelled)
            when (format) {
                Format.Pdf -> pdfText(context, input)
                Format.Epub -> epubText(readTextEntries(input, isCancelled))
                Format.Docx -> docxText(
                    readTextEntries(input, isCancelled)["word/document.xml"]
                        ?: throw ImportFileException(NO_TEXT),
                )
                Format.Text -> decodeText(input.readBytes())
                Format.Html -> htmlToText(decodeText(input.readBytes()))
            }
        } ?: throw ImportFileException(OPEN_FAILED)
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw ImportFileException(NO_TEXT)
        if (trimmed.length > MAX_TEXT_CHARS) throw ImportFileException(TOO_LARGE)
        return Extracted(
            name = name,
            title = name.substringBeforeLast('.').ifBlank { name },
            text = trimmed,
        )
    }

    private fun mediaInfo(context: Context, uri: Uri): Pair<String, Long> {
        val cursor = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        ) ?: return "untitled" to -1L
        cursor.use {
            if (!it.moveToFirst()) return "untitled" to -1L
            val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
            val name = if (nameIndex >= 0) {
                it.getString(nameIndex)?.takeIf { value -> value.isNotBlank() }
            } else {
                null
            }
            val size = if (sizeIndex >= 0 && !it.isNull(sizeIndex)) it.getLong(sizeIndex) else -1L
            return (name ?: "untitled") to size
        }
    }

    /**
     * 读取时上报进度并检查取消：百分比取整变化才回调，避免刷屏重组；
     * 取消检查放在每次 read 之前，PDF/大文本也能及时停下。
     */
    private class GuardedInputStream(
        source: InputStream,
        private val totalBytes: Long,
        private val onProgress: (Float) -> Unit,
        private val isCancelled: () -> Boolean,
    ) : FilterInputStream(source) {
        private var readBytes = 0L
        private var lastPercent = -1

        override fun read(): Int {
            checkCancelled()
            val byte = `in`.read()
            if (byte >= 0) track(1)
            return byte
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            checkCancelled()
            val count = `in`.read(b, off, len)
            if (count > 0) track(count.toLong())
            return count
        }

        private fun checkCancelled() {
            if (isCancelled()) throw CancellationException("File read cancelled")
        }

        private fun track(count: Long) {
            if (totalBytes <= 0) return
            readBytes += count
            val percent = ((readBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
            if (percent != lastPercent) {
                lastPercent = percent
                onProgress(percent / 100f)
            }
        }
    }

    private fun detectFormat(name: String, mime: String?): Format? {
        when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> return Format.Pdf
            "epub" -> return Format.Epub
            "docx" -> return Format.Docx
            "txt", "text", "md", "markdown" -> return Format.Text
            "html", "htm" -> return Format.Html
        }
        return when {
            mime == "application/pdf" -> Format.Pdf
            mime == "application/epub+zip" -> Format.Epub
            mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> Format.Docx
            mime == "text/html" -> Format.Html
            mime?.startsWith("text/") == true -> Format.Text
            else -> null
        }
    }

    private fun pdfText(context: Context, stream: InputStream): String {
        PDFBoxResourceLoader.init(context)
        return try {
            PDDocument.load(stream).use { document -> PDFTextStripper().getText(document) }
        } catch (password: InvalidPasswordException) {
            throw ImportFileException(PASSWORD)
        }
    }

    /** 只收文本型条目：epub 的容器/目录/章节、docx 的 document.xml 都在里面。 */
    private fun readTextEntries(stream: InputStream, isCancelled: () -> Boolean): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(stream.buffered()).use { zip ->
            while (true) {
                if (isCancelled()) throw CancellationException("File read cancelled")
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && TEXT_ENTRY.matches(entry.name)) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun epubText(raw: Map<String, ByteArray>): String {
        val container = raw["META-INF/container.xml"]?.let { decodeText(it) }
        val opfPath = container
            ?.let { Regex("""\sfull-path\s*=\s*"([^"]+)"[^>]*>""").find(it)?.groupValues?.get(1) }
        val opf = opfPath?.let { path -> raw[path.substringBefore('#')]?.let { decodeText(it) } }
        if (opf != null && opfPath != null) {
            val base = opfPath.substringBeforeLast('/', "")
            val manifest = mutableMapOf<String, String>()
            Regex("""<item\b[^>]*>""").findAll(opf).forEach { match ->
                val id = Regex("""\sid\s*=\s*"([^"]+)"[^>]*>""").find(match.value)?.groupValues?.get(1)
                val href = Regex("""\shref\s*=\s*"([^"]+)"[^>]*>""").find(match.value)?.groupValues?.get(1)
                if (id != null && href != null) manifest[id] = href
            }
            val chapters = mutableListOf<String>()
            Regex("""<itemref\b[^>]*>""").findAll(opf).forEach { match ->
                val idref = Regex("""\sidref\s*=\s*"([^"]+)"[^>]*>""").find(match.value)?.groupValues?.get(1)
                val href = idref?.let { manifest[it] } ?: return@forEach
                val bytes = raw[resolveHref(base, href)] ?: return@forEach
                chapters += htmlToText(decodeText(bytes))
            }
            val text = chapters.filter { it.isNotBlank() }.joinToString("\n\n")
            if (text.isNotBlank()) return text
        }
        // 兜底：容器/目录缺失时按文件名顺序拼所有 HTML 章节
        return raw.keys
            .filter { Regex("""(?i).+\.x?html?$""").matches(it) }
            .sorted()
            .mapNotNull { raw[it] }
            .joinToString("\n\n") { htmlToText(decodeText(it)) }
    }

    private fun resolveHref(base: String, href: String): String {
        val clean = href.substringBefore('#').substringBefore('?').replace("%20", " ")
        return if (base.isEmpty()) clean else "$base/$clean"
    }

    private fun docxText(documentXml: ByteArray): String {
        var s = decodeText(documentXml)
        s = s.replace("</w:p>", "\n")
        s = s.replace("</w:tr>", "\n")
        s = s.replace(Regex("""<w:br\s*/>"""), "\n")
        s = s.replace(Regex("""<w:tab\s*/>"""), " ")
        s = Regex("(?s)<[^>]+>").replace(s, "")
        return decodeEntities(s)
    }

    private fun htmlToText(html: String): String {
        var s = Regex("""(?is)<(script|style|head|title)\b[^>]*>.*?</\1>""").replace(html, " ")
        s = Regex("""(?i)</?(?:td|th)\b[^>]*>""").replace(s, " ")
        s = Regex(
            """(?i)<br\s*/?>|</?(?:p|div|h[1-6]|li|ul|ol|tr|section|article|aside|blockquote|figcaption|header|footer|hr|table|figure|nav|main)\b[^>]*>""",
        ).replace(s, "\n")
        s = Regex("(?s)<[^>]+>").replace(s, "")
        s = decodeEntities(s)
        s = s.replace(Regex("""[\t\f  ]+"""), " ")
        s = s.replace(Regex(" *\\n *"), "\n")
        s = s.replace(Regex("\\n{3,}"), "\n\n")
        return s
    }

    /** 单次扫描解码，避免 &amp;amp; 这类二次解码。 */
    private fun decodeEntities(text: String): String =
        ENTITY.replace(text) { match ->
            val token = match.groupValues[1]
            when {
                token.startsWith("#") -> {
                    val codePoint = if (token.startsWith("#x") || token.startsWith("#X")) {
                        token.substring(2).toIntOrNull(16)
                    } else {
                        token.substring(1).toIntOrNull(10)
                    }
                    codePoint
                        ?.takeIf { Character.isValidCodePoint(it) }
                        ?.let { String(Character.toChars(it)) }
                        ?: match.value
                }
                else -> NAMED_ENTITIES[token.lowercase()] ?: match.value
            }
        }

    /** BOM → UTF-8 → GB18030；都失败时报编码错误，避免把乱码当正文导入。 */
    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        return strictDecode(bytes, Charsets.UTF_8)
            ?: gb18030()?.let { strictDecode(bytes, it) }
            ?: throw ImportFileException(ENCODING)
    }

    private fun strictDecode(bytes: ByteArray, charset: Charset): String? = try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (error: CharacterCodingException) {
        null
    }

    private fun gb18030(): Charset? = try {
        Charset.forName("GB18030")
    } catch (error: Exception) {
        null
    }

    private val TEXT_ENTRY = Regex("""(?i).+\.(x?html?|xml|opf|ncx)$""")

    private val ENTITY = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]*);""")

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "hellip" to "…", "mdash" to "—", "ndash" to "–",
        "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
        "copy" to "©", "reg" to "®", "trade" to "™", "deg" to "°", "plusmn" to "±",
        "frac12" to "½", "times" to "×", "divide" to "÷",
        "agrave" to "à", "aacute" to "á", "acirc" to "â", "auml" to "ä", "aring" to "å",
        "egrave" to "è", "eacute" to "é", "ecirc" to "ê", "euml" to "ë",
        "igrave" to "ì", "iacute" to "í", "iuml" to "ï",
        "ntilde" to "ñ", "ograve" to "ò", "oacute" to "ó", "ocirc" to "ô", "ouml" to "ö",
        "ugrave" to "ù", "uacute" to "ú", "uuml" to "ü", "szlig" to "ß", "ccedil" to "ç",
    )
}
