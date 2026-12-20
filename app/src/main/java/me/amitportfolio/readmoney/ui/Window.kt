package me.amitportfolio.readmoney.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The size of the window, and what it means for the layout. It follows the window, not the device. */
data class WindowShape(val width: Dp, val height: Dp) {
    /** Too low for figures above a chart, such as a phone on its side. */
    val isLow: Boolean get() = height < 480.dp
    /** The tabs are at the side instead of at the bottom. */
    val hasRail: Boolean get() = width >= 600.dp || isLow
    val hasTwoPanes: Boolean get() = width >= 840.dp
    /** Filters stay in view beside the list. */
    val showsFilters: Boolean get() = width >= 1200.dp
    /** Pickers are dialogs instead of sheets. */
    val usesDialogs: Boolean get() = width >= 600.dp
    /** Adding and editing happens in a dialog. A low window needs all its height for that. */
    val hasFormDialogs: Boolean get() = usesDialogs && !isLow
    /** A single list is wide enough to give the bank and the app their own columns. */
    val hasWideRows: Boolean get() = width >= 600.dp && !hasTwoPanes
    val margin: Dp get() = when { width >= 1200.dp -> 32.dp; width >= 600.dp -> 24.dp; else -> 16.dp }
    /** Space outside a white band. The text inside it starts 16 further in. */
    val outside: Dp get() = margin - 16.dp
}

val LocalWindow = compositionLocalOf { WindowShape(400.dp, 800.dp) }

/** Where a screen is shown: by itself, or as one of two panes. */
enum class Pane {
    WHOLE, LIST,
    /** Beside its list, which already leads back. */
    DETAIL,
    /** Beside a list, but opened from another detail. */
    DEEPER,
}

val LocalPane = compositionLocalOf { Pane.WHOLE }

/** The empty space at the end of a page. On the main tabs it also clears the floating bar. */
val LocalBottomSpace = compositionLocalOf { 24.dp }

/** The widest a single column gets. Longer lines and bars are hard to follow. */
val WIDEST = 720.dp

/** Keeps a single column readable in a wide window. */
fun Modifier.readable(outside: Dp = 0.dp): Modifier = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = WIDEST + outside * 2).padding(horizontal = outside).fillMaxWidth()

/** Two columns side by side. */
@Composable
fun SideBySide(modifier: Modifier = Modifier, share: Float = 0.5f, left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(share), content = left)
        Column(Modifier.weight(1f - share), content = right)
    }
}
