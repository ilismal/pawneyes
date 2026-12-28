package com.pawneyes.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookLineTest {
    private fun san(start: Position, text: String): String {
        val r = BookLine.parse(start, text)
        assertTrue("$text → $r", r is BookLine.Result.Ok)
        return Line(start, (r as BookLine.Result.Ok).moves.map { it.uci }).san().joinToString(" ")
    }

    @Test
    fun ruyLopezInDescriptive() {
        // «C3A» de las negras en la 4: c6 está ocupada por su caballo, así que es f6.
        assertEquals("1. e4 1... e5 2. Cf3 2... Cc6 3. Ab5 3... a6 4. Aa4 4... Cf6 5. O-O 5... Ae7",
            san(Position.START, "1. P4R, P4R 2. C3AR, C3AD 3. A5C, P3TD 4. A4T, C3A 5. O-O, A2R"))
    }

    @Test
    fun queensGambitWithQualifiedKnight() {
        // «CD2D»: el caballo del flanco de dama a la 2 de dama (d7).
        assertEquals("1. d4 1... d5 2. c4 2... e6 3. Cc3 3... Cf6 4. Ag5 4... Ae7 5. e3 5... O-O 6. Cf3 6... Cbd7",
            san(Position.START, "1. P4D, P4D 2. P4AD, P3R 3. C3AD, C3AR 4. A5CR, A2R 5. P3R, O-O 6. C3A, CD2D"))
    }

    @Test
    fun capturesAndRetreats() {
        // Escandinava: «P×P», «D×P» y «D1D» (para las negras, la 1 es su primera fila: d8).
        assertEquals("1. e4 1... d5 2. exd5 2... Dxd5 3. Cc3 3... Dd8",
            san(Position.START, "1.P4R P4D 2.P×P D×P 3.C3AD D1D"))
    }

    @Test
    fun originInParenthesesAndBlackFirst() {
        // Los caballos de c3 y e3 pueden capturar en d5: «C(3A)» es el de la columna del
        // alfil (c3) y «C(3R)», el de la del rey (e3).
        val p = Position.fromFen("4k3/8/8/3p4/8/2N1N3/8/4K3 w - - 0 1")
        assertEquals("1. Ccxd5", san(p, "C(3A)×P"))
        assertEquals("1. Cexd5", san(p, "C(3R)×P!"))
        // La línea puede empezar con las negras («4. ..., C×P»).
        val black = Position.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p3/4P3/2N2N2/PPPP1PPP/R1BQKB1R b KQkq - 4 4")
        assertEquals("4... Cxe4", san(black, "4. ..., C×P"))
    }

    @Test
    fun pawnQualifierAndEnPassant() {
        // Dos peones pueden capturar en d5: «PR×P» es el de la columna de rey.
        val p = Position.fromFen("4k3/8/8/3p4/2P1P3/8/8/4K3 w - - 0 1")
        assertEquals("1. exd5", san(p, "PR×P"))
        assertEquals("1. cxd5", san(p, "PAD×P"))
        val ep = Position.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2")
        assertEquals("2. exd6", san(ep, "P×P a.p."))
    }

    @Test
    fun promotion() {
        val p = Position.fromFen("8/4P1k1/8/8/8/8/8/4K3 w - - 0 1")
        assertEquals("1. e8=D", san(p, "P8R"))
        assertEquals("1. e8=C+", san(p, "P8R=C"))
        assertEquals("1. e8=T", san(p, "P8R(T)"))
    }

    @Test
    fun algebraicAndMixed() {
        assertEquals("1. e4 1... e5 2. Cf3 2... Cc6", san(Position.START, "1. e4 e5 2. Nf3 C3AD"))
    }

    @Test
    fun everyLegalMoveIsFoundByItsNotation() {
        // Con enroques, coronaciones, captura al paso, jaques y piezas que hay que distinguir.
        for (fen in listOf(
            "r3k2r/1P4P1/8/3pP3/2N1N3/8/8/R3K2R w KQkq d6 0 2",
            "R6R/8/8/3Q4/8/8/1k6/R2Q3K w - - 0 1",
            "8/8/8/8/8/6k1/p7/6K1 b - - 0 1",
        )) {
            val p = Position.fromFen(fen)
            for (move in p.legalMoves()) for (letters in PieceLetters.entries) {
                val san = p.toSan(move, letters)
                assertTrue("$fen: $san", move in BookLine.candidates(p, san).orEmpty())
            }
        }
    }

    @Test
    fun ambiguousIllegalAndUnknownStop() {
        // «C×P» no dice cuál de los dos caballos: se para ahí, con lo leído hasta entonces.
        val p = Position.fromFen("4k3/8/8/3p4/8/2N1N3/8/4K3 w - - 0 1")
        val amb = BookLine.parse(p, "1. R2D, R1A 2. C×P")
        assertTrue(amb is BookLine.Result.Error)
        amb as BookLine.Result.Error
        assertEquals(2, amb.index)
        assertEquals(2, amb.moves.size)
        assertEquals(BookLine.Reason.Ambiguous(listOf("Ccxd5", "Cexd5")), amb.reason)

        val illegal = BookLine.parse(Position.START, "1. P5R")
        assertEquals(BookLine.Reason.Illegal, (illegal as BookLine.Result.Error).reason)
        val unknown = BookLine.parse(Position.START, "1. P4R, hola")
        assertEquals(BookLine.Reason.Unknown, (unknown as BookLine.Result.Error).reason)
        assertEquals(1, unknown.index)
    }

    @Test
    fun tokensIgnoreNumbersEllipsisAndComments() {
        assertEquals(listOf("C4D", "C(3A)xD", "R1A"), BookLine.tokens("18. C4D, … 19. C(3A)xD!, R1A | ..."))
        assertEquals(listOf("T1A"), BookLine.tokens("19. ..., T1A"))
    }

    @Test
    fun theRestOfTheTextTellsKingFromRook() {
        // Con el rey en g1 y la torre en e1, «Rf1» puede ser del rey (español) o de la torre (inglés).
        val p = Position.fromFen("6nk/8/8/8/8/8/8/4R1K1 w - - 0 1")
        fun moves(text: String) = (BookLine.parse(p, text) as BookLine.Result.Ok).moves.map { it.uci }
        assertEquals(listOf("e1f1", "g8f6"), moves("1. Rf1 Nf6"))
        assertEquals(listOf("g1f1", "g8f6"), moves("1. Rf1 Cf6"))
        // Sin nada que lo aclare, es ambigua, y se enseña con las letras que se pidan.
        val english = BookLine.parse(p, "1. Rf1", PieceLetters.ENGLISH) as BookLine.Result.Error
        assertEquals(BookLine.Reason.Ambiguous(listOf("Kf1", "Rf1")), english.reason)
        val spanish = BookLine.parse(p, "1. Rf1") as BookLine.Result.Error
        assertEquals(BookLine.Reason.Ambiguous(listOf("Rf1", "Tf1")), spanish.reason)
    }

    @Test
    fun englishAnnotationsAreIgnored() {
        assertEquals(listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7"),
            BookLine.tokens("1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7 checkmate"))
        assertEquals(listOf("Bb5", "exd6"), BookLine.tokens("3. Bb5 ch, 7. exd6 e.p."))
    }

    // ---------- Descriptiva inglesa (#65) ----------

    private fun english(start: Position, text: String): String {
        val r = BookLine.parse(start, text, PieceLetters.ENGLISH)
        assertTrue("$text → $r", r is BookLine.Result.Ok)
        return Line(start, (r as BookLine.Result.Ok).moves.map { it.uci }).san(PieceLetters.ENGLISH).joinToString(" ")
    }

    @Test
    fun ruyLopezInEnglishDescriptive() {
        val moves = "1. e4 1... e5 2. Nf3 2... Nc6 3. Bb5 3... a6 4. Ba4 4... Nf6 5. O-O 5... Be7 6. Re1 6... b5 7. Bb3 7... d6"
        // Los tableros cuentan desde cada bando: «P-K4» de las negras es e5.
        assertEquals(moves, english(Position.START,
            "1. P-K4 P-K4 2. N-KB3 N-QB3 3. B-N5 P-QR3 4. B-R4 N-B3 5. O-O B-K2 6. R-K1 P-QN4 7. B-N3 P-Q3"))
        // Con Kt, sin punto tras el número, con guiones largos o con espacios, y con el enroque en letra.
        assertEquals(moves, english(Position.START,
            "1 P–K4 P–K4 2 Kt–KB3 Kt–QB3 3 B–Kt5 P–QR3 4 B - R4 Kt - B3 5 Castles B — K2 6 R—K1 P—QKt4 7 B-Kt3 P-Q3"))
    }

    @Test
    fun englishCapturesChecksAndQualifiers() {
        // Mate del pastor, con el jaque pegado a la jugada y separado.
        val scholar = "1. e4 1... e5 2. Qh5 2... Nc6 3. Bc4 3... Nf6 4. Qxf7#"
        assertEquals(scholar, english(Position.START, "1 P-K4 P-K4 2 Q-R5 N-QB3 3 B-B4 N-B3?? 4 QxBP mate"))
        assertEquals(scholar, english(Position.START, "1 P-K4, P-K4; 2 Q-R5, N-QB3; 3 B-B4, N-B3??; 4 QxP(B7)mate"))
        assertEquals("1. e4 1... d5 2. exd5 2... Qxd5 3. Nc3 3... Qa5 4. b4 4... Qxb4 5. Rb1 5... Qxc3 6. dxc3",
            english(Position.START, "1.P-K4 P-Q4 2.PxP QxP 3.N-QB3 Q-QR4 4.P-QN4 QxNP 5.R-N1 QxN 6.QPxQ"))
        val rooks = Position.fromFen("4k3/8/8/8/8/8/4K3/R6R w - - 0 1")
        assertEquals("1. Rad1", english(rooks, "QR-Q1"))
        assertEquals("1. Rhd1", english(rooks, "KR-Q1"))
        assertEquals("1. Ra8+", english(rooks, "R-QR8ch."))
        assertEquals("1. Rh8+", english(rooks, "R-KR8 ch"))
        assertEquals("1. Rh8+", english(rooks, "R-KR8 dis. ch."))
    }

    @Test
    fun englishOriginPromotionAndEnPassant() {
        val knights = Position.fromFen("4k3/8/8/3p4/8/2N1N3/8/4K3 w - - 0 1")
        for (t in listOf("N(B3)xP", "N(QB3)xP", "N/B3xP", "QNxP")) assertEquals(t, "1. Ncxd5", english(knights, t))
        assertEquals("1. Nexd5", english(knights, "N(K3)xP"))
        val column = Position.fromFen("4k3/8/8/2N5/8/2N5/8/4K3 w - - 0 1")
        assertEquals("1. N3e4", english(column, "N(3)-K4"))
        assertEquals("1. N5e4", english(column, "N/5-K4"))
        val pawn = Position.fromFen("3r4/4P1k1/8/8/8/8/8/4K3 w - - 0 1")
        assertEquals("1. e8=Q", english(pawn, "P-K8"))
        for (t in listOf("P-K8=N", "P-K8(N)", "P-K8/N", "P-K8=Kt", "P-K8(Kt)ch")) assertEquals(t, "1. e8=N+", english(pawn, t))
        assertEquals("1. exd8=R", english(pawn, "PxR(R)"))
        val ep = Position.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2")
        assertEquals("2. exd6", english(ep, "PxP e.p."))
    }

    @Test
    fun castlesInWords() {
        val both = Position.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        for (t in listOf("Castles K", "Castles (K)", "Castles KR", "castles K-side", "Castles kingside", "Castles short", "O-O", "0-0")) {
            assertEquals(t, "1. O-O", english(both, t))
        }
        for (t in listOf("Castles Q", "Castles QR", "castles queen's side", "Castles long", "O-O-O")) {
            assertEquals(t, "1. O-O-O", english(both, t))
        }
        // Lo que sigue es otra jugada, no el flanco. Y a secas, con los dos enroques, es ambigua.
        assertEquals("1. O-O 1... Rg8+", english(Position.fromFen("r3k2r/8/8/8/8/8/8/4K2R w Kkq - 0 1"), "Castles KR-N1"))
        val any = BookLine.parse(both, "Castles", PieceLetters.ENGLISH) as BookLine.Result.Error
        assertEquals(BookLine.Reason.Ambiguous(listOf("O-O", "O-O-O")), any.reason)
    }

    @Test
    fun kingOrRookDependsOnTheBookLanguage() {
        // «R×P» es del rey en español y de la torre en inglés; aquí pueden los dos.
        val p = Position.fromFen("6nk/8/8/8/8/8/5p2/5RK1 w - - 0 1")
        fun moves(text: String, letters: PieceLetters) = (BookLine.parse(p, text, letters) as BookLine.Result.Ok).moves.map { it.uci }
        for (letters in PieceLetters.entries) {
            assertEquals(listOf("g1f2", "g8f6"), moves("1. RxP C3A", letters))
            assertEquals(listOf("f1f2", "g8f6"), moves("1. RxP N-B3", letters))
        }
        // Sin más pistas, manda el idioma del usuario.
        assertEquals(listOf("g1f2"), moves("RxP", PieceLetters.SPANISH))
        assertEquals(listOf("f1f2"), moves("RxP", PieceLetters.ENGLISH))
        // En un libro en español no se prueba con la torre aunque el rey no pueda.
        val pinned = Position.fromFen("5rnk/8/8/8/8/8/5p2/5RK1 w - - 0 1")
        val error = BookLine.parse(pinned, "1. RxP C3A") as BookLine.Result.Error
        assertEquals(BookLine.Reason.Illegal, error.reason)
    }

    @Test
    fun everyLegalMoveIsFoundByItsDescriptiveNotation() {
        val files = mapOf(
            PieceLetters.SPANISH to listOf("TD", "CD", "AD", "D", "R", "AR", "CR", "TR"),
            PieceLetters.ENGLISH to listOf("QR", "QN", "QB", "Q", "K", "KB", "KN", "KR"),
        )
        val names = mapOf(
            PieceLetters.SPANISH to mapOf(PieceType.KING to "R", PieceType.QUEEN to "D", PieceType.ROOK to "T",
                PieceType.BISHOP to "A", PieceType.KNIGHT to "C", PieceType.PAWN to "P"),
            PieceLetters.ENGLISH to mapOf(PieceType.KING to "K", PieceType.QUEEN to "Q", PieceType.ROOK to "R",
                PieceType.BISHOP to "B", PieceType.KNIGHT to "N", PieceType.PAWN to "P"),
        )
        for (fen in listOf(
            "r3k2r/1P4P1/8/3pP3/2N1N3/8/8/R3K2R w KQkq d6 0 2",
            "r1b1k2r/ppp2ppp/2n2n2/2bqp3/8/2NP1N2/PPP1BPPP/R1BQ1RK1 b kq - 0 7",
            "R6R/8/8/3Q4/8/8/1k6/R2Q3K w - - 0 1",
            "8/8/8/8/8/6k1/p7/6K1 b - - 0 1",
        )) {
            val p = Position.fromFen(fen)
            for (move in p.legalMoves()) for (letters in PieceLetters.entries) {
                val piece = p[move.from]!!.type
                if (piece == PieceType.KING && kotlin.math.abs(Square.file(move.to) - Square.file(move.from)) == 2) continue
                fun rank(square: Int) = if (p.sideToMove == Side.WHITE) Square.rank(square) + 1 else 8 - Square.rank(square)
                fun file(square: Int) = files.getValue(letters)[Square.file(square)]
                val name = names.getValue(letters)
                val captured = p[move.to]?.type ?: PieceType.PAWN.takeIf { piece == PieceType.PAWN && move.to == p.enPassant }
                val text = if (letters == PieceLetters.SPANISH) {
                    name.getValue(piece) + "(${rank(move.from)}${file(move.from)})" +
                        if (captured != null) "x" + name.getValue(captured) else "${rank(move.to)}${file(move.to)}"
                } else {
                    name.getValue(piece) + "(${file(move.from)}${rank(move.from)})" +
                        if (captured != null) "x${name.getValue(captured)}(${file(move.to)}${rank(move.to)})" else "-${file(move.to)}${rank(move.to)}"
                } + (move.promotion?.let { "=" + name.getValue(it) } ?: "")
                val found = BookLine.candidates(p, text, letters)
                assertTrue("$fen: $text → $found", move in found.orEmpty())
                // La inglesa dice también dónde se captura: solo puede ser esa.
                if (letters == PieceLetters.ENGLISH && captured != PieceType.PAWN) assertEquals("$fen: $text", listOf(move), found)
            }
        }
    }
}
