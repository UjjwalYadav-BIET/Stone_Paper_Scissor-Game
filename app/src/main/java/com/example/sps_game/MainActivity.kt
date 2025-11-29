package com.example.sps_game

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sps_game.ui.theme.SPSGameTheme
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SPSGameTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SPSGameScreen()
                }
            }
        }
    }
}

// ---------- GAME MODEL ----------

private enum class Move(val label: String, val emoji: String) {
    STONE("Stone", "🪨"),
    PAPER("Paper", "📄"),
    SCISSOR("Scissor", "✂️")
}

private enum class RoundResult {
    USER_WIN, COMP_WIN, TIE
}

private enum class Difficulty(val label: String) {
    EASY("Easy"),
    NORMAL("Normal"),
    HARD("Hard")
}

// ---------- MAIN SCREEN COMPOSABLE ----------

@Composable
fun SPSGameScreen() {
    val context = LocalContext.current

    // Vibrator
    val vibrator: Vibrator? = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    // Sound (simple beep using ToneGenerator, no extra files needed)
    val toneGenerator = remember {
        ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    }

    // Game state
    var totalRounds by remember { mutableStateOf(5) }
    var userScore by remember { mutableStateOf(0) }
    var compScore by remember { mutableStateOf(0) }
    var currentRound by remember { mutableStateOf(1) }
    var lastUserMove by remember { mutableStateOf<Move?>(null) }
    var lastCompMove by remember { mutableStateOf<Move?>(null) }
    var lastResultText by remember { mutableStateOf("Tap a move to start the game!") }
    var seriesResult by remember { mutableStateOf("") }
    var isSeriesOver by remember { mutableStateOf(false) }

    // Extra features
    var selectedDifficulty by remember { mutableStateOf(Difficulty.NORMAL) }
    var bestScore by remember { mutableStateOf(0) }
    var resultHighlightKey by remember { mutableStateOf(0) }

    // Animations
    val resultScale by animateFloatAsState(
        targetValue = if (lastUserMove != null || isSeriesOver) 1.08f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "resultScale"
    )

    val leaderColor by animateColorAsState(
        targetValue = when {
            userScore > compScore -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
            compScore > userScore -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 300),
        label = "leaderColor"
    )

    fun vibrateForResult(result: RoundResult) {
        val duration = when (result) {
            RoundResult.USER_WIN -> 80L
            RoundResult.COMP_WIN -> 50L
            RoundResult.TIE -> 30L
        }
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(
                    VibrationEffect.createOneShot(
                        duration,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(duration)
            }
        }
    }

    fun playTone(result: RoundResult) {
        // Different tone for win/lose/tie (simple & lightweight)
        val toneType = when (result) {
            RoundResult.USER_WIN -> ToneGenerator.TONE_PROP_BEEP2
            RoundResult.COMP_WIN -> ToneGenerator.TONE_PROP_NACK
            RoundResult.TIE -> ToneGenerator.TONE_PROP_BEEP
        }
        toneGenerator.startTone(toneType, 150)
    }

    fun resetGame(keepBestScore: Boolean = true) {
        if (keepBestScore && userScore > bestScore) {
            bestScore = userScore
        }
        userScore = 0
        compScore = 0
        currentRound = 1
        lastUserMove = null
        lastCompMove = null
        lastResultText = "Tap a move to start the game!"
        seriesResult = ""
        isSeriesOver = false
        resultHighlightKey++
    }

    fun playRound(userMove: Move) {
        if (isSeriesOver) return

        val compMove = chooseComputerMove(userMove, selectedDifficulty)
        val roundResult = getRoundResult(userMove, compMove)

        // Scoring
        when (roundResult) {
            RoundResult.USER_WIN -> {
                userScore += 2
                lastResultText = "You won this round!"
            }
            RoundResult.COMP_WIN -> {
                compScore += 2
                lastResultText = "Computer won this round."
            }
            RoundResult.TIE -> {
                userScore += 1
                compScore += 1
                lastResultText = "Round tied!"
            }
        }

        lastUserMove = userMove
        lastCompMove = compMove

        // Feedback: sound + vibration
        vibrateForResult(roundResult)
        playTone(roundResult)
        resultHighlightKey++

        if (currentRound >= totalRounds) {
            isSeriesOver = true
            seriesResult = when {
                userScore > compScore -> "You won the series 🎉"
                compScore > userScore -> "Computer won the series 🤖"
                else -> "The series is tied 🤝"
            }

            // Update best score when series finishes
            if (userScore > bestScore) {
                bestScore = userScore
            }
        } else {
            currentRound++
        }
    }

    val roundOptions = listOf(3, 5, 10)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {

        // ---------- HEADER ----------
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Stone • Paper • Scissor",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp
                ),
                modifier = Modifier.padding(top = 16.dp)
            )

            Text(
                text = "Round $currentRound of $totalRounds",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Difficulty + Rounds row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Difficulty",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row {
                        DifficultyChip(
                            label = Difficulty.EASY.label,
                            selected = selectedDifficulty == Difficulty.EASY
                        ) { selectedDifficulty = Difficulty.EASY }

                        Spacer(modifier = Modifier.width(4.dp))

                        DifficultyChip(
                            label = Difficulty.NORMAL.label,
                            selected = selectedDifficulty == Difficulty.NORMAL
                        ) { selectedDifficulty = Difficulty.NORMAL }

                        Spacer(modifier = Modifier.width(4.dp))

                        DifficultyChip(
                            label = Difficulty.HARD.label,
                            selected = selectedDifficulty == Difficulty.HARD
                        ) { selectedDifficulty = Difficulty.HARD }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Best of",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row {
                        roundOptions.forEach { rounds ->
                            ChoiceChip(
                                label = rounds.toString(),
                                selected = (rounds == totalRounds) && !isSeriesOver && currentRound == 1
                            ) {
                                // Only allow changing rounds at start of series
                                if (!isSeriesOver && currentRound == 1) {
                                    totalRounds = rounds
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    }
                }
            }
        }

        // ---------- SCORE + LAST ROUND ----------
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Score Card with leader highlight
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = leaderColor
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Your Score", fontWeight = FontWeight.SemiBold)
                        Text(
                            userScore.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("Computer Score", fontWeight = FontWeight.SemiBold)
                        Text(
                            compScore.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            // Best score card
            Card(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Best Score (Session)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = bestScore.toString(),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Moves summary
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Last Round",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = "You: ${lastUserMove?.emoji ?: "-"}  ${lastUserMove?.label ?: ""}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Computer: ${lastCompMove?.emoji ?: "-"}  ${lastCompMove?.label ?: ""}",
                        style = MaterialTheme.typography.bodyLarge
                    )

                    Text(
                        text = lastResultText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .scale(resultScale)
                    )
                }
            }
        }

        // ---------- BUTTONS + SERIES RESULT ----------
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (!isSeriesOver) "Choose your move" else "Series finished",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SPSPrimaryButton(
                    text = "${Move.STONE.emoji}\nStone",
                    enabled = !isSeriesOver
                ) { playRound(Move.STONE) }

                SPSPrimaryButton(
                    text = "${Move.PAPER.emoji}\nPaper",
                    enabled = !isSeriesOver
                ) { playRound(Move.PAPER) }

                SPSPrimaryButton(
                    text = "${Move.SCISSOR.emoji}\nScissor",
                    enabled = !isSeriesOver
                ) { playRound(Move.SCISSOR) }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { resetGame(keepBestScore = true) },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Reset Series")
                }

                OutlinedButton(
                    onClick = {
                        // Full reset including best score
                        bestScore = 0
                        resetGame(keepBestScore = false)
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Reset All")
                }
            }

            if (seriesResult.isNotEmpty()) {
                Text(
                    text = seriesResult,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                )
            }
        }
    }
}

// ---------- REUSABLE UI ELEMENTS ----------

@Composable
private fun SPSPrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20),
        modifier = Modifier
            .width(110.dp)
            .height(70.dp)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DifficultyChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(end = 4.dp)
    )
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(end = 2.dp)
    )
}

// ---------- GAME LOGIC HELPERS ----------

private fun chooseComputerMove(userMove: Move, difficulty: Difficulty): Move {
    return when (difficulty) {
        Difficulty.NORMAL -> {
            // Pure random
            Move.values()[Random.nextInt(3)]
        }
        Difficulty.EASY -> {
            // 70% chance computer will make a losing move
            val chance = Random.nextInt(100)
            if (chance < 70) {
                // Choose move that loses to user
                when (userMove) {
                    Move.STONE -> Move.SCISSOR   // Stone beats Scissor
                    Move.PAPER -> Move.STONE     // Paper beats Stone
                    Move.SCISSOR -> Move.PAPER   // Scissor beats Paper
                }
            } else {
                Move.values()[Random.nextInt(3)]
            }
        }
        Difficulty.HARD -> {
            // Computer always chooses winning move
            when (userMove) {
                Move.STONE -> Move.PAPER      // Paper beats Stone
                Move.PAPER -> Move.SCISSOR    // Scissor beats Paper
                Move.SCISSOR -> Move.STONE    // Stone beats Scissor
            }
        }
    }
}

private fun getRoundResult(user: Move, comp: Move): RoundResult {
    if (user == comp) return RoundResult.TIE

    return when (user) {
        Move.STONE -> if (comp == Move.SCISSOR) RoundResult.USER_WIN else RoundResult.COMP_WIN
        Move.PAPER -> if (comp == Move.STONE) RoundResult.USER_WIN else RoundResult.COMP_WIN
        Move.SCISSOR -> if (comp == Move.PAPER) RoundResult.USER_WIN else RoundResult.COMP_WIN
    }
}
