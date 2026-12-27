package com.pawneyes.app

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.pawneyes.board.LocalPieceLetters
import com.pawneyes.board.LocalBoardStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pawneyes.board.BoardEditor
import com.pawneyes.board.BoardEditorState
import com.pawneyes.board.rememberBoardEditorState
import com.pawneyes.camera.BoardCamera
import com.pawneyes.chess.Line
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Foto recibida con «Compartir», pendiente de escanear. */
    private val shared = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) shared.value = sharedImage(intent)
        setContent { PawneyesApp(shared) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedImage(intent)?.let { shared.value = it }
    }

    private fun sharedImage(intent: Intent): Uri? {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) return null
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return null
        if (fromOtherApp(uri)) return uri
        Toast.makeText(this, R.string.share_rejected, Toast.LENGTH_LONG).show()
        return null
    }

    /**
     * Solo fotos que otra app comparte por su ContentProvider (#33): nada de `file://` ni de
     * los proveedores de la propia app, que darían acceso a sus ficheros internos.
     */
    private fun fromOtherApp(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
        val authority = uri.authority ?: return false
        @Suppress("DEPRECATION")  // la versión con ComponentInfoFlags es de API 33
        return packageManager.resolveContentProvider(authority, 0)?.packageName != packageName
    }
}

/** De dónde llega la foto que se va a escanear. */
private enum class ScanSource { CAMERA, GALLERY, SHARED }

@Composable
private fun PawneyesTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PawneyesApp(shared: MutableState<Uri?>) {
    PawneyesTheme {
        val appContext = LocalContext.current.applicationContext
        val settingsStore = remember { SettingsStore(appContext) }
        val settings by settingsStore.settings.collectAsStateWithLifecycle(AppSettings())
        val settingsScope = rememberCoroutineScope()
        CompositionLocalProvider(
            LocalBoardStyle provides settings.style,
            LocalPieceLetters provides settings.letters,
        ) {
        val vm: ScanViewModel = viewModel()
        val analysisVm: AnalysisViewModel = viewModel()
        val gameVm: GameViewModel = viewModel()
        LaunchedEffect(settings.analysisLines, settings.analysisDepth) {
            analysisVm.setLimits(settings.analysisLines, settings.analysisDepth)
        }
        var playSetup by rememberSaveable { mutableStateOf(false) }
        var history by rememberSaveable { mutableStateOf(false) }
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var bookLine by rememberSaveable { mutableStateOf(false) }
        var labelling by rememberSaveable { mutableStateOf<String?>(null) }  // entrada cuya etiqueta se escribe
        val editor = rememberBoardEditorState()
        var exploration by rememberSaveable(stateSaver = Exploration.Saver) { mutableStateOf(null) }
        // El motor analiza lo que se ve: la posición del editor o la de la línea que se recorre.
        val shown = exploration?.position ?: editor.position
        LaunchedEffect(shown) { analysisVm.onPosition(shown) }
        LifecycleEventEffect(Lifecycle.Event.ON_START) { analysisVm.setForeground(true); gameVm.setForeground(true) }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { analysisVm.setForeground(false); gameVm.setForeground(false) }
        var camera by rememberSaveable { mutableStateOf(false) }
        // Durante una partida el motor es del rival: el análisis se pausa.
        val playing = gameVm.game != null
        LaunchedEffect(camera, vm.state, playing) { analysisVm.setBusy(camera || vm.state is ScanState.Scanning || playing) }
        // Las correcciones del escaneo que se está viendo se guardan en su entrada del historial.
        LaunchedEffect(editor) {
            snapshotFlow { editor.position.toFen() to editor.flipped }.collect { (fen, flipped) -> vm.editorChanged(fen, flipped) }
        }
        val scan = remember(vm, editor) { { uri: Uri -> vm.scan(uri) { editor.showScan(it) } } }
        val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let(scan) }
        // El escaneo se ve en el editor: antes de escanear se deja lo que lo tape (#36). Una
        // partida o un ejercicio no se dejan sin preguntar.
        var leaving by rememberSaveable { mutableStateOf<ScanSource?>(null) }
        var sharedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
        // Lo mismo al abrir una entrada del historial o empezar un repaso: aquí, la entrada elegida.
        var leavingFor by rememberSaveable { mutableStateOf<String?>(null) }
        var leavingToReview by rememberSaveable { mutableStateOf(false) }
        val startScan = { source: ScanSource ->
            leavingFor = null
            if (gameVm.game != null) gameVm.exit()
            if (analysisVm.exercise != null) analysisVm.exitExercise()
            history = false
            settingsOpen = false
            exploration = null
            when (source) {
                ScanSource.CAMERA -> camera = true
                ScanSource.GALLERY -> picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                ScanSource.SHARED -> sharedUri?.let(scan)
            }
            if (source == ScanSource.SHARED) sharedUri = null
        }
        val requestScan = { source: ScanSource ->
            if (gameVm.game != null || analysisVm.exercise != null) leaving = source else startScan(source)
        }
        LaunchedEffect(shared.value) {
            shared.value?.let {
                shared.value = null
                camera = false
                sharedUri = it
                requestScan(ScanSource.SHARED)
            }
        }
        leaving?.let { source ->
            AlertDialog(
                onDismissRequest = { leaving = null; sharedUri = null },
                text = {
                    Text(stringResource(if (gameVm.game != null) R.string.scan_leave_game else R.string.scan_leave_exercise))
                },
                confirmButton = {
                    TextButton(onClick = { leaving = null; startScan(source) }) { Text(stringResource(R.string.scan_leave_yes)) }
                },
                dismissButton = {
                    TextButton(onClick = { leaving = null; sharedUri = null }) { Text(stringResource(R.string.game_cancel)) }
                },
            )
        }
        if (camera) {
            BackHandler { camera = false }
            BoardCamera(
                onCaptured = { photo ->
                    // Si mientras se hacía la foto ha llegado otra compartida, la cámara ya se ha dejado (#55).
                    if (camera) {
                        camera = false
                        vm.scan(photo) { editor.showScan(it) }
                    }
                },
                onClose = { camera = false },
            )
            return@CompositionLocalProvider
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        val idle = vm.state !is ScanState.Scanning
                        TextButton(onClick = { requestScan(ScanSource.CAMERA) }, enabled = idle) {
                            Text(stringResource(R.string.scan_camera))
                        }
                        TextButton(onClick = { requestScan(ScanSource.GALLERY) }, enabled = idle) {
                            Text(stringResource(R.string.scan_gallery))
                        }
                        TrainingMenu(vm, onHistory = { history = true }, onSettings = { settingsOpen = true })
                    },
                )
            },
        ) { padding ->
            val analysis by analysisVm.analysis.collectAsStateWithLifecycle()
            val arrows = if (analysisVm.enabled) analysis.bestArrow(shown) else emptyList()
            // Barra de evaluación (#46) con el análisis activo. Mientras el motor empieza con la
            // posición nueva se queda con el último valor, para que no salte al centro y vuelva.
            val share = analysis?.takeIf { it.position == shown }?.lines?.firstOrNull()?.whiteShare(shown.sideToMove)
            var lastShare by remember { mutableStateOf(0.5f) }
            LaunchedEffect(share) { share?.let { lastShare = it } }
            // Al recorrer la solución en un repaso el ejercicio sigue abierto y el análisis, en pausa (#45).
            val evalBar = (share ?: lastShare).takeIf { analysisVm.enabled && analysisVm.exercise == null }
            val panel: @Composable () -> Unit = {
                if (analysisVm.available && analysisVm.exercise == null) {
                    AnalysisPanel(
                        analysisVm.enabled, analysisVm::toggle, shown, analysis, analysisVm.error,
                        onLineClick = { line -> exploration = Exploration(Line(shown, line.pv), 1) },
                        // El ejercicio se lanza desde el editor, no desde el explorador.
                        onExercise = if (exploration == null) ({
                            val p = editor.position
                            val id = vm.entryFor(p)
                            analysisVm.startExercise(p, id, onRound = id?.let { vm.practiceRecorder(it, p) })
                        }) else null,
                        onPlay = if (exploration == null) ({ playSetup = true }) else null,
                        onBookLine = if (exploration == null) ({ bookLine = true }) else null,
                        exerciseSeen = analysisVm.analysisSeen(shown),
                    )
                }
            }
            val context = LocalContext.current
            val explore = exploration
            val ex = analysisVm.exercise
            val game = gameVm.game
            val scope = rememberCoroutineScope()
            // Repaso (#45): la entrada se abre en el editor, como desde el historial, y se resuelve encima.
            val review = { entry: HistoryEntry ->
                scope.launch {
                    val start = com.pawneyes.chess.Position.fromFen(entry.fen)
                    vm.open(entry)
                    editor.load(start)
                    editor.flipped = entry.flipped
                    exploration = null
                    analysisVm.startExercise(start, entry.id, review = true, onRound = vm.practiceRecorder(entry.id, start))
                    history = false
                }
                Unit
            }
            val open = { entry: HistoryEntry ->
                scope.launch {
                    val start = com.pawneyes.chess.Position.fromFen(entry.fen)
                    if (entry.isGame) {
                        // Una partida guardada (#47) se recorre jugada a jugada desde el final.
                        // No es un escaneo: el editor no guarda cambios en ella.
                        vm.dismiss()
                        editor.load(start)
                        editor.flipped = entry.flipped
                        val line = Line(start, entry.moves)
                        exploration = Exploration(line, line.size)
                    } else {
                        vm.open(entry)
                        editor.load(start)
                        editor.flipped = entry.flipped
                        exploration = null
                    }
                    history = false
                }
                Unit
            }
            val leaveAndGo = { entry: HistoryEntry, toReview: Boolean ->
                if (gameVm.game != null) gameVm.exit()
                if (toReview) review(entry)  // sustituye al ejercicio que hubiera
                else {
                    if (analysisVm.exercise != null) analysisVm.exitExercise()
                    open(entry)
                }
            }
            val requestEntry = { entry: HistoryEntry, toReview: Boolean ->
                if (gameVm.game != null || analysisVm.exercise != null) {
                    leavingFor = entry.id
                    leavingToReview = toReview
                } else leaveAndGo(entry, toReview)
            }
            if (settingsOpen) {
                BackHandler { settingsOpen = false }
                SettingsScreen(
                    settings,
                    onChange = { change -> settingsScope.launch { settingsStore.update(change) } },
                    onBack = { settingsOpen = false },
                    modifier = Modifier.padding(padding),
                )
                return@Scaffold
            }
            if (history) {
                BackHandler { history = false }
                HistoryScreen(
                    vm.historyEntries,
                    thumbnail = vm::thumbnailFile,
                    onOpen = { requestEntry(it, false) },
                    onRename = { entry, label -> vm.rename(entry.id, label) },
                    onDelete = { vm.delete(it.id) },
                    onUndoDelete = vm::restore,
                    onClear = { vm.clearHistory() },
                    onBack = { history = false },
                    onReview = if (analysisVm.available) ({ requestEntry(it, true) }) else null,
                    modifier = Modifier.padding(padding),
                )
                val target = vm.historyEntries.find { it.id == leavingFor }
                if (target != null && (game != null || ex != null)) {
                    AlertDialog(
                        onDismissRequest = { leavingFor = null },
                        text = {
                            Text(stringResource(if (game != null) R.string.history_leave_game else R.string.history_leave_exercise))
                        },
                        confirmButton = {
                            TextButton(onClick = { leavingFor = null; leaveAndGo(target, leavingToReview) }) {
                                Text(stringResource(R.string.history_leave_yes))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { leavingFor = null }) { Text(stringResource(R.string.game_cancel)) }
                        },
                    )
                }
                return@Scaffold
            }
            if (bookLine) {
                BookLineDialog(editor.position, onDismiss = { bookLine = false }, onLoad = { moves ->
                    bookLine = false
                    // Se recorre desde la posición del tablero, empezando antes de la primera jugada.
                    exploration = Exploration(com.pawneyes.chess.Line(editor.position, moves.map { it.uci }), 0)
                })
            }
            if (playSetup) {
                PlaySetupDialog(editor.position, onDismiss = { playSetup = false }, onPlay = { side, rival, clock ->
                    playSetup = false
                    gameVm.start(editor.position, side, rival, clock)
                })
            }
            if (game != null) {
                BackHandler { gameVm.exit() }
                GameScreen(
                    game, gameVm.human, gameVm.opponent, gameVm.thinking, gameVm.error,
                    onMove = gameVm::play,
                    onUndo = gameVm::undo,
                    onRestart = gameVm::restart,
                    onAnalyse = {
                        editor.load(game.position)
                        gameVm.exit()
                    },
                    onExit = gameVm::exit,
                    clock = gameVm.clock,
                    flagged = gameVm.flagged,
                    saved = gameVm.saved,
                    onSave = { label ->
                        scope.launch {
                            val id = vm.saveGame(gameVm.savedId, game.start, game.moves,
                                gameVm.human == com.pawneyes.chess.Side.BLACK, label, settings.style)
                            gameVm.markSaved(id, game.moves.size)
                        }
                    },
                    shareButton = {
                        val last = game.moves.lastOrNull()
                        ShareButton(
                            onPgn = { Sharing.sharePgn(context, game.start, game.moves) },
                            onImage = {
                                Sharing.shareImage(context, game.position, gameVm.human == com.pawneyes.chess.Side.BLACK, emptyList(),
                                    last?.let { setOf(it.from, it.to) } ?: emptySet(), settings.style)
                            },
                        )
                    },
                    modifier = Modifier.padding(padding),
                )
            } else if (ex != null && explore == null) {
                BackHandler { analysisVm.exitExercise() }
                val entry = vm.historyEntries.find { it.id == ex.entryId }
                val pending = if (ex.review) Reviews.due(vm.historyEntries, java.time.LocalDate.now()).filter { it.id != ex.entryId }
                    else emptyList()
                ExerciseScreen(
                    ex,
                    analysisVm.error,
                    onMove = analysisVm::play,
                    onRetry = analysisVm::retryExercise,
                    onSolution = analysisVm::showSolution,
                    onHint = analysisVm::showHint,
                    onExploreSolution = {
                        ex.best?.let { exploration = Exploration(Line(ex.position, it.pv), 1) }
                        // En un repaso se vuelve al ejercicio, para pasar al siguiente.
                        if (!ex.review) analysisVm.exitExercise()
                    },
                    onExit = analysisVm::exitExercise,
                    modifier = Modifier.padding(padding),
                    label = entry?.label.orEmpty(),
                    practice = entry?.currentPractice,
                    remaining = pending.size,
                    onNext = { pending.firstOrNull()?.let(review) },
                )
            } else if (explore != null) {
                BackHandler { exploration = null }
                LineExplorer(
                    explore,
                    flipped = editor.flipped,
                    arrows = arrows,
                    evalBar = evalBar,
                    onStep = { exploration = explore.at(it) },
                    onEdit = {
                        if (ex != null) analysisVm.exitExercise()
                        editor.load(explore.position)
                        exploration = null
                    },
                    onClose = { exploration = null },
                    // Se comparte la línea entera desde la posición de partida.
                    onSharePgn = { Sharing.sharePgn(context, explore.line.start, explore.line.moves) },
                    onShareImage = {
                        val last = explore.line.moves.getOrNull(explore.index - 1)
                        Sharing.shareImage(context, explore.position, editor.flipped, arrows,
                            last?.let { setOf(it.from, it.to) } ?: emptySet(), settings.style)
                    },
                    modifier = Modifier.padding(padding),
                    analysisPanel = panel,
                )
            } else {
                // Con el análisis activo, el PGN lleva también la mejor línea y su evaluación.
                val best = analysis?.takeIf { analysisVm.enabled && it.position == editor.position }?.lines?.firstOrNull()
                val share: @Composable () -> Unit = {
                    val bestLine = best?.let { Line(editor.position, it.pv) }
                    val comment = best?.let {
                        stringResource(R.string.share_engine_comment, it.depth, it.whiteScore(editor.position.sideToMove))
                    }
                    ShareButton(
                        onPgn = { Sharing.sharePgn(context, editor.position, bestLine?.moves.orEmpty(), comment) },
                        onImage = { Sharing.shareImage(context, editor.position, editor.flipped, arrows, style = settings.style) },
                    )
                }
                // Con la tarjeta del escáner a la vista, tocar una casilla dudosa ofrece las opciones del modelo.
                val done = vm.state as? ScanState.Done
                val alternatives = done?.let { d -> { sq: Int -> d.result.alternatives(sq, d.flipped) } }
                BoardEditor(editor, Modifier.padding(padding), arrows = arrows, evalBar = evalBar, belowBoard = panel, shareButton = share,
                    alternativesFor = alternatives) {
                    // La etiqueta del escaneo que se ve, por si se propuso a partir del pie (#37).
                val entryId = when (val s = vm.state) {
                    is ScanState.Done -> s.entryId
                    is ScanState.FromHistory -> s.entry.id
                    else -> null
                }
                val label = vm.labelOf(entryId)
                labelling?.takeIf { it == entryId }?.let { id ->
                    LabelDialog(id, label, onSave = { vm.rename(id, it); labelling = null }, onDismiss = { labelling = null })
                }
                ScanPanel(vm.state, editor.marked.size, onDismiss = vm::dismiss,
                        label = label,
                        proposed = label.isNotEmpty() && entryId != null && vm.proposedLabels[entryId] == label,
                        onEditLabel = { labelling = entryId },
                        onSaveForTraining = { vm.saveForTraining(editor.position.toFen()) },
                        onSelectBoard = { i ->
                            scope.launch {
                                vm.select(i)?.let { (b, fen) ->
                                    // Al elegirlo ya está leído. Las dudosas siguen al giro que tenga ahora ese diagrama.
                                    val r = b.result!!
                                    val turned = b.flipped != (r.context?.flipped == true)
                                    val marks = if (turned) r.doubtful.mapTo(mutableSetOf()) { 63 - it } else r.doubtful
                                    editor.load(com.pawneyes.chess.Position.fromFen(fen), marks)
                                    editor.flipped = b.flipped
                                }
                            }
                        },
                        onToggleFlipped = {
                            // Se gira la posición y la vista: el tablero sigue viéndose como en el libro.
                            editor.flipped = vm.toggleFlipped()
                            editor.load(editor.position.rotated(), editor.marked.mapTo(mutableSetOf()) { 63 - it })
                        })
                }
            }
        }
        }
    }
}

/**
 * Carga la lectura en el editor, con enroques por defecto si caben y el turno si lo
 * dice el texto. Si el diagrama está impreso desde las negras, se ve igual que en el libro.
 */
private fun BoardEditorState.showScan(result: com.pawneyes.vision.ScanResult) {
    val p = result.position.copy(sideToMove = result.context?.side ?: com.pawneyes.chess.Side.WHITE)
    load(p.copy(castling = p.plausibleCastling()), result.doubtful)
    flipped = result.context?.flipped == true
}

@Composable
private fun ScanPanel(
    state: ScanState,
    marked: Int,
    onDismiss: () -> Unit,
    onSaveForTraining: () -> Unit,
    onSelectBoard: (Int) -> Unit,
    onToggleFlipped: () -> Unit,
    label: String,
    proposed: Boolean,
    onEditLabel: () -> Unit,
) {
    when (state) {
        ScanState.Idle -> Unit
        ScanState.Scanning -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Text(stringResource(R.string.scanning))
        }
        is ScanState.Done -> Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    state.result.board.asImageBitmap(),
                    contentDescription = stringResource(R.string.scan_image),
                    modifier = Modifier.size(120.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.titleSmall)
                    ScanLabel(label, proposed, onEditLabel)
                    if (state.boards.size > 1) {
                        Text(pluralStringResource(R.plurals.scan_boards, state.boards.size, state.boards.size, state.index + 1),
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.boards.forEachIndexed { i, b ->
                                val selected = i == state.index
                                Box(contentAlignment = Alignment.Center) {
                                    Image(
                                        b.thumbnail.asImageBitmap(),
                                        contentDescription = stringResource(R.string.scan_board_n, i + 1),
                                        modifier = Modifier.size(44.dp)
                                            .border(if (selected) 3.dp else 1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                            .clickable(enabled = !selected && state.loading == null) { onSelectBoard(i) },
                                    )
                                    // Los demás diagramas se leen al elegirlos (#23).
                                    if (state.loading == i) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                                }
                            }
                        }
                    }
                    Text(
                        if (marked > 0) pluralStringResource(R.plurals.scan_doubtful, marked, marked)
                        else stringResource(R.string.scan_no_doubts),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val ctx = state.result.context
                    ctx?.side?.let { side ->
                        Text(stringResource(R.string.scan_side_read,
                            stringResource(if (side == com.pawneyes.chess.Side.WHITE) R.string.side_white_short else R.string.side_black_short)),
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                    // Solo si se ha deducido que está girado: el usuario puede deshacerlo (y rehacerlo).
                    if (ctx?.flipped == true) {
                        Text(
                            stringResource(when {
                                !state.flipped -> R.string.scan_flip_undone
                                ctx.flippedBy == "coordinates" -> R.string.scan_flipped_coordinates
                                else -> R.string.scan_flipped_pawns
                            }),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = onToggleFlipped) {
                            Text(stringResource(if (state.flipped) R.string.scan_not_flipped else R.string.scan_flip_again))
                        }
                    }
                    Text(stringResource(if (ctx?.side != null) R.string.scan_hint_side_read else R.string.scan_hint),
                        style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.history_saved_hint), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.hide)) }
                        TextButton(onClick = onSaveForTraining, enabled = !state.saved) {
                            Text(stringResource(if (state.saved) R.string.training_saved else R.string.training_save))
                        }
                    }
                    if (!state.saved) {
                        Text(stringResource(R.string.training_hint), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        is ScanState.FromHistory -> Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                state.thumbnail?.let {
                    Image(it.asImageBitmap(), contentDescription = stringResource(R.string.scan_image), modifier = Modifier.size(120.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.history_card_title), style = MaterialTheme.typography.titleSmall)
                    ScanLabel(label, proposed = false, onEditLabel)
                    Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT,
                        java.util.Locale.forLanguageTag("es")).format(java.util.Date(state.entry.createdAt)),
                        style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.history_card_hint), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.hide)) }
                }
            }
        }
        ScanState.NoBoard -> Message(stringResource(R.string.scan_no_board), onDismiss)
        is ScanState.Failed -> Message(stringResource(R.string.scan_failed, state.message), onDismiss)
    }
}

/** La etiqueta del escaneo en su tarjeta, con el botón para escribirla o cambiarla. */
@Composable
private fun ScanLabel(label: String, proposed: Boolean, onEdit: () -> Unit) {
    if (label.isNotBlank()) {
        Text(stringResource(R.string.scan_label, label), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        if (proposed) {
            Text(stringResource(R.string.scan_label_proposed), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    TextButton(onClick = onEdit) {
        Text(stringResource(if (label.isBlank()) R.string.history_label else R.string.scan_label_edit))
    }
}

/** Menú ⋮: historial (abrir, exportar, importar), ajustes y escaneos guardados para entrenar. */
@Composable
private fun TrainingMenu(vm: ScanViewModel, onHistory: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val n = vm.trainingCount
    val res = LocalResources.current
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    // Exportar e importar el historial (#44) con el selector de documentos del sistema: el ZIP va
    // donde elija el usuario y la app no se queda con una copia.
    val exportHistory = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { vm.exportHistory(uri) }
                .onSuccess { toast(res.getString(R.string.history_exported)) }
                .onFailure { toast(res.getString(R.string.history_export_failed)) }
        }
    }
    val importHistory = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { vm.importHistory(uri) }
                .onSuccess { r ->
                    toast(when {
                        r.added == 0 -> res.getQuantityString(R.plurals.history_import_nothing, r.present, r.present)
                        r.present == 0 -> res.getQuantityString(R.plurals.history_imported, r.added, r.added)
                        else -> res.getQuantityString(R.plurals.history_imported, r.added, r.added) + " " +
                            res.getQuantityString(R.plurals.history_import_present, r.present, r.present)
                    })
                }
                .onFailure { toast(res.getString(R.string.history_import_failed)) }
        }
    }
    Box {
        IconButton(onClick = { open = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_open, vm.historyEntries.size)) },
                onClick = { open = false; onHistory() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_export)) },
                enabled = vm.historyEntries.isNotEmpty(),
                onClick = {
                    open = false
                    exportHistory.launch("pawneyes-historial-" +
                        java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date()) + ".zip")
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_import)) },
                onClick = {
                    open = false
                    // Algunos proveedores (Drive, Descargas) no siempre marcan los ZIP como tales.
                    importHistory.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = { open = false; onSettings() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.training_export, n)) },
                enabled = n > 0,
                onClick = {
                    open = false
                    scope.launch { Sharing.shareZip(context, vm.exportTraining()) }
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.training_clear)) },
                enabled = n > 0,
                onClick = { open = false; confirm = true },
            )
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(pluralStringResource(R.plurals.training_clear_confirm, n, n)) },
            confirmButton = {
                TextButton(onClick = { vm.clearTraining(); confirm = false }) { Text(stringResource(R.string.training_clear_yes)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.training_clear_no)) } },
        )
    }
}

@Composable
private fun Message(text: String, onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(text, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.hide)) }
        }
    }
}
