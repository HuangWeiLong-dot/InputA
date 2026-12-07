package com.inputa.next.feature.imports

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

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

    private enum class Format { Pdf, Epub, Docx, Text, Html }

    data class Extracted(val title: String, val text: String)

    fun extract(context: Context, uri: Uri): Extracted {
        val name = displayName(context, uri) ?: "untitled"
        val format = detectFormat(name, context.contentResolver.getType(uri))
            ?: throw ImportFileException(UNSUPPORTED)
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            when (format) {
                Format.Pdf -> pdfText(context, stream)
                Format.Epub -> epubText(readTextEntries(stream))
                Format.Docx -> docxText(
                    readTextEntries(stream)["word/document.xml"]
                        ?: throw ImportFileException(NO_TEXT),
                )
                Format.Text -> decodeText(stream.readBytes())
                Format.Html -> htmlToText(decodeText(stream.readBytes()))
            }
        } ?: throw ImportFileException(OPEN_FAILED)
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw ImportFileException(NO_TEXT)
        return Extracted(
            title = name.substringBeforeLast('.').ifBlank { name },
            text = trimmed,
        )
    }

    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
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
    private fun readTextEntries(stream: InputStream): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(stream.buffered()).use { zip ->
            while (true) {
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
