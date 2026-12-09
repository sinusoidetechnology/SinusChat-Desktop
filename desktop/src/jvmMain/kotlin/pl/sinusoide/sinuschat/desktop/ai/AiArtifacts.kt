package pl.sinusoide.sinuschat.desktop.ai

import java.io.File

object AiArtifacts {

    enum class Kind { CODE, HTML, DOCX, XLSX, PPTX }

    data class Artifact(val name: String, val kind: Kind, val source: String)

    data class Parsed(val text: String, val artifact: Artifact?)

    private val SLIDE_LINE = Regex("""(?i)(slajd|slide)\s*\d+\s*[:.-]?\s*(.*)""")
    private val BLOCK = Regex("""```[ \t]*([A-Za-z0-9_+#-]*)[ \t]*\r?\n(.*?)```""", RegexOption.DOT_MATCHES_ALL)

    private val EXTENSIONS = mapOf(
        "kotlin" to "kt", "kt" to "kt", "java" to "java", "python" to "py", "py" to "py",
        "javascript" to "js", "js" to "js", "typescript" to "ts", "ts" to "ts",
        "c" to "c", "cpp" to "cpp", "c++" to "cpp", "csharp" to "cs", "cs" to "cs",
        "php" to "php", "ruby" to "rb", "rb" to "rb", "go" to "go", "rust" to "rs", "rs" to "rs",
        "swift" to "swift", "sql" to "sql", "json" to "json", "xml" to "xml",
        "yaml" to "yaml", "yml" to "yml", "bash" to "sh", "sh" to "sh", "shell" to "sh",
        "css" to "css", "html" to "html", "htm" to "html", "markdown" to "md", "md" to "md"
    )

    private val OFFICE = setOf("pptx", "docx", "xlsx")

    fun streaming(raw: String): Boolean = raw.contains("```")

    fun visiblePart(raw: String): String {
        val cut = raw.indexOf("```")
        return if (cut < 0) raw else raw.substring(0, cut).trimEnd()
    }

    fun parse(answer: String): Parsed {
        val match = BLOCK.find(answer) ?: return Parsed(answer, null)
        val tag = match.groupValues[1].lowercase()
        val body = match.groupValues[2].trimEnd()
        if (body.lines().size < 2 && tag !in OFFICE) return Parsed(answer, null)
        val text = answer.removeRange(match.range).replace(Regex("\n{3,}"), "\n\n").trim()
        val before = answer.substring(0, match.range.first)
        val stamp = System.currentTimeMillis().toString().takeLast(6)
        val artifact = when (tag) {
            "pptx", "powerpoint", "prezentacja", "presentation" ->
                Artifact(nameFrom(before, "pptx") ?: "prezentacja_$stamp.pptx", Kind.PPTX, body)
            "docx", "word", "dokument", "document" ->
                Artifact(nameFrom(before, "docx") ?: "dokument_$stamp.docx", Kind.DOCX, body)
            "xlsx", "excel", "arkusz", "spreadsheet", "csv" ->
                Artifact(nameFrom(before, "xlsx") ?: "arkusz_$stamp.xlsx", Kind.XLSX, body)
            else -> {
                val ext = EXTENSIONS[tag] ?: "txt"
                Artifact(nameFrom(before, ext) ?: "sinia_$stamp.$ext", if (ext == "html") Kind.HTML else Kind.CODE, body)
            }
        }
        return Parsed(text, artifact)
    }

    fun write(artifact: Artifact, out: File) {
        when (artifact.kind) {
            Kind.PPTX -> OfficeFiles.buildPptx(out, slidesFrom(artifact.source))
            Kind.DOCX -> OfficeFiles.buildDocx(out, artifact.source.lines())
            Kind.XLSX -> OfficeFiles.buildXlsx(out, rowsFrom(artifact.source))
            Kind.HTML, Kind.CODE -> out.writeText(artifact.source)
        }
    }

    private fun nameFrom(before: String, ext: String): String? {
        val m = Regex("""([\w-]{1,40}\.$ext)\b""", RegexOption.IGNORE_CASE).findAll(before).lastOrNull()
        return m?.groupValues?.get(1)?.replace(Regex("""[^\w.-]"""), "")
    }

    private fun slidesFrom(body: String): List<OfficeFiles.Slide> {
        val slides = mutableListOf<OfficeFiles.Slide>()
        var title: String? = null
        val bullets = mutableListOf<String>()
        fun flush() {
            title?.let { slides.add(OfficeFiles.Slide(it, bullets.toList())) }
            bullets.clear()
        }
        for (raw in body.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val plainSlide = SLIDE_LINE.matchEntire(line)
            when {
                line.startsWith("#") -> { flush(); title = line.trimStart('#', ' ') }
                plainSlide != null -> { flush(); title = plainSlide.groupValues[2].ifBlank { line } }
                else -> bullets.add(line.trimStart('-', '*', '•', ' '))
            }
        }
        flush()
        return slides.ifEmpty { listOf(OfficeFiles.Slide("Prezentacja", body.lines().filter { it.isNotBlank() })) }
    }

    private fun rowsFrom(body: String): List<List<String>> {
        val lines = body.lines().filter { it.isNotBlank() }
        val sep = when {
            lines.any { it.contains('|') } -> '|'
            lines.any { it.contains('\t') } -> '\t'
            lines.any { it.contains(';') } -> ';'
            else -> ','
        }
        return lines
            .filterNot { it.replace(Regex("""[|\-: ]"""), "").isEmpty() }
            .map { line -> line.trim().trim('|').split(sep).map { it.trim() } }
    }
}
