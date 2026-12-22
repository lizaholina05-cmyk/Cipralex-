/* ============================================================================================
 *  FILE: LocalChatUi.kt
 *  ПУТЬ: app/src/commonMain/kotlin/app/octocon/app/ui/compose/screens/main/hometabs/LocalChatUi.kt
 *  ЗАМЕНИТЬ ФАЙЛ ЦЕЛИКОМ.
 *
 *  ┌──────────────────────────────────────────────────────────────────────────────────────────┐
 *  │ КАРТА ВЁРСТКИ — ЕДИНСТВЕННОЕ МЕСТО, ГДЕ МЕНЯЕТСЯ ВНЕШНИЙ ВИД ЧАТОВ                        │
 *  ├──────────────────────────────────────────────────────────────────────────────────────────┤
 *  │ Что менять                     │ Где                                                     │
 *  │ Цвета (тёмная/светлая тема)    │ rememberLocalChatColors() + data class LocalChatColors    │
 *  │ Все размеры и отступы          │ object LocalChatDimens (одно поле = один элемент экрана)  │
 *  │ Шрифты                         │ object LocalChatType                                      │
 *  │ Скорость анимаций              │ object LocalChatMotion                                    │
 *  │ Форма пузыря и «хвостик»       │ class LocalChatBubbleShape(outgoing, corner, tail, ...)   │
 *  │ Обои чата (узор, свечение)     │ LocalChatWallpaper + Dimens.wallpaper*                    │
 *  │ Цвет имени альтера             │ localChatAlterColor() + LocalChatColors.namePalette       │
 *  │ Градиент аватара-заглушки      │ localChatGradientBrush() / LocalChatGradientAvatar        │
 *  ├──────────────────────────────────────────────────────────────────────────────────────────┤
 *  │ ЭКРАН «СПИСОК ЧАТОВ»  (LocalChatsScreen.kt, ветка active == null)                         │
 *  │   OctoTopBar → LocalChatTextInput(поиск) → SwipeToDismissBox(строка чата)                 │
 *  │   строка = ChatAvatar(54) + имя/превью + время/Badge; пустой список = LocalChatEmptyState │
 *  │ ЭКРАН «ЧАТ»           (LocalChatsScreen.kt, ветка active != null)                         │
 *  │   OctoTopBar(ChatAvatar 38 + имя + статус) → LocalChatWallpaper                           │
 *  │   → stickyHeader(LocalChatDateDivider) → LocalChatBubble (пузыри, группы, хвосты)         │
 *  │   → нижняя панель: LocalChatContextBar + LocalChatTextInput + LocalChatSendButton         │
 *  │ ОВЕРЛЕИ: ModalBottomSheet (кто пишет / участники / новый чат / действия),                 │
 *  │          AlertDialog (переименовать / удалить), Dialog (просмотр фото)                    │
 *  ├──────────────────────────────────────────────────────────────────────────────────────────┤
 *  │ LocalChatModels.kt и LocalChatStore.kt НЕ МЕНЯЮТСЯ. Все имена функций и параметры сохранены│
 *  └──────────────────────────────────────────────────────────────────────────────────────────┘
 * ============================================================================================ */
package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup

/* ============================================================================================
 * 1. ЦВЕТА. Новые поля имеют значения по умолчанию — старые вызовы конструктора не ломаются.
 * ============================================================================================ */
internal data class LocalChatColors(
    val background: Color,
    val panel: Color,
    val elevated: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val onAccent: Color,
    val divider: Color,
    val input: Color,
    val danger: Color,
    // ↓ расширения дизайна (менять здесь)
    val accentDeep: Color = accent,          // второй стоп градиента кнопок/FAB
    val outgoingBubbleDeep: Color = outgoingBubble, // нижний стоп градиента исходящего пузыря
    val tick: Color = accent,                // галочки «прочитано/сохранено»
    val success: Color = Color(0xFF4CD97B),
    val warning: Color = Color(0xFFF5A623),
    val scrim: Color = Color(0x8C040A10),    // затемнение под листами/диалогами
    val chip: Color = panel,                 // плашки даты/сервисные плашки
    val wallpaperTop: Color = background,
    val wallpaperBottom: Color = background,
    val glowA: Color = accent,
    val glowB: Color = accent,
    val namePalette: List<Color> = listOf(accent) // цвета имён альтеров
)

@Composable
internal fun rememberLocalChatColors(): LocalChatColors {
    val dark = isSystemInDarkTheme()
    return if (dark) {
        LocalChatColors(
            background = Color(0xFF17212B),
            panel = Color(0xFF202B36),
            elevated = Color(0xFF263442),
            incomingBubble = Color(0xFF1E2B38),
            outgoingBubble = Color(0xFF2B5278),
            primaryText = Color(0xFFF5F7F9),
            secondaryText = Color(0xFF9EAFBE),
            accent = Color(0xFF6AB2F2),
            onAccent = Color(0xFF102536),
            divider = Color(0x1FFFFFFF),
            input = Color(0xFF1B2836),
            danger = Color(0xFFFF6B6B),
            accentDeep = Color(0xFF4E9BE0),
            outgoingBubbleDeep = Color(0xFF234A6F),
            tick = Color(0xFF7CC4F8),
            success = Color(0xFF4CD97B),
            warning = Color(0xFFF5A623),
            scrim = Color(0x8C040A10),
            chip = Color(0xE6202B36),
            wallpaperTop = Color(0xFF1C2B3A),
            wallpaperBottom = Color(0xFF101A24),
            glowA = Color(0xFF6AB2F2),
            glowB = Color(0xFF4FD8E8),
            namePalette = listOf(
                Color(0xFF6AB2F2), Color(0xFFF5A623), Color(0xFFF27BA8),
                Color(0xFF5BD68A), Color(0xFFB69CFF), Color(0xFF4FD8E8)
            )
        )
    } else {
        LocalChatColors(
            background = Color(0xFFE7EBF0),
            panel = Color(0xFFFFFFFF),
            elevated = Color(0xFFF1F4F8),
            incomingBubble = Color(0xFFFFFFFF),
            outgoingBubble = Color(0xFFEEFFDE),
            primaryText = Color(0xFF17212B),
            secondaryText = Color(0xFF71808F),
            accent = Color(0xFF3390EC),
            onAccent = Color(0xFFFFFFFF),
            divider = Color(0x14000000),
            input = Color(0xFFF1F4F7),
            danger = Color(0xFFE05252),
            accentDeep = Color(0xFF2277CC),
            outgoingBubbleDeep = Color(0xFFDFF3CC),
            tick = Color(0xFF4FAE4E),
            success = Color(0xFF2F9E52),
            warning = Color(0xFFC77F00),
            scrim = Color(0x6117212B),
            chip = Color(0xE6FFFFFF),
            wallpaperTop = Color(0xFFDFE8F0),
            wallpaperBottom = Color(0xFFE2EBE4),
            glowA = Color(0xFF3390EC),
            glowB = Color(0xFF2F9E52),
            namePalette = listOf(
                Color(0xFF2E7FD4), Color(0xFFC77F00), Color(0xFFD6437E),
                Color(0xFF2F9E52), Color(0xFF7A5CD6), Color(0xFF0E93A6)
            )
        )
    }
}

/* ============================================================================================
 * 2. РАЗМЕРЫ. Меняешь число здесь — меняется вся вёрстка соответствующего элемента.
 * ============================================================================================ */
internal object LocalChatDimens {
    // — верхняя панель
    val topBarAvatar = 38.dp
    // — список чатов
    val listAvatar = 54.dp
    val listRowHPadding = 14.dp
    val listRowVPadding = 10.dp
    val listAvatarGap = 12.dp
    val listDividerInset = 80.dp
    val listBottomPadding = 96.dp
    // — пузыри сообщений
    val bubbleMaxWidth = 320.dp
    val bubbleMediaFraction = .9f
    val bubbleCorner = 18f          // dp, основной радиус
    val bubbleGroupedCorner = 6.dp  // радиус «внутри группы»
    val bubbleTail = 8f             // dp, длина хвостика (0 = без хвостика)
    val bubblePaddingH = 11.dp
    val bubblePaddingV = 7.dp
    val bubbleMediaPadding = 4.dp
    val bubbleRunGap = 10.dp        // отступ между разными отправителями
    val bubbleGroupGap = 2.dp       // отступ внутри группы одного отправителя
    val messageAvatar = 34.dp
    val messageAvatarGap = 6.dp
    val mediaCorner = 14.dp
    val mediaGap = 3.dp
    val mediaMaxHeight = 320.dp
    // — нижняя панель ввода
    val composerCorner = 22.dp
    val composerHPadding = 10.dp
    val composerVPadding = 8.dp
    val composerAvatar = 35.dp
    val composerSend = 44.dp
    val composerAttach = 40.dp
    val thumbSize = 58.dp
    val inputCorner = 21.dp
    val inputMaxLines = 4
    // — поиск
    val searchHeight = 40.dp
    val searchCorner = 20.dp
    // — листы, диалоги, строки
    val sheetCorner = 26.dp
    val sheetMaxHeight = 660.dp
    val dialogCorner = 24.dp
    val rowCorner = 14.dp
    val rowAvatar = 42.dp
    // — прочее
    val fabSize = 56.dp
    val fabCorner = 18.dp
    val chipCorner = 12.dp
    val iconButton = 42.dp
    val iconSize = 21.dp
    // — обои чата
    val wallpaperMotifStep = 92.dp
    val wallpaperMotifAlpha = .055f
}

internal object LocalChatMotion {
    const val fast = 150
    const val normal = 240
    const val slow = 320
    const val debounceMs = 180L
    const val coachMs = 6000L
    const val flashMs = 1200L
}

/* ============================================================================================
 * 3. ТИПОГРАФИКА
 * ============================================================================================ */
internal object LocalChatType {
    val titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
    val titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
    val bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp)
    val bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    val labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    // ↓ новые стили чата
    val bubble = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
    val senderName = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
    val rowTitle = TextStyle(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val meta = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
}

/* ============================================================================================
 * 4. ЦВЕТ АЛЬТЕРА И ГРАДИЕНТ АВАТАРА (детерминированные, без изменений моделей)
 * ============================================================================================ */
internal fun localChatAlterColor(colors: LocalChatColors, alterId: Int): Color {
    val palette = colors.namePalette
    if (palette.isEmpty()) return colors.accent
    val index = ((alterId % palette.size) + palette.size) % palette.size
    return palette[index]
}

internal fun localChatHue(seed: Int): Float {
    val h = ((seed * 47) % 360 + 360) % 360
    return h.toFloat()
}

internal fun localChatGradientBrush(seed: Int): Brush {
    val hue = localChatHue(seed)
    return Brush.linearGradient(
        listOf(
            Color.hsv(hue, .72f, .93f),
            Color.hsv((hue + 32f) % 360f, .80f, .70f)
        )
    )
}

@Composable
internal fun LocalChatGradientAvatar(
    seed: Int,
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    textStyle: TextStyle = LocalChatType.titleMedium
) {
    Box(
        modifier = modifier.clip(shape).background(localChatGradientBrush(seed)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label.trim().firstOrNull()?.uppercase() ?: "Ч",
            style = textStyle,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

/* ============================================================================================
 * 5. БАЗОВЫЕ ПРИМИТИВЫ (сигнатуры сохранены)
 * ============================================================================================ */
@Composable
internal fun LocalChatPanel(
    modifier: Modifier = Modifier,
    color: Color,
    shape: Shape = RoundedCornerShape(20.dp),
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(color),
        content = content
    )
}

@Composable
internal fun LocalChatSwipeRow(
    enabled: Boolean,
    pinned: Boolean,
    colors: LocalChatColors,
    onSwipe: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val swipeLimit = with(density) { 104.dp.toPx() }
    val swipeThreshold = with(density) { 72.dp.toPx() }
    var offset by remember(enabled, pinned) { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(colors.elevated)
    ) {
        Row(
            modifier = Modifier
                .matchParentSize()
                .background(if (pinned) colors.elevated else colors.accent)
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Star,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (pinned) "Открепить" else "Закрепить",
                style = LocalChatType.bodyMedium,
                color = colors.onAccent,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offset }
                .pointerInput(enabled, pinned) {
                    if (enabled) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                offset = (offset + dragAmount).coerceIn(-swipeLimit, 0f)
                            },
                            onDragEnd = {
                                if (offset <= -swipeThreshold) onSwipe()
                                offset = 0f
                            },
                            onDragCancel = { offset = 0f }
                        )
                    }
                },
            content = content
        )
    }
}

@Composable
internal fun LocalChatAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    colors: LocalChatColors,
    leading: (@Composable () -> Unit)? = null
) {
    val targetColor = if (selected) colors.accent.copy(alpha = .16f) else Color.Transparent
    val background by animateColorAsState(targetColor, tween(LocalChatMotion.fast), label = "chatActionBackground")
    val alpha by animateFloatAsState(if (enabled) 1f else .42f, tween(LocalChatMotion.fast), label = "chatActionAlpha")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(LocalChatDimens.rowCorner))
            .background(background)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leading != null) leading()
        Text(
            text = text,
            style = LocalChatType.bodyMedium,
            color = colors.primaryText.copy(alpha = alpha),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
internal fun LocalChatTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    colors: LocalChatColors,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textStyle: TextStyle = TextStyle(
        color = colors.primaryText,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    trailing: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        if (focused) colors.accent.copy(alpha = .55f) else colors.divider,
        tween(LocalChatMotion.fast),
        label = "chatInputBorder"
    )
    val shape = RoundedCornerShape(LocalChatDimens.inputCorner)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.input)
            .border(1.dp, borderColor, shape)
            .padding(start = 14.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, style = LocalChatType.bodyMedium, color = colors.secondaryText)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 22.dp),
                textStyle = textStyle,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                interactionSource = interaction,
                cursorBrush = Brush.verticalGradient(listOf(colors.accent, colors.accent))
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            trailing()
        }
    }
}

@Composable
internal fun LocalChatAvatarRing(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    colors: LocalChatColors,
    content: @Composable BoxScope.() -> Unit
) {
    val borderWidth by animateDpAsState(if (selected) 2.5.dp else 1.dp, label = "avatarRingWidth")
    val borderColor by animateColorAsState(
        if (selected) colors.accent else colors.divider,
        label = "avatarRingColor"
    )
    Box(
        modifier = modifier.border(borderWidth, borderColor, CircleShape).padding(3.dp).clip(CircleShape),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/* ============================================================================================
 * 6. ФОРМА ПУЗЫРЯ. corner — радиус, tail — хвостик (0 = нет), groupedTop — «внутри группы».
 * ============================================================================================ */
internal class LocalChatBubbleShape(
    private val outgoing: Boolean,
    private val corner: Float = LocalChatDimens.bubbleCorner,
    private val tail: Float = LocalChatDimens.bubbleTail,
    private val groupedTop: Boolean = false
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val t = with(density) { if (tail <= 0f) 0.dp.toPx() else tail.dp.toPx() }
            .coerceAtMost(minOf(w / 5f, h / 2f))
        val r = with(density) { corner.dp.toPx() }
            .coerceAtMost(minOf((w - t) / 2.2f, h / 2f))
        val side = if (groupedTop) r / 3f else r
        val path = Path()
        if (outgoing) {
            val right = w - t
            path.moveTo(r, 0f)
            path.lineTo(right - side, 0f)
            path.quadraticTo(right, 0f, right, side)
            if (t > 0f) {
                path.lineTo(right, h - r)
                path.quadraticTo(right, h, w, h)
                path.quadraticTo(right - t * .45f, h - t * .2f, right - r, h)
            } else {
                path.lineTo(right, h - side)
                path.quadraticTo(right, h, right - side, h)
            }
            path.lineTo(r, h)
            path.quadraticTo(0f, h, 0f, h - r)
            path.lineTo(0f, r)
            path.quadraticTo(0f, 0f, r, 0f)
        } else {
            val left = t
            path.moveTo(left + side, 0f)
            path.lineTo(w - r, 0f)
            path.quadraticTo(w, 0f, w, r)
            path.lineTo(w, h - r)
            path.quadraticTo(w, h, w - r, h)
            if (t > 0f) {
                path.lineTo(left + r, h)
                path.quadraticTo(left + t * .45f, h - t * .2f, 0f, h)
                path.quadraticTo(left, h, left, h - r)
            } else {
                path.lineTo(left + side, h)
                path.quadraticTo(left, h, left, h - side)
            }
            path.lineTo(left, side)
            path.quadraticTo(left, 0f, left + side, 0f)
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
internal fun LocalChatBubble(
    outgoing: Boolean,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    grouped: Boolean = false,
    firstInGroup: Boolean = true,
    lastInGroup: Boolean = true,
    hasMedia: Boolean = false,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(outgoing, firstInGroup, lastInGroup) {
        if (lastInGroup) {
            LocalChatBubbleShape(
                outgoing = outgoing,
                corner = LocalChatDimens.bubbleCorner,
                tail = LocalChatDimens.bubbleTail,
                groupedTop = !firstInGroup
            )
        } else {
            val big = LocalChatDimens.bubbleCorner.dp
            val small = LocalChatDimens.bubbleGroupedCorner
            RoundedCornerShape(
                topStart = if (outgoing) big else if (firstInGroup) big else small,
                topEnd = if (outgoing) (if (firstInGroup) big else small) else big,
                bottomStart = if (outgoing) big else small,
                bottomEnd = if (outgoing) small else big
            )
        }
    }
    val borderColor by animateColorAsState(
        if (highlighted) colors.accent else if (outgoing) Color.Transparent else colors.divider,
        tween(LocalChatMotion.normal),
        label = "bubbleBorder"
    )
    val background = if (outgoing) {
        Brush.verticalGradient(listOf(colors.outgoingBubble, colors.outgoingBubbleDeep))
    } else {
        Brush.verticalGradient(listOf(colors.incomingBubble, colors.incomingBubble))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(if (highlighted) 2.dp else .7.dp, borderColor, shape)
            .padding(
                horizontal = if (hasMedia) LocalChatDimens.bubbleMediaPadding else LocalChatDimens.bubblePaddingH,
                vertical = if (hasMedia) LocalChatDimens.bubbleMediaPadding else LocalChatDimens.bubblePaddingV
            ),
        content = content
    )
}

/* ============================================================================================
 * 7. ПЛАШКИ: дата, сервисная строка, непрочитанные
 * ============================================================================================ */
@Composable
internal fun LocalChatDateDivider(
    label: String,
    colors: LocalChatColors,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(colors.chip)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = LocalChatType.labelSmall,
                color = colors.secondaryText,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun LocalChatServiceChip(
    text: String,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.clip(CircleShape).background(colors.chip).padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leading != null) leading()
            Text(text, style = LocalChatType.labelSmall, color = colors.secondaryText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun LocalChatUnreadDivider(
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    label: String = "Непрочитанные сообщения"
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .background(colors.accent.copy(alpha = .14f))
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = LocalChatType.labelMedium, color = colors.accent, fontWeight = FontWeight.SemiBold)
    }
}

/* ============================================================================================
 * 8. ОБОИ ЧАТА: градиент + два свечения + узор «системы» (кольца, искры, месяц, сердце)
 * ============================================================================================ */
@Composable
internal fun LocalChatWallpaper(colors: LocalChatColors, modifier: Modifier = Modifier) {
    Box(
        modifier.background(
            Brush.verticalGradient(listOf(colors.wallpaperTop, colors.background, colors.wallpaperBottom))
        )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val motif = colors.wallpaperMotifColorOrAccent()
            val step = LocalChatDimens.wallpaperMotifStep.toPx()
            val stroke = 1.4.dp.toPx()
            val r = 7.dp.toPx()
            var row = 0
            var y = step / 2f
            while (y < size.height + step) {
                var col = 0
                var x = if (row % 2 == 0) step / 2f else step
                while (x < size.width + step) {
                    when ((row + col) % 4) {
                        0 -> { // три кольца — символ системы
                            drawCircle(motif, r, Offset(x - r * .7f, y - r * .4f), style = Stroke(stroke))
                            drawCircle(motif, r, Offset(x + r * .7f, y - r * .4f), style = Stroke(stroke))
                            drawCircle(motif, r, Offset(x, y + r * .7f), style = Stroke(stroke))
                        }
                        1 -> { // искра
                            val k = r * .3f
                            val p = Path().apply {
                                moveTo(x, y - r)
                                quadraticTo(x + k, y - k, x + r, y)
                                quadraticTo(x + k, y + k, x, y + r)
                                quadraticTo(x - k, y + k, x - r, y)
                                quadraticTo(x - k, y - k, x, y - r)
                                close()
                            }
                            drawPath(p, motif, style = Stroke(stroke))
                        }
                        2 -> { // месяц
                            drawArc(
                                color = motif,
                                startAngle = 55f,
                                sweepAngle = 250f,
                                useCenter = false,
                                topLeft = Offset(x - r, y - r),
                                size = Size(r * 2f, r * 2f),
                                style = Stroke(stroke)
                            )
                        }
                        else -> { // сердце
                            val p = Path().apply {
                                moveTo(x, y + r * .8f)
                                cubicTo(x - r * 1.3f, y - r * .3f, x - r * .3f, y - r * 1.2f, x, y - r * .3f)
                                cubicTo(x + r * .3f, y - r * 1.2f, x + r * 1.3f, y - r * .3f, x, y + r * .8f)
                                close()
                            }
                            drawPath(p, motif, style = Stroke(stroke))
                        }
                    }
                    x += step
                    col++
                }
                y += step
                row++
            }
            drawRect(
                brush = Brush.radialGradient(
                    listOf(colors.glowA.copy(alpha = .12f), Color.Transparent),
                    center = Offset(size.width * .12f, 0f),
                    radius = size.width * 1.1f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    listOf(colors.glowB.copy(alpha = .10f), Color.Transparent),
                    center = Offset(size.width, size.height),
                    radius = size.width * 1.2f
                )
            )
        }
    }
}

private fun LocalChatColors.wallpaperMotifColorOrAccent(): Color =
    accent.copy(alpha = LocalChatDimens.wallpaperMotifAlpha)

/* ============================================================================================
 * 9. ЭЛЕМЕНТЫ ЧАТА: цитата-ответ, контекст-панель, кнопка отправки, кнопка «вниз», подсказка
 * ============================================================================================ */
@Composable
internal fun LocalChatReplyQuote(
    name: String,
    text: String,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.accent.copy(alpha = .10f))
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ) else Modifier
            )
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(2.5.dp).height(30.dp).clip(CircleShape).background(colors.accent))
        Column(Modifier.weight(1f, fill = false)) {
            Text(name, style = LocalChatType.bodySmall, color = colors.accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                text,
                style = LocalChatType.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LocalChatContextBar(
    title: String,
    snippet: String,
    colors: LocalChatColors,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevated)
            .padding(start = 0.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(3.dp).height(38.dp).background(colors.accent))
        Spacer(Modifier.width(9.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(9.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = LocalChatType.bodySmall, color = colors.accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(snippet, style = LocalChatType.bodySmall, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(34.dp)) {
            Text("✕", style = LocalChatType.bodyMedium, color = colors.secondaryText)
        }
    }
}

@Composable
internal fun LocalChatSendButton(
    enabled: Boolean,
    onClick: () -> Unit,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scale by animateFloatAsState(if (enabled) 1f else .9f, tween(LocalChatMotion.fast), label = "sendScale")
    Box(
        modifier = modifier
            .size(LocalChatDimens.composerSend)
            .shadow(if (enabled) 6.dp else 0.dp, CircleShape)
            .clip(CircleShape)
            .background(
                if (enabled) Brush.linearGradient(listOf(colors.accent, colors.accentDeep))
                else Brush.linearGradient(listOf(colors.elevated, colors.elevated))
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(LocalChatDimens.composerSend * scale), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
internal fun LocalChatScrollDownButton(
    visible: Boolean,
    onClick: () -> Unit,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(LocalChatMotion.normal), label = "scrollDownAlpha")
    if (alpha <= .01f) return
    Box(
        modifier = modifier
            .size(42.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(colors.panel)
            .border(1.dp, colors.divider, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(42.dp * alpha), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
internal fun LocalChatCoach(
    text: String,
    colors: LocalChatColors,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .widthIn(max = 260.dp)
            .shadow(8.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 13.dp, vertical = 9.dp)
    ) {
        Text(text, style = LocalChatType.bodySmall, color = colors.onAccent, fontWeight = FontWeight.SemiBold)
    }
}

/* ============================================================================================
 * 10. ЛИСТЫ / ЗАГОЛОВКИ / СЕГМЕНТЫ / ПУСТОЕ СОСТОЯНИЕ
 * ============================================================================================ */
@Composable
internal fun LocalChatSheetHeader(
    title: String,
    subtitle: String?,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = LocalChatType.titleLarge, color = colors.primaryText)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = LocalChatType.labelMedium, color = colors.secondaryText)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
internal fun LocalChatSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    colors: LocalChatColors,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.elevated).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            val bg by animateColorAsState(
                if (active) colors.panel else Color.Transparent,
                tween(LocalChatMotion.fast),
                label = "segmentBg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = LocalChatType.bodySmall,
                    color = if (active) colors.accent else colors.secondaryText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun LocalChatEmptyState(
    title: String,
    text: String,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(colors.chip),
                contentAlignment = Alignment.Center
            ) { icon() }
        }
        Text(title, style = LocalChatType.titleMedium, color = colors.primaryText, textAlign = TextAlign.Center)
        Text(
            text,
            style = LocalChatType.bodyMedium,
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp)
        )
        if (action != null) {
            Spacer(Modifier.height(2.dp))
            action()
        }
    }
}

@Composable
internal fun LocalChatIconButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    colors: LocalChatColors,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(LocalChatDimens.iconButton)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            imageVector = image,
            contentDescription = description,
            modifier = Modifier.size(LocalChatDimens.iconSize),
            alpha = if (enabled) 1f else .4f,
            colorFilter = ColorFilter.tint(colors.secondaryText)
        )
    }
}

@Composable
internal fun LocalChatDialog(
    title: String,
    colors: LocalChatColors,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LocalChatPanel(
            modifier = modifier.fillMaxWidth().widthIn(max = 440.dp),
            color = colors.panel,
            shape = RoundedCornerShape(LocalChatDimens.dialogCorner),
            elevation = 18.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(title, style = LocalChatType.titleLarge, color = colors.primaryText)
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

@Composable
internal fun LocalChatBottomSheet(
    colors: LocalChatColors,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .imePadding()
                    .heightIn(max = LocalChatDimens.sheetMaxHeight)
                    .clip(RoundedCornerShape(topStart = LocalChatDimens.sheetCorner, topEnd = LocalChatDimens.sheetCorner))
                    .background(colors.panel)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.width(36.dp).height(4.dp).clip(CircleShape)
                            .background(colors.secondaryText.copy(alpha = .35f))
                    )
                }
                content()
            }
        }
    }
}

@Composable
internal fun LocalChatPopupMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    colors: LocalChatColors,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    Popup(alignment = Alignment.TopEnd, onDismissRequest = onDismiss) {
        LocalChatPanel(
            modifier = Modifier.padding(top = 8.dp, end = 8.dp).widthIn(min = 210.dp, max = 280.dp),
            color = colors.panel,
            shape = RoundedCornerShape(18.dp),
            elevation = 14.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
        }
    }
}

/* ============================================================================================
 * 11. СЛОВАРЬ ВЫЗОВОВ (сигнатуры сохранены — остальной код проекта не ломается)
 * ============================================================================================ */
@Composable
internal fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.merge(TextStyle(color = color, fontWeight = fontWeight, textAlign = textAlign ?: style.textAlign ?: androidx.compose.ui.text.style.TextAlign.Start)),
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
internal fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.merge(TextStyle(color = color, textAlign = textAlign ?: style.textAlign ?: androidx.compose.ui.text.style.TextAlign.Start)),
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
internal fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified
) {
    Image(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = if (tint == Color.Unspecified) null else ColorFilter.tint(tint)
    )
}

@Composable
internal fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.size(LocalChatDimens.iconButton).clip(CircleShape).clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = rememberLocalChatColors()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (enabled) Brush.linearGradient(listOf(colors.accent, colors.accentDeep))
                else Brush.linearGradient(listOf(colors.secondaryText.copy(alpha = .3f), colors.secondaryText.copy(alpha = .3f)))
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun FilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = rememberLocalChatColors()
    Row(
        modifier = modifier.clip(CircleShape)
            .background(if (enabled) colors.accent else colors.secondaryText.copy(alpha = .35f))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun FloatingActionButton(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    val colors = rememberLocalChatColors()
    val shape = RoundedCornerShape(LocalChatDimens.fabCorner)
    Row(
        modifier = Modifier
            .padding(16.dp)
            .size(LocalChatDimens.fabSize)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.accent, colors.accentDeep)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun Badge(content: @Composable RowScope.() -> Unit) {
    val colors = rememberLocalChatColors()
    Row(
        modifier = Modifier
            .defaultMinSize(minWidth = 21.dp, minHeight = 21.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
internal fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    LocalChatPopupMenu(expanded, onDismissRequest, rememberLocalChatColors(), content)
}

@Composable
internal fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = rememberLocalChatColors()
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) leadingIcon()
        Box(Modifier.weight(1f)) { text() }
    }
}

@Composable
internal fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    LocalChatBottomSheet(rememberLocalChatColors(), onDismissRequest, content = content)
}

@Composable
internal fun AlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val colors = rememberLocalChatColors()
    Dialog(onDismissRequest = onDismissRequest) {
        LocalChatPanel(
            modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
            color = colors.panel,
            shape = RoundedCornerShape(LocalChatDimens.dialogCorner),
            elevation = 18.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                title()
                text()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) dismissButton()
                    confirmButton()
                }
            }
        }
    }
}

@Composable
internal fun ListItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(LocalChatDimens.rowCorner))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        if (leadingContent != null) leadingContent()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            headlineContent()
            if (supportingContent != null) supportingContent()
        }
        if (trailingContent != null) trailingContent()
    }
}

@Composable
internal fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = rememberLocalChatColors()
    val bg by animateColorAsState(
        if (checked) colors.accent else Color.Transparent,
        tween(LocalChatMotion.fast),
        label = "checkboxBg"
    )
    Box(
        modifier = modifier.size(22.dp).clip(RoundedCornerShape(7.dp))
            .border(2.dp, if (checked) colors.accent else colors.secondaryText, RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(
                enabled = onCheckedChange != null,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange?.invoke(!checked) },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Text("✓", style = LocalChatType.bodySmall, color = colors.onAccent, fontWeight = FontWeight.Bold)
        }
    }
}