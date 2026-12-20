package me.amitportfolio.readmoney.ui.components

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ui.LocalPane
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Pane
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** The bar on the four main tabs. */
@Composable
fun TabTopBar(title: String, onSearch: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Words(title, Type.titleScreen, modifier = Modifier.weight(1f).semantics { heading() })
        IconAction(R.drawable.ic_search, "Search", onSearch)
        IconAction(R.drawable.ic_settings, "Settings", onSettings)
    }
}

/** A screen opened from another one. [bottom] stays in view above the keyboard. */
@Composable
fun InnerScreen(
    title: String, onBack: () -> Unit, closes: Boolean = false, actions: @Composable RowScope.() -> Unit = {}, bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pane = LocalPane.current
    val window = LocalWindow.current
    // Beside its list, a single column fills its pane. By itself, it stays readable.
    val body = if (pane == Pane.WHOLE) Modifier.readable() else Modifier.fillMaxWidth()
    val scroll = rememberScrollState()
    // A low window has no height to spare, so what is at the bottom stands beside everything else.
    val beside = bottom != null && window.isLow && window.width >= 600.dp
    Row(Modifier.fillMaxSize().background(colours.page).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pane != Pane.DETAIL) IconAction(if (closes) R.drawable.ic_close else R.drawable.ic_back, if (closes) "Close" else "Back", onBack)
                Words(title, Type.titleSection, modifier = Modifier.weight(1f).padding(start = if (pane == Pane.DETAIL) 12.dp else 0.dp).semantics { heading() })
                actions()
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).then(body).padding(bottom = 24.dp), content = content)
            if (bottom != null && !beside) Column(body, content = bottom)
        }
        if (bottom != null && beside) Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Bottom, content = bottom)
    }
}

@Composable
fun BottomButton(text: String, onClick: () -> Unit, enabled: Boolean = true, busy: Boolean = false, busyText: String = "Saving…") {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) { AppButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled, busy = busy, busyText = busyText) }
}

class TabItem(val label: String, @param:DrawableRes val icon: Int)

/** The tabs at the side of a wide or low window, with the Add button on top. */
@Composable
fun SideRail(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    val c = colours
    val place by animateFloatAsState(selected.toFloat(), Motion.move(), label = "tab")
    Row(Modifier.fillMaxHeight().background(c.surface)) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)).width(80.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(56.dp).clip(Rounded).background(c.ink).clickable(role = Role.Button, onClick = onAdd), contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_add, c.onInk, label = "Add payment") }
            Column(
                Modifier.fillMaxWidth().selectableGroup().drawBehind {
                    val slot = size.height / items.size
                    drawRoundRect(c.selected, Offset((size.width - 56.dp.toPx()) / 2, slot * place + 6.dp.toPx()), Size(56.dp.toPx(), 32.dp.toPx()), CornerRadius(16.dp.toPx()))
                },
            ) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    Column(
                        Modifier.fillMaxWidth().selectable(on, role = Role.Tab) { onSelect(i) }.heightIn(min = 64.dp).padding(top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { Glyph(item.icon, if (on) c.textInk else c.textSecondary) }
                        ScaleAtMost(1.1f) { Words(item.label, Type.labelSmall, if (on) c.textInk else c.textSecondary, align = TextAlign.Center, lines = 1) }
                    }
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.rule))
    }
}

/** Closes a sheet or dialog with a short fade, wherever it was closed from. */
@Composable
private fun FadesOut() {
    val view = LocalView.current
    LaunchedEffect(view) { (view.parent as? DialogWindowProvider)?.window?.setWindowAnimations(R.style.WindowLeaves) }
}

/** A box above the screen, at most 560 wide. [part] runs from 0 to 1 while it opens. A tap beside it does what Back does, so a half-filled form still asks first. */
@Composable
fun FloatingFrame(onClose: () -> Unit, part: Animatable<Float, AnimationVector1D>, content: @Composable () -> Unit) {
    val lifecycle = rememberLifecycleOwner()
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        LaunchedEffect(Unit) { part.animateTo(1f, Motion.move()) }
        // The dimmed background follows the box.
        LaunchedEffect(window) { snapshotFlow { part.value }.collect { window?.setDimAmount(0.4f * it) } }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { if (back != null) back.onBackPressed() else onClose() } }.safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.widthIn(max = 560.dp).graphicsLayer { alpha = part.value; scaleX = 0.95f + 0.05f * part.value; scaleY = scaleX }
                    .clip(RoundedCornerShape(24.dp)).background(colours.surface).pointerInput(Unit) { detectTapGestures {} },
            ) { CompositionLocalProvider(LocalLifecycleOwner provides lifecycle, LocalPane provides Pane.LIST, content = content) }
        }
    }
}

/** For dialogs that are simply there or not. */
@Composable
private fun Floating(onClose: () -> Unit, content: @Composable () -> Unit) {
    val part = remember { Animatable(0f) }
    FloatingFrame(onClose, part) { FadesOut(); content() }
}

/** Slides up from the bottom, or is a dialog in a wide window. The list scrolls and the button stays in view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onClose: () -> Unit, action: String? = null, onAction: () -> Unit = {}, button: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val inside: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Words(title, Type.titleSection, modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { heading() })
            if (action != null) TextAction(action, onAction)
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).imePadding(), content = content)
        button?.invoke()
    }
    if (LocalWindow.current.usesDialogs) {
        Floating(onClose) { Column(Modifier.padding(top = 12.dp, bottom = 8.dp), content = inside) }
        return
    }
    ModalBottomSheet(
        onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = colours.surface, contentColor = colours.text,
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(32.dp, 4.dp).clip(CircleShape).background(colours.strong).semantics { contentDescription = "Drag down to close" }) },
    ) {
        FadesOut()
        inside()
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onCancel: () -> Unit, danger: Boolean = false) {
    Floating(onCancel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Words(title, Type.titleSection, modifier = Modifier.semantics { heading() })
            Words(text, Type.bodyLarge, colours.textSecondary)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                AppButton("Cancel", onCancel, kind = ButtonKind.TEXT)
                AppButton(confirm, onConfirm, kind = if (danger) ButtonKind.DANGER else ButtonKind.PRIMARY)
            }
        }
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(colours.selected), contentAlignment = Alignment.Center) { Glyph(icon, colours.textInk, 32.dp) }
        Words(title, Type.titleSection, align = TextAlign.Center)
        Words(text, Type.bodyLarge, colours.textSecondary, align = TextAlign.Center)
        if (button != null) AppButton(button, onClick, kind = ButtonKind.SECONDARY)
    }
}

/** Something that needs you. Always an icon and words, never colour alone. */
@Composable
fun Banner(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int = R.drawable.ic_warning) {
    Row(
        modifier.fillMaxWidth().clip(Rounded).background(colours.attentionSoft).padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, colours.textAttention, 20.dp)
        Words(text, Type.bodySmall, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        TextAction(action, onAction, colours.textAttention, edge = 12.dp)
    }
}

/** A short message at the bottom, with at most one thing to do about it. */
class Messages {
    class Message(val text: String, val action: String?, val onAction: () -> Unit)

    var current by mutableStateOf<Message?>(null)
        private set

    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        current = Message(text, action, onAction)
    }

    fun dismiss() {
        current = null
    }
}

val LocalMessages = staticCompositionLocalOf { Messages() }

@Composable
fun MessageHost(messages: Messages, modifier: Modifier = Modifier, side: Dp = 16.dp) {
    val message = messages.current
    val access = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        // People who need longer, such as with a screen reader, get longer.
        val wait = if (message.action == null) 4_000L else 8_000L
        val time = access?.calculateRecommendedTimeoutMillis(wait, containsText = true, containsControls = message.action != null) ?: wait
        // Counted in real time, not in animation time, so it lasts as long as it says.
        withContext(Dispatchers.Default) { delay(time) }
        messages.dismiss()
    }
    AnimatedVisibility(message != null, modifier, enter = fadeIn(Motion.feedback()), exit = fadeOut(Motion.feedback())) {
        val shown = message ?: return@AnimatedVisibility
        Row(
            Modifier.padding(horizontal = side).widthIn(max = 560.dp).fillMaxWidth().shadow(6.dp, Rounded).clip(Rounded).background(colours.inverse).heightIn(min = 48.dp).padding(start = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Words(shown.text, Type.bodyLarge, colours.onInverse, Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 0.dp))
            if (shown.action != null) TextAction(shown.action, { shown.onAction(); messages.dismiss() }, colours.inverseAction, Type.labelLarge) else Box(Modifier.size(16.dp))
        }
    }
}
