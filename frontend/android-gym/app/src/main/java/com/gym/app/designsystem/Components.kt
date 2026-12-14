package com.gym.app.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gym.app.core.api.ApiError
import java.text.NumberFormat
import java.util.Locale

enum class ChipKind(val symbol: String, val foreground: Color, val background: Color) {
    ON_TRACK("✓", GymColors.OnTrackText, GymColors.OnTrackFill),
    ATTENTION("!", GymColors.AttentionText, GymColors.AttentionFill),
    SAFETY("⚠", GymColors.SafetyText, GymColors.SafetyFill),
    INFO("i", GymColors.InfoText, GymColors.InfoFill),
}

/** Status chip. The text always says the status; colour only reinforces it. */
@Composable
fun StatusChip(
    kind: ChipKind,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.background(
            kind.background,
            RoundedCornerShape(percent = FULL_ROUND),
        ).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(kind.symbol, color = kind.foreground, modifier = Modifier.semantics { contentDescription = "" })
        Text(label, color = kind.foreground, fontSize = GymTextSize.Footnote)
    }
}

object RingLabel {
    fun text(
        current: Int,
        target: Int,
        unit: String,
    ): String {
        val format = NumberFormat.getIntegerInstance(Locale.US)
        return "${format.format(current)} of ${format.format(target)} $unit"
    }

    fun progress(
        current: Int,
        target: Int,
    ): Float =
        if (target <= 0) {
            0f
        } else {
            (current.toFloat() / target).coerceIn(
                0f,
                1f,
            )
        }
}

/** A ring is never shown alone: the number sits in the middle and is read by TalkBack. */
@Composable
fun Ring(
    current: Int,
    target: Int,
    unit: String,
    modifier: Modifier = Modifier,
    tint: Color = GymColors.Accent,
) {
    val label = RingLabel.text(current, target, unit)
    val progress = RingLabel.progress(current, target)
    Box(modifier.size(RING_SIZE).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(RING_SIZE)) {
            val stroke = Stroke(width = RING_STROKE.toPx(), cap = StrokeCap.Round)
            val inset = RING_STROKE.toPx() / 2
            val area = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(GymColors.Separator, 0f, FULL_CIRCLE, false, Offset(inset, inset), area, style = stroke)
            drawArc(tint, START_ANGLE, FULL_CIRCLE * progress, false, Offset(inset, inset), area, style = stroke)
        }
        BasicText(label, modifier = Modifier.padding(RING_STROKE + 8.dp))
    }
}

/** Every screen shows loading, empty, error and success (constitution VIII). */
sealed interface ViewState<out T> {
    data object Loading : ViewState<Nothing>

    data object Empty : ViewState<Nothing>

    data class Error(val error: ApiError) : ViewState<Nothing> {
        val message: String get() = error.message
        val requestId: String? get() = (error as? ApiError.Server)?.requestId
    }

    data class Success<T>(val value: T) : ViewState<T>

    companion object {
        /** An empty list means the empty state, not an empty success. */
        fun <T> fromList(items: List<T>): ViewState<List<T>> = if (items.isEmpty()) Empty else Success(items)
    }
}

@Composable
fun <T> ViewStateHost(
    state: ViewState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Nothing here yet.",
    content: @Composable (T) -> Unit,
) {
    when (state) {
        ViewState.Loading ->
            Box(modifier.fillMaxWidth().heightIn(min = MIN_BOX), Alignment.Center) {
                CircularProgressIndicator()
            }
        ViewState.Empty ->
            Box(modifier.fillMaxWidth().heightIn(min = MIN_BOX), Alignment.Center) {
                Text(emptyMessage, color = GymColors.Secondary)
            }
        is ViewState.Error ->
            Column(modifier.fillMaxWidth().heightIn(min = MIN_BOX), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(state.message)
                state.requestId?.let { Text("Request id: $it", fontSize = GymTextSize.Footnote) }
                Button(onClick = onRetry, modifier = Modifier.heightIn(min = MinTouchTarget)) { Text("Retry") }
            }
        is ViewState.Success -> content(state.value)
    }
}

private const val FULL_ROUND = 50
private const val FULL_CIRCLE = 360f
private const val START_ANGLE = -90f
private val RING_SIZE = 140.dp
private val RING_STROKE = 10.dp
private val MIN_BOX = 120.dp
