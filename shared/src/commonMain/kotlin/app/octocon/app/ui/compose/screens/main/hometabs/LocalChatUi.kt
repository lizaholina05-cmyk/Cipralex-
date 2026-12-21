package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme

/**
 * Visual primitives for the device-local chat UI.
 *
 * These components intentionally use Compose Foundation/UI only. They do not own
 * chat state, persistence, validation, or message actions.
 */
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
  val danger: Color
)

@Composable
internal fun rememberLocalChatColors(): LocalChatColors {
  val dark = isSystemInDarkTheme()
  return if (dark) {
    LocalChatColors(
      background = Color(0xFF17212B),
      panel = Color(0xFF202B36),
      elevated = Color(0xFF263442),
      incomingBubble = Color(0xFF202B36),
      outgoingBubble = Color(0xFF2B5278),
      primaryText = Color(0xFFF5F7F9),
      secondaryText = Color(0xFF9EAFBE),
      accent = Color(0xFF6AB2F2),
      onAccent = Color(0xFF102536),
      divider = Color(0x1FFFFFFF),
      input = Color(0xFF202B36),
      danger = Color(0xFFFF6B6B)
    )
  } else {
    LocalChatColors(
      background = Color(0xFFE7EBF0),
      panel = Color(0xFFFFFFFF),
      elevated = Color(0xFFF5F7FA),
      incomingBubble = Color(0xFFFFFFFF),
      outgoingBubble = Color(0xFFEEFFDE),
      primaryText = Color(0xFF17212B),
      secondaryText = Color(0xFF71808F),
      accent = Color(0xFF3390EC),
      onAccent = Color(0xFFFFFFFF),
      divider = Color(0x14000000),
      input = Color(0xFFFFFFFF),
      danger = Color(0xFFE05252)
    )
  }
}

@Composable
internal fun LocalChatPanel(
  modifier: Modifier = Modifier,
  color: Color,
  shape: Shape = RoundedCornerShape(20.dp),
  elevation: androidx.compose.ui.unit.Dp = 0.dp,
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
  val background by animateColorAsState(targetColor, label = "chatActionBackground")
  val alpha by animateFloatAsState(if (enabled) 1f else .42f, label = "chatActionAlpha")
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(background)
      .clickable(
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
      )
      .padding(horizontal = 14.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    if (leading != null) leading()
    BasicText(
      text = text,
      style = TextStyle(
        color = colors.primaryText.copy(alpha = alpha),
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
      )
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
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(colors.input)
      .border(1.dp, colors.divider, RoundedCornerShape(24.dp))
      .padding(start = 16.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      if (value.isEmpty()) {
        BasicText(
          placeholder,
          style = TextStyle(color = colors.secondaryText, fontSize = 14.sp)
        )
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
        cursorBrush = Brush.verticalGradient(listOf(colors.accent, colors.accent))
      )
    }
    if (trailing != null) {
      Spacer(Modifier.width(6.dp))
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
    modifier = modifier
      .border(borderWidth, borderColor, CircleShape)
      .padding(3.dp)
      .clip(CircleShape),
    contentAlignment = Alignment.Center,
    content = content
  )
}

internal class LocalChatBubbleShape(
  private val outgoing: Boolean,
  private val corner: Float = 18f,
  private val tail: Float = 7f
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density
  ): Outline {
    val r = with(density) { corner.dp.toPx() }.coerceAtMost(size.height / 2f)
    val t = with(density) { tail.dp.toPx() }.coerceAtMost(size.width / 5f)
    val path = Path()
    if (outgoing) {
      path.moveTo(r, 0f)
      path.lineTo(size.width - r, 0f)
      path.quadraticTo(size.width, 0f, size.width, r)
      path.lineTo(size.width, size.height - r - t)
      path.quadraticTo(size.width, size.height - t, size.width - r, size.height - t)
      path.lineTo(r + t, size.height - t)
      path.quadraticTo(0f, size.height - t, 0f, size.height - r - t)
      path.lineTo(0f, r)
      path.quadraticTo(0f, 0f, r, 0f)
      path.lineTo(size.width - t, size.height - t)
      path.quadraticTo(size.width - t / 2f, size.height, size.width, size.height)
      path.quadraticTo(size.width - t / 3f, size.height - t / 3f, size.width - t, size.height - t)
    } else {
      path.moveTo(r, 0f)
      path.lineTo(size.width - r, 0f)
      path.quadraticTo(size.width, 0f, size.width, r)
      path.lineTo(size.width, size.height - r - t)
      path.quadraticTo(size.width, size.height - t, size.width - r, size.height - t)
      path.lineTo(t + r, size.height - t)
      path.quadraticTo(t, size.height - t, t, size.height - r - t)
      path.lineTo(t, r)
      path.quadraticTo(t, 0f, r + t, 0f)
      path.lineTo(t, size.height - t)
      path.quadraticTo(t / 2f, size.height, 0f, size.height)
      path.quadraticTo(t / 3f, size.height - t / 3f, t, size.height - t)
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
  content: @Composable BoxScope.() -> Unit
) {
  val shape = remember(outgoing) { LocalChatBubbleShape(outgoing) }
  val color = if (outgoing) colors.outgoingBubble else colors.incomingBubble
  Box(
    modifier = modifier
      .clip(shape)
      .background(color)
      .padding(
        start = if (outgoing) 11.dp else 14.dp,
        end = if (outgoing) 14.dp else 11.dp,
        top = 8.dp,
        bottom = if (grouped) 6.dp else 8.dp
      ),
    content = content
  )
}

@Composable
internal fun LocalChatDateDivider(
  label: String,
  colors: LocalChatColors,
  modifier: Modifier = Modifier
) {
  Box(modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
    Row(
      modifier = Modifier
        .clip(CircleShape)
        .background(colors.panel.copy(alpha = .88f))
        .padding(horizontal = 12.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      BasicText(
        label,
        style = TextStyle(
          color = colors.secondaryText,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center
        )
      )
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
      .size(42.dp)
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
      modifier = Modifier.size(21.dp),
      alpha = if (enabled) 1f else .4f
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
      shape = RoundedCornerShape(24.dp),
      elevation = 18.dp
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        BasicText(
          title,
          style = TextStyle(
            color = colors.primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold
          )
        )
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
      modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = .42f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        ),
      contentAlignment = Alignment.BottomCenter
    ) {
      Column(
        modifier = modifier.fillMaxWidth().heightIn(max = 680.dp)
          .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
          .background(colors.panel)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {}
          )
          .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
      )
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
  Popup(
    alignment = Alignment.TopEnd,
    onDismissRequest = onDismiss
  ) {
    LocalChatPanel(
      modifier = Modifier.padding(top = 8.dp, end = 8.dp).widthIn(min = 190.dp, max = 280.dp),
      color = colors.panel,
      shape = RoundedCornerShape(18.dp),
      elevation = 14.dp
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
      )
    }
  }
}


/* Same call-site vocabulary as the previous screen, backed only by Foundation/UI. */
@Composable
internal fun Text(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  style: TextStyle = TextStyle.Default,
  fontWeight: FontWeight? = null,
  maxLines: Int = Int.MAX_VALUE,
  overflow: TextOverflow = TextOverflow.Clip
) {
  val overrides = TextStyle(
    color = color,
    fontWeight = fontWeight
  )
  BasicText(
    text = text,
    modifier = modifier,
    style = style.merge(overrides),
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
  overflow: TextOverflow = TextOverflow.Clip
) {
  BasicText(
    text = text,
    modifier = modifier,
    style = style.merge(TextStyle(color = color)),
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
    modifier = modifier.size(42.dp).clip(CircleShape).clickable(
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
    modifier = modifier.clip(CircleShape).clickable(
      enabled = enabled,
      interactionSource = remember { MutableInteractionSource() },
      indication = null,
      onClick = onClick
    ).padding(horizontal = 12.dp, vertical = 9.dp),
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
    modifier = modifier.clip(CircleShape)
      .background(if (enabled) colors.accent else colors.secondaryText.copy(alpha = .35f))
      .clickable(
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
      ).padding(horizontal = 17.dp, vertical = 10.dp),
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
  Row(
    modifier = Modifier.padding(16.dp).size(56.dp).shadow(8.dp, CircleShape)
      .clip(CircleShape).background(colors.accent)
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
    modifier = Modifier.clip(CircleShape).background(colors.accent)
      .padding(horizontal = 7.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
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
      ).padding(horizontal = 10.dp, vertical = 11.dp),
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
  dismissButton: @Composable (() -> Unit)? = null
) {
  val colors = rememberLocalChatColors()
  Dialog(onDismissRequest = onDismissRequest) {
    LocalChatPanel(
      modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
      color = colors.panel,
      shape = RoundedCornerShape(24.dp),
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
    modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
      .padding(horizontal = 8.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
  Box(
    modifier = modifier.size(24.dp).clip(CircleShape)
      .border(1.5.dp, if (checked) colors.accent else colors.secondaryText, CircleShape)
      .background(if (checked) colors.accent else Color.Transparent)
      .clickable(
        enabled = onCheckedChange != null,
        interactionSource = remember { MutableInteractionSource() },
        indication = null
      ) { onCheckedChange?.invoke(!checked) },
    contentAlignment = Alignment.Center
  ) {
    if (checked) BasicText("✓", style = TextStyle(color = colors.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold))
  }
}


internal object LocalChatType {
  val titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
  val titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
  val bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
  val bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp)
  val bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
  val labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
  val labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
}
