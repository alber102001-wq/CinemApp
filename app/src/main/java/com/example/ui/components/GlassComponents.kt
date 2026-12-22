package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaGroupBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSeparator
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

/**
 * Apple Liquid Glass tactile press effect: rubber-band spring compression on touch.
 */
fun Modifier.liquidPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.90f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "liquidPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Apple Liquid Glass surface with translucent depth, top specular sheen, and directional rim light.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(999.dp),
    containerColor: Color = CinemaGlass,
    content: @Composable () -> Unit,
) {
    val glassBg = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.04f),
            Color.Black.copy(alpha = 0.08f),
        )
    )
    val specularRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.24f),
        )
    )
    Box(
        modifier = modifier
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.6f), spotColor = Color.Black.copy(alpha = 0.6f))
            .clip(shape)
            .background(containerColor)
            .background(glassBg)
            .border(0.8.dp, specularRim, shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    containerColor: Color = CinemaGlass,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = modifier
            .liquidPress(interactionSource)
            .size(size)
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = CircleShape,
        containerColor = containerColor,
        content = content,
    )
}

/**
 * Morphing container that expands from [origin] on open and collapses smoothly back into [origin] on close.
 */
@Composable
fun LiquidMorphOverlay(
    origin: TransformOrigin,
    onDismiss: () -> Unit,
    content: @Composable (requestClose: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 380f,
            ),
        )
    }

    fun triggerClose() {
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 520f,
                ),
            )
            onDismiss()
        }
    }

    val p = progress.value
    val scale = 0.14f + 0.86f * p
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f * p)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = origin
                    scaleX = scale
                    scaleY = scale
                    alpha = p.coerceIn(0f, 1f)
                },
        ) {
            content(::triggerClose)
        }
    }
}

@Composable
fun GlassGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaGroupBg),
        content = content,
    )
}

@Composable
fun GlassDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(CinemaSeparator),
    )
}

@Composable
fun GlassListRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val mod = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 11.dp)
    Row(
        modifier = mod,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun CinemaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = CinemaGreen,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0x33FFFFFF),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun CinemaPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = when {
        primary -> CinemaAccent
        danger -> CinemaRed.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val fg = when {
        danger -> CinemaRed
        else -> CinemaText
    }
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = bg.copy(alpha = 0.4f),
            disabledContentColor = fg.copy(alpha = 0.4f),
        ),
        modifier = modifier
            .liquidPress(interactionSource, pressedScale = 0.94f)
            .defaultMinSize(minHeight = 46.dp),
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun InteractiveStarInput(
    rating: Float,
    onRatingChange: (Float) -> Unit,
    enabled: Boolean = true,
) {
    var widthPx by remember { mutableIntStateOf(1) }

    fun updateAt(x: Float) {
        if (!enabled || widthPx <= 0) return
        val raw = ceil((x / widthPx.toFloat()) * 10f) / 2f
        onRatingChange(raw.coerceIn(0f, 5f))
    }

    Box(
        modifier = Modifier
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(enabled) {
                detectTapGestures { offset -> updateAt(offset.x) }
            }
            .pointerInput(enabled) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateAt(change.position.x)
                }
            }
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val alpha = if (enabled) 1f else 0.3f
        Text(
            text = "★★★★★",
            fontSize = 36.sp,
            letterSpacing = 4.sp,
            color = Color.White.copy(alpha = 0.22f * alpha),
        )
        Box(
            modifier = Modifier
                .width(((widthPx * (rating / 5f).coerceIn(0f, 1f)) / LocalContext.current.resources.displayMetrics.density).dp)
                .clipToBounds(),
        ) {
            Text(
                text = "★★★★★",
                fontSize = 36.sp,
                letterSpacing = 4.sp,
                color = CinemaGold.copy(alpha = alpha),
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun DatePickerRow(
    label: String,
    isoDate: String?,
    onDateChange: (String?) -> Unit,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val displayText = remember(isoDate) {
        if (isoDate.isNullOrBlank()) {
            "Sin fecha"
        } else {
            runCatching {
                val p = isoDate.split("-")
                val cal = Calendar.getInstance().apply {
                    set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
                }
                SimpleDateFormat("d MMM yyyy", Locale("es", "ES")).format(cal.time)
            }.getOrDefault(isoDate)
        }
    }

    fun openPicker() {
        if (!enabled) return
        val cal = Calendar.getInstance()
        if (!isoDate.isNullOrBlank()) {
            runCatching {
                val p = isoDate.split("-")
                cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
            }
        }
        val dlg = DatePickerDialog(
            context,
            { _, y, m, d ->
                onDateChange(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        )
        dlg.setButton(DatePickerDialog.BUTTON_NEUTRAL, "Quitar fecha") { _, _ ->
            onDateChange(null)
        }
        dlg.show()
    }

    GlassListRow(onClick = if (enabled) ::openPicker else null) {
        Text(
            text = label,
            color = if (enabled) CinemaText else CinemaTextSecondary.copy(alpha = 0.45f),
            fontSize = 16.sp,
        )
        Text(
            text = displayText,
            color = if (enabled) CinemaAccent else CinemaTextSecondary.copy(alpha = 0.45f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
