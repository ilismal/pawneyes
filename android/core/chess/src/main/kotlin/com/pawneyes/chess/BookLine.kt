package com.pawneyes.chess

/**
 * Jugadas escritas como en los libros (#5): notación descriptiva española («P4R»,
 * «C3AR», «T×P», «C(3A)×D», «R1A») o inglesa («P-K4», «N-KB3», «R×P», «N(B3)×Q»; #65), o
 * algebraica («Cf3», «Nf3», «exd5»), mezcladas si hace falta.
 *
 * La descriptiva no nombra casillas sino que da pistas: qué pieza, a qué fila y columna
 * vista desde el bando que juega, o qué captura. Cada jugada se traduce a esas
 * restricciones y se busca la única jugada legal que las cumple; si son varias, es
 * ambigua y no se elige ninguna.
 */
object BookLine {
    sealed interface Result {
        data class Ok(val moves: List<Move>) : Result

        /** `index`: número de jugada (desde 0) en la que se ha parado; `token`: tal como estaba escrita. */
        data class Error(val index: Int, val token: String, val reason: Reason, val moves: List<Move>) : Result
    }

    sealed interface Reason {
        /** No parece una jugada. */
        data object Unknown : Reason

        /** Se entiende, pero no hay ninguna jugada legal así. */
        data object Illegal : Reason

        /** Varias jugadas legales encajan (en notación algebraica, para mostrarlas). */
        data class Ambiguous(val candidates: List<String>) : Reason
    }

    /**
     * Las jugadas de `text` desde `start`; para en la primera que no entienda. `letters`: las de
     * las jugadas que se muestran si una es ambigua; el texto puede venir con cualquiera.
     */
    fun parse(start: Position, text: String, letters: PieceLetters = PieceLetters.SPANISH): Result {
        val moves = mutableListOf<Move>()
        var p = start
        val tokens = tokens(text)
        val written = writtenIn(tokens)
        for ((i, token) in tokens.withIndex()) {
            val found = candidates(p, token, written, letters)
            val move = when {
                found == null -> return Result.Error(i, token, Reason.Unknown, moves)
                found.isEmpty() -> return Result.Error(i, token, Reason.Illegal, moves)
                found.size > 1 -> return Result.Error(i, token,
                    Reason.Ambiguous(found.map { p.toSan(it, letters) }.sorted()), moves)
                else -> found.single()
            }
            moves += move
            p = p.play(move)
        }
        return Result.Ok(moves)
    }

    private val ANNOTATIONS = Regex(
        """(?i)\b(?:a\.?\s?p\.?|al paso|e\.?\s?p\.?|en passant|jaque mate|jaque|(?:(?:dis|dbl|double)\.?\s?)?(?:checkmate|check|ch\.?)|mate)(?=[\s,;]|$)|[!?+#]""",
    )
    private val NUMBER = Regex("""^\d+\.+""")

    /** «B-N5ch», «QxRch», «Q-R7mate»: el jaque pegado a la jugada en los libros ingleses. */
    private val ATTACHED_CHECK = Regex("""(?<=[1-8PRNBQt)])(?:dis\.?|dbl\.?)?(?:ch|mate)\b\.?""")

    /** «P - K4», «N — KB3»: el guion de la descriptiva inglesa con espacios alrededor. */
    private val SPACED_DASH = Regex("""(?<=[KQRBNPt)])\s*[-‐‑–—−]\s*(?=[KQRBN])""")

    /** «Castles», «Castles K», «castles (QR)», «Castles long». */
    private val CASTLES = Regex("""(?i)\bcastles\b(?:\s*\(?(k(?:ing'?s?)?[ -]?side|q(?:ueen'?s?)?[ -]?side|short|long|KR?|QR?)\)?(?![\w(×-]))?""")

    /** Las jugadas de un texto, sin números, puntos suspensivos ni comentarios de jugada. */
    fun tokens(text: String): List<String> {
        val clean = text.replace('…', ' ').replace('’', '\'')
            .replace(CASTLES) { m ->
                when (m.groupValues[1].lowercase().firstOrNull()) {
                    null -> CASTLES_ANY
                    'k', 's' -> "O-O"
                    else -> "O-O-O"
                }
            }
            .replace(ATTACHED_CHECK, "").replace(ANNOTATIONS, " ").replace(SPACED_DASH, "-")
        return clean.split(Regex("""[\s,;|]+"""))
            .map { it.replace(NUMBER, "") }          // «19.C4D» y «19.» → «C4D» y «»
            .filter { it.isNotEmpty() && !Regex("""^\.+$""").matches(it) && !Regex("""^\d+$""").matches(it) }
    }

    /**
     * Las letras con las que está escrito el texto, si alguna lo delata: D, T, C y A solo son
     * piezas en español, y K, Q, B y N, en inglés. La R vale en los dos (rey o torre, *rook*).
     */
    private fun writtenIn(all: List<String>): PieceLetters? {
        val tokens = all.filter { it != CASTLES_ANY }
        val spanish = tokens.any { t -> t.any { it in "DTCA" } }
        val english = tokens.any { t -> t.any { it in "KQBN" } }
        return when {
            spanish == english -> null
            spanish -> PieceLetters.SPANISH
            else -> PieceLetters.ENGLISH
        }
    }

    /**
     * null si no se entiende; si no, las jugadas legales que encajan. `written`: las letras del
     * resto del texto, si se saben, para decidir si «Rf1» es del rey o de la torre; `letters`: las
     * del usuario, por si en descriptiva no se sabe («R×P»).
     */
    fun candidates(
        p: Position,
        token: String,
        written: PieceLetters? = null,
        letters: PieceLetters = PieceLetters.SPANISH,
    ): List<Move>? {
        castling(p, token)?.let { return it }
        // «R×P» o «P×R» valen en las dos descriptivas: manda la del texto y, si no se sabe cuál es,
        // primero la del usuario y, si así no se puede jugar, la otra.
        val english = (written ?: letters) == PieceLetters.ENGLISH
        val first = (if (english) English else Spanish).read(token)?.let { matching(p, it) }
        if (first != null && (first.isNotEmpty() || written != null)) return first
        val second = (if (english) Spanish else English).read(token)?.let { matching(p, it) }
        return second ?: first ?: algebraic(p, token, written)
    }

    // ---------- Enroques ----------

    /** «Castles» a secas: el enroque que se pueda, y ambigua si se pueden los dos. */
    private const val CASTLES_ANY = "Castles"

    private fun castling(p: Position, token: String): List<Move>? {
        val long = when (token.uppercase().replace('0', 'O')) {
            "O-O", "OO" -> false
            "O-O-O", "OOO" -> true
            "CASTLES" -> null
            else -> return null
        }
        return p.legalMoves().filter { m ->
            p[m.from]?.type == PieceType.KING && kotlin.math.abs(Square.file(m.to) - Square.file(m.from)) == 2 &&
                (long == null || (Square.file(m.to) == 2) == long)
        }
    }

    // ---------- Descriptiva ----------

    /**
     * Lo que dice una jugada en descriptiva, sin el idioma. Las columnas son conjuntos (0 = a …
     * 7 = h), porque «A» o «B» valen por las dos del alfil; las filas, 1–8 vistas desde el bando
     * que juega. O bien va a una casilla vacía (`toRank`, `toFiles`), o bien captura (`captured`,
     * o la casilla con `capture`).
     */
    private class Descriptive(
        val type: PieceType,
        val fromFiles: List<Set<Int>>,
        val fromRank: Int?,
        val capture: Boolean,
        val captured: PieceType?,
        val capturedFiles: Set<Int>?,
        val toFiles: Set<Int>?,
        val toRank: Int?,
        val promotion: PieceType?,
    )

    private fun MatchResult.group(name: String): String? = groups[name]?.value?.takeIf { it.isNotEmpty() }

    /** Una de las dos descriptivas: cómo se llaman las piezas y las columnas, y cómo se escribe. */
    private sealed class System(
        /** null si no está escrita así. */
        private val rx: Regex,
        private val pieces: Map<String, PieceType>,
        private val files: Map<String, Set<Int>>,
        private val king: String,
        private val queen: String,
    ) {
        /**
         * Calificativo de una pieza: «TR» o «KR» es la torre del flanco de rey (columnas e–h) y
         * «CD» o «QN» el caballo del de dama (a–d); en un peón, en cambio, nombra su columna
         * («PR» o «KP» = peón de rey, «PAR» o «KBP» = peón del alfil de rey).
         */
        private fun qualifier(type: PieceType, name: String): Set<Int> = when {
            type == PieceType.PAWN -> files.getValue(name)
            name == king -> setOf(4, 5, 6, 7)
            name == queen -> setOf(0, 1, 2, 3)
            else -> files.getValue(name)
        }

        fun read(token: String): Descriptive? {
            val m = rx.matchEntire(token) ?: return null
            val type = pieces.getValue(m.group("piece")!!)
            val captured = m.group("captured")?.let { pieces.getValue(it) }
            return Descriptive(
                type = type,
                fromFiles = listOfNotNull(
                    m.group("side")?.let { qualifier(type, it) },
                    m.group("fromFile")?.let { files.getValue(it) },
                ),
                fromRank = m.group("fromRank")?.toInt(),
                capture = m.group("to") == null,
                captured = captured,
                capturedFiles = captured?.let { c -> m.group("capturedSide")?.let { qualifier(c, it) } },
                toFiles = (m.group("to") ?: m.group("on"))?.let { files.getValue(it) },
                toRank = (m.group("toRank") ?: m.group("onRank"))?.toInt(),
                promotion = m.group("promotion")?.let { pieces.getValue(it) },
            )
        }
    }

    private const val SPANISH_FILES = "TR|TD|CR|CD|AR|AD|R|D|T|C|A"
    private const val ENGLISH_FILES = "KR|QR|KN|QN|KKt|QKt|KB|QB|K|Q|R|N|Kt|B"

    /**
     * Pieza, calificativo, (origen), y destino («4R») o captura («×P», «×PD»), coronación.
     * Calificativos y columnas: R = rey, D = dama, A/C/T = alfil, caballo, torre de
     * cualquier flanco, AR = alfil de rey…
     */
    private object Spanish : System(
        Regex(
            """^(?<piece>[RDTACP])(?<side>$SPANISH_FILES)?(?:\((?<fromRank>[1-8])?(?<fromFile>$SPANISH_FILES)?\))?""" +
                """(?:(?<toRank>[1-8])(?<to>$SPANISH_FILES)|[x×X:](?:(?<captured>[RDTACP])(?<capturedSide>$SPANISH_FILES)?|""" +
                """(?<onRank>[1-8])(?<on>$SPANISH_FILES)))""" +
                """(?:=?\(?(?<promotion>[DTAC])\)?)?$""",
        ),
        mapOf(
            "R" to PieceType.KING, "D" to PieceType.QUEEN, "T" to PieceType.ROOK,
            "A" to PieceType.BISHOP, "C" to PieceType.KNIGHT, "P" to PieceType.PAWN,
        ),
        mapOf(
            "TD" to setOf(0), "CD" to setOf(1), "AD" to setOf(2), "D" to setOf(3),
            "R" to setOf(4), "AR" to setOf(5), "CR" to setOf(6), "TR" to setOf(7),
            "A" to setOf(2, 5), "C" to setOf(1, 6), "T" to setOf(0, 7),
        ),
        king = "R", queen = "D",
    )

    /**
     * Calificativo, pieza, (origen), y destino («-K4», «-QB3») o captura («×P», «×KP», «×P(Q5)»),
     * coronación («=Q», «(Q)», «/Q»). El origen, entre paréntesis o tras una barra: «N(B3)»,
     * «R(1)», «N/3». El caballo es N o, en los más antiguos, Kt.
     */
    private object English : System(
        Regex(
            """^(?<side>$ENGLISH_FILES)?(?<piece>Kt|[KQRBNP])(?:[(/](?<fromFile>$ENGLISH_FILES)?(?<fromRank>[1-8])?\)?)?""" +
                """(?:[-‐‑–—−](?<to>$ENGLISH_FILES)(?<toRank>[1-8])|""" +
                """[x×X:](?<capturedSide>$ENGLISH_FILES)?(?<captured>Kt|[KQRBNP])(?:[(/](?<on>$ENGLISH_FILES)(?<onRank>[1-8])\)?)?)""" +
                """(?:[=/]?\(?(?<promotion>Kt|[QRBN])\)?)?$""",
        ),
        mapOf(
            "K" to PieceType.KING, "Q" to PieceType.QUEEN, "R" to PieceType.ROOK, "B" to PieceType.BISHOP,
            "N" to PieceType.KNIGHT, "Kt" to PieceType.KNIGHT, "P" to PieceType.PAWN,
        ),
        mapOf(
            "QR" to setOf(0), "QN" to setOf(1), "QKt" to setOf(1), "QB" to setOf(2), "Q" to setOf(3),
            "K" to setOf(4), "KB" to setOf(5), "KN" to setOf(6), "KKt" to setOf(6), "KR" to setOf(7),
            "B" to setOf(2, 5), "N" to setOf(1, 6), "Kt" to setOf(1, 6), "R" to setOf(0, 7),
        ),
        king = "K", queen = "Q",
    )

    /** Fila 1–8 contada desde el bando `side` → fila 0–7 del tablero. */
    private fun rank(side: Side, n: Int): Int = if (side == Side.WHITE) n - 1 else 8 - n

    /** Las jugadas legales que cumplen lo que dice `d`. */
    private fun matching(p: Position, d: Descriptive): List<Move> {
        val side = p.sideToMove
        return p.legalMoves().filter { mv ->
            if (p[mv.from]?.type != d.type) return@filter false
            if (d.fromFiles.any { Square.file(mv.from) !in it }) return@filter false
            if (d.fromRank != null && Square.rank(mv.from) != rank(side, d.fromRank)) return@filter false
            // Sin pieza indicada, la coronación es a dama.
            if (mv.promotion != null && mv.promotion != (d.promotion ?: PieceType.QUEEN)) return@filter false
            if (mv.promotion == null && d.promotion != null) return@filter false
            if (d.toFiles != null && Square.file(mv.to) !in d.toFiles) return@filter false
            if (d.toRank != null && Square.rank(mv.to) != rank(side, d.toRank)) return@filter false
            val target = p[mv.to]
            val enPassant = d.type == PieceType.PAWN && mv.to == p.enPassant && Square.file(mv.to) != Square.file(mv.from)
            when {
                !d.capture -> target == null && !enPassant
                d.captured == null -> target != null
                // Al paso, el peón capturado está en la columna de destino.
                else -> d.captured == (target?.type ?: PieceType.PAWN.takeIf { enPassant }) &&
                    (d.capturedFiles == null || Square.file(mv.to) in d.capturedFiles)
            }
        }
    }

    // ---------- Algebraica ----------

    private fun norm(san: String) = san.replace(Regex("""[+#!?=]"""), "").replace('×', 'x').replace(':', 'x')
        .replace('0', 'O')

    private fun algebraic(p: Position, token: String, written: PieceLetters?): List<Move>? {
        val t = norm(token)
        if (t.isEmpty()) return null
        // Escribir la notación de una jugada es caro (mira las demás legales y si da mate): solo la
        // de las que van a una casilla nombrada en el texto (#60). El enroque no nombra ninguna.
        val castling = t.startsWith("O-O")
        val found = p.legalMoves().filter { mv ->
            (castling || Square.name(mv.to) in t) &&
                PieceLetters.entries.any { letters -> norm(p.toSan(mv, letters)) == t }
        }
        if (found.size > 1 && written != null) {
            return found.filter { norm(p.toSan(it, written)) == t }.ifEmpty { found }
        }
        if (found.isNotEmpty()) return found
        // Parece algebraica (acaba en casilla), pero no es legal aquí.
        return if (Regex("""^[RDTACKQBN]?[a-h]?[1-8]?x?[a-h][1-8][RDTACQBN]?$""").matches(t)) emptyList() else null
    }
}
