package com.pawneyes.app

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pawneyes.chess.Position
import com.pawneyes.chess.isLegal
import com.pawneyes.chess.legalMoves
import com.pawneyes.engine.Analysis
import com.pawneyes.chess.Move
import com.pawneyes.engine.EngineLine
import com.pawneyes.engine.Grade
import com.pawneyes.engine.StockfishEngine
import com.pawneyes.engine.Verdict
import com.pawneyes.engine.Verdicts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un ejercicio en curso: posición, mejor jugada (oculta) y veredicto de la del usuario. */
data class Exercise(
    val position: Position,
    val best: EngineLine? = null,
    val played: Move? = null,
    val verdict: Verdict? = null,
    val showSolution: Boolean = false,
    /** Se ha pedido pista (#20): se marca la pieza que se mueve en la mejor jugada. */
    val hint: Boolean = false,
    /** Lo que cuenta para el repaso (#45). */
    val round: Round = Round(),
    /** Su entrada del historial, si viene de un escaneo. */
    val entryId: String? = null,
    /** Forma parte de un repaso: al terminar se pasa al siguiente. */
    val review: Boolean = false,
) {
    val checking: Boolean get() = played != null && verdict == null
}

/**
 * Stockfish analizando la posición del editor mientras el interruptor está
 * activo y la app en primer plano. El motor se arranca la primera vez. También
 * lleva el modo ejercicio, que usa el mismo motor con el análisis normal en pausa.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AnalysisViewModel(app: Application) : AndroidViewModel(app) {
    val available = StockfishEngine.isAvailable(app)

    var enabled by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val engine = MutableStateFlow<StockfishEngine?>(null)
    private val position = MutableStateFlow<Position?>(null)
    private val active = MutableStateFlow(false)  // interruptor, primer plano y sin escanear
    /** Líneas y profundidad del análisis, de los ajustes (#24); no afectan al ejercicio. */
    private val limits = MutableStateFlow(3 to StockfishEngine.DEFAULT_DEPTH)
    private var foreground = true
    private var busy = false

    var exercise by mutableStateOf<Exercise?>(null)
        private set
    private var exerciseJob: Job? = null
    private var checkJob: Job? = null
    private var onRound: ((Round) -> Unit)? = null
    private var bestReady = CompletableDeferred<EngineLine>()

    val analysis: StateFlow<Analysis?> = engine
        .flatMapLatest { it?.analysis ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Posiciones cuyo análisis ya se ha visto en esta sesión (#19): no tiene sentido resolverlas como ejercicio. */
    private var seen by mutableStateOf(emptySet<String>())

    fun analysisSeen(p: Position): Boolean = p.key() in seen

    init {
        viewModelScope.launch {
            // Solo cuenta lo que se muestra: con el análisis encendido y fuera del ejercicio
            // (que usa el mismo motor para preparar la solución sin enseñarla).
            analysis.collect { a ->
                if (a != null && a.lines.isNotEmpty() && enabled && exercise == null) seen = seen + a.position.key()
            }
        }
        viewModelScope.launch {
            // Un margen corto: al editar no se relanza la búsqueda en cada toque.
            combine(position, active, limits) { p, on, l -> p.takeIf { on }?.let { it to l } }
                .debounce(250)
                .collectLatest { req ->
                    val p = req?.first
                    val (lines, depth) = req?.second ?: limits.value
                    try {
                        // Sin jugadas legales (mate o ahogado) no hay nada que analizar:
                        // el panel muestra el resultado sin el motor.
                        if (p == null || !p.isLegal() || p.legalMoves().isEmpty()) engine.value?.stop()
                        else ensureEngine().analyze(p, lines = lines, depth = depth)
                    } catch (e: Exception) {
                        Log.e("Pawneyes", "error del motor", e)
                        error = getApplication<Application>().errorText(e)
                    }
                }
        }
    }

    private suspend fun ensureEngine(): StockfishEngine =
        engine.value ?: EngineHolder.get(getApplication()).also { engine.value = it }

    fun setLimits(lines: Int, depth: Int) {
        limits.value = lines to depth
    }

    fun toggle(on: Boolean) {
        enabled = on
        error = null
        update()
    }

    fun setForeground(visible: Boolean) {
        foreground = visible
        update()
    }

    /** Mientras se escanea o está abierta la cámara, el motor no compite por la CPU. */
    fun setBusy(scanning: Boolean) {
        busy = scanning
        update()
    }

    private fun update() {
        active.value = enabled && foreground && !busy && exercise == null
    }

    // --- Modo ejercicio ---------------------------------------------------------

    /**
     * Empieza un ejercicio: el motor busca en silencio la mejor jugada. `onRound` recibe cómo va
     * tras cada jugada comprobada y al ver la solución, hasta que se resuelve o se abandona (#45).
     */
    fun startExercise(p: Position, entryId: String? = null, review: Boolean = false, onRound: ((Round) -> Unit)? = null) {
        exerciseJob?.cancel()
        checkJob?.cancel()  // la jugada del ejercicio anterior, si aún se estaba comprobando
        this.onRound = onRound
        exercise = Exercise(p, entryId = entryId, review = review)
        error = null
        update()
        val ready = CompletableDeferred<EngineLine>().also { bestReady = it }
        exerciseJob = viewModelScope.launch {
            try {
                val e = ensureEngine()
                // El ejercicio solo mira la mejor jugada: una línea basta y llega antes.
                e.analyze(p, lines = 1, depth = StockfishEngine.DEFAULT_DEPTH)
                val a = e.analysis.filterNotNull().first {
                    it.position == p && it.only.isEmpty() && it.lines.isNotEmpty() && (it.done || it.depth >= EXERCISE_DEPTH)
                }
                e.stop()  // con esto basta: no seguir gastando batería
                ready.complete(a.lines.first())
                exercise = exercise?.copy(best = a.lines.first())
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("Pawneyes", "error en el ejercicio", e)
                error = getApplication<Application>().errorText(e)
            }
        }
    }

    /** El usuario juega `move`: se compara con la mejor jugada del motor. */
    fun play(move: Move) {
        val ex = exercise ?: return
        if (ex.played != null) return
        exercise = ex.copy(played = move)
        checkJob = viewModelScope.launch {
            try {
                val best = bestReady.await()
                val verdict = if (best.pv.firstOrNull() == move.uci) {
                    Verdicts.judge(best, null)
                } else {
                    // La jugada del usuario, evaluada a la misma profundidad que la mejor. Con tope: un
                    // mate corto llega a la 40 al instante, y la otra jugada tardaría minutos.
                    val enough = minOf(best.depth, EXERCISE_DEPTH)
                    val e = ensureEngine()
                    e.analyze(ex.position, only = listOf(move), lines = 1, depth = StockfishEngine.DEFAULT_DEPTH)
                    val a = e.analysis.filterNotNull().first {
                        it.position == ex.position && it.only == listOf(move) && it.lines.isNotEmpty() &&
                            (it.done || it.depth >= enough)
                    }
                    e.stop()
                    Verdicts.judge(best, a.lines.first())
                }
                exercise?.takeIf { it.played == move }?.let { now ->
                    val good = verdict.grade == Grade.BEST || verdict.grade == Grade.GOOD
                    val round = now.round.played(good, now.hint)
                    // Si la solución se pidió mientras se comprobaba, manda la jugada ya hecha.
                    exercise = now.copy(verdict = verdict)
                    advance(if (now.showSolution) round.solutionShown() else round)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("Pawneyes", "error al comprobar la jugada", e)
                error = getApplication<Application>().errorText(e)
            }
        }
    }

    private fun advance(round: Round) {
        val ex = exercise ?: return
        if (round == ex.round) return
        exercise = ex.copy(round = round)
        onRound?.invoke(round)
    }

    fun retryExercise() {
        exercise = exercise?.copy(played = null, verdict = null, showSolution = false)
    }

    /** La pista se queda aunque se reintente: ya se ha visto. */
    fun showHint() {
        exercise = exercise?.takeIf { it.best != null }?.copy(hint = true)
    }

    fun showSolution() {
        val ex = exercise ?: return
        exercise = ex.copy(showSolution = true)
        if (!ex.checking) advance(ex.round.solutionShown())
    }

    fun exitExercise() {
        exerciseJob?.cancel()
        checkJob?.cancel()
        onRound = null
        exercise = null
        viewModelScope.launch { runCatching { engine.value?.stop() } }
        update()
    }

    fun onPosition(p: Position) {
        position.value = p
    }

    companion object {
        /** Profundidad a la que se da por buena la jugada del motor en un ejercicio. */
        const val EXERCISE_DEPTH = 18
    }

    override fun onCleared() {
        EngineHolder.close()
    }
}
