package com.example.lab_5

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

private const val N = 8                // размер поля N x N
private const val FADE_MS = 1200       // длительность плавного исчезания линии, мс

private val PALETTE = listOf(
    Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFFFDD835),
    Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFF8E24AA),
    Color(0xFF00ACC1), Color(0xFFD81B60), Color(0xFF6D4C41)
)

private typealias Cells = List<Pair<Int, Int>> // (строка, столбец)

/** Фигура: набор клеток со смещениями от левого верхнего угла. */
private class Piece(val cells: Cells, val colorIdx: Int) {
    val rows = cells.maxOf { it.first } + 1
    val cols = cells.maxOf { it.second } + 1
}

private fun normalize(cells: Cells): Cells {
    val minR = cells.minOf { it.first }
    val minC = cells.minOf { it.second }
    return cells.map { (it.first - minR) to (it.second - minC) }
        .sortedWith(compareBy({ it.first }, { it.second }))
}

private fun rotate(cells: Cells): Cells = normalize(cells.map { it.second to -it.first })

/** Все различные повороты (на 0/90/180/270) для каждой базовой формы. */
private fun variants(vararg bases: Cells): List<Cells> {
    val result = mutableListOf<Cells>()
    for (base in bases) {
        var cur = normalize(base)
        repeat(4) {
            if (cur !in result) result.add(cur)
            cur = rotate(cur)
        }
    }
    return result
}

private fun square(side: Int): Cells = List(side * side) { (it / side) to (it % side) }

/** 9 семейств фигур из задания; внутри семейства - все варианты поворота. */
private val FAMILIES: List<List<Cells>> = listOf(
    variants(listOf(0 to 0)),                                              // 1. одиночный блок
    variants(listOf(0 to 0, 0 to 1, 0 to 2)),                              // 2. линейка 1x3 (гор./верт.)
    variants(listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4)),              // 3. полоса 1x5 (гор./верт.)
    variants(listOf(0 to 0, 1 to 0, 1 to 1)),                              // 4. маленький уголок 2x2
    variants(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2)),              // 5. большой угол 3x3
    variants(square(2)),                                                   // 6. квадрат 2x2
    variants(square(3)),                                                   // 7. квадрат 3x3
    variants(listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1)),                      // 8. Т-образная
    variants(                                                              // 9. зигзаг S и Z
        listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1),
        listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2)
    )
)

private fun randomPiece(): Piece {
    val familyIdx = Random.nextInt(FAMILIES.size)
    val family = FAMILIES[familyIdx]
    return Piece(family[Random.nextInt(family.size)], familyIdx)
}

private fun newRound(): List<Piece?> = List(3) { randomPiece() }

private class GameState {
    /** 0 - пусто, иначе индекс цвета + 1 */
    var board by mutableStateOf(List(N * N) { 0 })
    var pieces by mutableStateOf(newRound())
    var score by mutableStateOf(0)
    var gameOver by mutableStateOf(false)

    /** Клетки, которые только что «взорвались» и плавно исчезают (индекс -> цвет).*/
    var fading by mutableStateOf<Map<Int, Int>>(emptyMap())
    var fadeKey by mutableStateOf(0)

    var comboText by mutableStateOf<String?>(null)
    var comboKey by mutableStateOf(0)

    fun reset() {
        board = List(N * N) { 0 }
        pieces = newRound()
        score = 0
        gameOver = false
        fading = emptyMap()
        comboText = null
    }

    fun canPlace(piece: Piece, r: Int, c: Int): Boolean =
        piece.cells.all { (dr, dc) ->
            val rr = r + dr
            val cc = c + dc
            rr in 0 until N && cc in 0 until N && board[rr * N + cc] == 0
        }

    private fun canPlaceAnywhere(piece: Piece): Boolean {
        for (r in 0 until N) for (c in 0 until N) if (canPlace(piece, r, c)) return true
        return false
    }

    /** Ставит фигуру из ячейки [slot] с левым верхним углом в (r, c). */
    fun place(slot: Int, r: Int, c: Int) {
        val piece = pieces[slot] ?: return
        if (!canPlace(piece, r, c)) return

        val b = board.toMutableList()
        piece.cells.forEach { (dr, dc) -> b[(r + dr) * N + (c + dc)] = piece.colorIdx + 1 }
        var gained = piece.cells.size

        // Полные строки и столбцы очищаются одновременно (пересечения считаются один раз)
        val fullRows = (0 until N).filter { row -> (0 until N).all { b[row * N + it] != 0 } }
        val fullCols = (0 until N).filter { col -> (0 until N).all { b[it * N + col] != 0 } }
        val toClear = HashSet<Int>()
        fullRows.forEach { row -> for (cc in 0 until N) toClear.add(row * N + cc) }
        fullCols.forEach { col -> for (rr in 0 until N) toClear.add(rr * N + col) }

        val lines = fullRows.size + fullCols.size
        if (lines > 0) {
            fading = fading + toClear.associateWith { b[it] - 1 }
            toClear.forEach { b[it] = 0 }
            val bonus = 10 * lines * lines // 1 линия = 10, 2 = 40, 3 = 90 ...
            gained += bonus
            fadeKey++
            if (lines > 1) {
                comboText = "Комбо ×$lines! +$bonus"
                comboKey++
            }
        }

        board = b
        score += gained

        val rest = pieces.toMutableList().also { it[slot] = null }
        pieces = if (rest.all { it == null }) newRound() else rest

        // Конец игры: ни одну из оставшихся фигур некуда поставить
        if (pieces.filterNotNull().none { canPlaceAnywhere(it) }) gameOver = true
    }
}

@Suppress("DEPRECATION")
private fun vibrateGameOver(context: Context) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator == null || !vibrator.hasVibrator()) return
    val pattern = longArrayOf(0, 300, 100, 500) // пауза, вибро, пауза, вибро
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    } else {
        vibrator.vibrate(pattern, -1)
    }
}

private fun DrawScope.drawCell(x: Float, y: Float, cell: Float, color: Color, alpha: Float = 1f) {
    val gap = cell * 0.06f
    drawRoundRect(
        color = color,
        topLeft = Offset(x + gap, y + gap),
        size = Size(cell - 2 * gap, cell - 2 * gap),
        cornerRadius = CornerRadius(cell * 0.18f),
        alpha = alpha
    )
}

private fun DrawScope.drawPiece(piece: Piece, left: Float, top: Float, cell: Float, alpha: Float = 1f) {
    piece.cells.forEach { (dr, dc) ->
        drawCell(left + dc * cell, top + dr * cell, cell, PALETTE[piece.colorIdx], alpha)
    }
}

@Composable
fun GameScreen(
    onBackClick: () -> Unit,
    onLog: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val game = remember { GameState() }

    // Позиции в координатах окна (нужны, чтобы связать палец и клетки поля)
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var boardPos by remember { mutableStateOf(Offset.Zero) }
    var boardPx by remember { mutableStateOf(0f) }
    val slotPos = remember { mutableStateListOf(Offset.Zero, Offset.Zero, Offset.Zero) }

    // Состояние перетаскивания
    var dragSlot by remember { mutableStateOf(-1) }
    var dragPointer by remember { mutableStateOf(Offset.Zero) }
    val liftPx = with(LocalDensity.current) { 70.dp.toPx() } // фигура рисуется выше пальца, чтобы палец её не закрывал

    val fadeAlpha = remember { Animatable(0f) }

    BackHandler { onBackClick() }

    // Плавное исчезание «взорвавшихся» клеток
    LaunchedEffect(game.fadeKey) {
        if (game.fadeKey > 0) {
            fadeAlpha.snapTo(1f)
            fadeAlpha.animateTo(0f, tween(FADE_MS))
            game.fading = emptyMap()
        }
    }

    // Надпись комбо исчезает через 1.5 с
    LaunchedEffect(game.comboKey) {
        if (game.comboKey > 0) {
            delay(1500)
            game.comboText = null
        }
    }

    // Вибро-сигнал при проигрыше
    LaunchedEffect(game.gameOver) {
        if (game.gameOver) vibrateGameOver(context)
    }

    /** Клетка поля (строка, столбец), куда встанет фигура из [slot], или null, если ставить нельзя. */
    fun targetCell(slot: Int): Pair<Int, Int>? {
        val piece = game.pieces.getOrNull(slot) ?: return null
        if (boardPx <= 0f) return null
        val cell = boardPx / N
        val left = dragPointer.x - piece.cols * cell / 2f
        val top = dragPointer.y - liftPx - piece.rows * cell / 2f
        val col = ((left - boardPos.x) / cell).roundToInt()
        val row = ((top - boardPos.y) / cell).roundToInt()
        return if (game.canPlace(piece, row, col)) row to col else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootPos = it.positionInWindow() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Игра", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Очки: ${game.score}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }

            // Место под надпись «Комбо», чтобы поле не прыгало
            Box(modifier = Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
                game.comboText?.let {
                    Text(it, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }

            // ---------- Игровое поле ----------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .onGloballyPositioned {
                        boardPos = it.positionInWindow()
                        boardPx = it.size.width.toFloat()
                    }
            ) {
                val preview = if (dragSlot >= 0) targetCell(dragSlot) else null
                val previewPiece = if (dragSlot >= 0) game.pieces.getOrNull(dragSlot) else null

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = size.width / N
                    drawRoundRect(Color(0xFF1B1F3B), cornerRadius = CornerRadius(cell * 0.2f))

                    for (i in 0 until N * N) {
                        val x = (i % N) * cell
                        val y = (i / N) * cell
                        val v = game.board[i]
                        if (v == 0) drawCell(x, y, cell, Color(0xFF2C3260))
                        else drawCell(x, y, cell, PALETTE[v - 1])
                    }

                    // Исчезающие клетки (alpha читается при отрисовке - Canvas перерисовывается сам)
                    val a = fadeAlpha.value
                    game.fading.forEach { (i, colorIdx) ->
                        drawCell((i % N) * cell, (i / N) * cell, cell, PALETTE[colorIdx], a)
                    }

                    // Подсветка места, куда встанет фигура
                    if (preview != null && previewPiece != null) {
                        drawPiece(previewPiece, preview.second * cell, preview.first * cell, cell, 0.45f)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ---------- Три фигуры ----------
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                            .onGloballyPositioned { slotPos[i] = it.positionInWindow() }
                            .pointerInput(i) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (!game.gameOver && game.pieces[i] != null) {
                                            dragSlot = i
                                            dragPointer = slotPos[i] + offset
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (dragSlot == i) dragPointer += dragAmount
                                    },
                                    onDragEnd = {
                                        val slot = dragSlot
                                        val target = if (slot >= 0) targetCell(slot) else null
                                        dragSlot = -1
                                        if (slot >= 0 && target != null) game.place(slot, target.first, target.second)
                                    },
                                    onDragCancel = { dragSlot = -1 }
                                )
                            }
                    ) {
                        val piece = game.pieces[i]
                        if (piece != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cell = minOf(size.width, size.height) / 5f
                                val left = (size.width - piece.cols * cell) / 2f
                                val top = (size.height - piece.rows * cell) / 2f
                                drawPiece(piece, left, top, cell, if (dragSlot == i) 0.3f else 1f)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = { onLog("В меню (из игры)"); onBackClick() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("В меню") }
        }

        // ---------- Перетаскиваемая фигура (поверх всего) ----------
        val dragged = if (dragSlot >= 0) game.pieces.getOrNull(dragSlot) else null
        if (dragged != null && boardPx > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = boardPx / N
                val left = dragPointer.x - rootPos.x - dragged.cols * cell / 2f
                val top = dragPointer.y - rootPos.y - liftPx - dragged.rows * cell / 2f
                drawPiece(dragged, left, top, cell, 0.9f)
            }
        }

        // ---------- Конец игры ----------
        if (game.gameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Игра окончена", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Ваши очки: ${game.score}", fontSize = 20.sp)
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { onLog("Играть снова"); game.reset() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Играть снова") }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onLog("В меню (после игры)"); onBackClick() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("В меню") }
                    }
                }
            }
        }
    }
}
