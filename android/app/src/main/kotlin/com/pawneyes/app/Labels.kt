package com.pawneyes.app

/** Etiquetas del historial propuestas a partir del pie del diagrama (#37). */
object Labels {
    /** Lo que identifica la posición dentro del libro al final de una etiqueta: «, diagrama 49», « pág. 37», « 12», «, page 37». */
    private val TRAILING_NUMBER = Regex(
        """[\s,.;:·-]*(?:(?<!\p{L})(?:""" +
            """diagrama|diag\.?|n[uú]m\.?|n\.?\s*[º°o]\.?|p[aá]g\.?|p\.|ejercicio|ej\.?|problema|posici[oó]n|""" +
            """diagram|page|pp\.|exercise|ex\.?|problem|position|fig\.?""" +
            """)\s*)*\d+\s*$""",
        RegexOption.IGNORE_CASE,
    )

    /** El libro de una etiqueta: «Kubbel, diagrama 48» → «Kubbel»; «Capablanca, pág. 37» → «Capablanca». */
    fun book(label: String): String = label.replace(TRAILING_NUMBER, "").trim().trimEnd(',', ';', ':', '-', '·').trim()

    /** La etiqueta escrita más reciente de un escaneo (las partidas tienen las suyas, que no son de un libro). */
    fun lastUsed(entries: List<HistoryEntry>): String? =
        entries.filter { !it.isGame && it.label.isNotBlank() }.maxByOrNull { it.createdAt }?.label
}
