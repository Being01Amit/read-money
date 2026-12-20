package me.amitportfolio.readmoney.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.monthName
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

@Composable
fun AppTextField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "", help: String? = null, problem: String? = null,
    secret: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, done: (() -> Unit)? = null, focus: FocusRequester? = null,
) {
    val c = colours
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Words(label, Type.labelMedium, c.textSecondary, Modifier.clearAndSetSemantics {})
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier).semantics {
                contentDescription = label
                if (problem != null) error(problem)
            },
            textStyle = Type.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.ink), singleLine = true, interactionSource = touch,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = if (done != null) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onDone = { done?.invoke() }),
            decorationBox = { field ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(Rounded).background(c.surface)
                        .border(if (focused || problem != null) 2.dp else 1.dp, if (problem != null) c.error else if (focused) c.ink else c.strong, Rounded).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && hint.isNotEmpty()) Words(hint, Type.bodyLarge, c.textSecondary, lines = 1)
                        field()
                    }
                    if (problem != null) Glyph(R.drawable.ic_error, c.textError, 20.dp)
                }
            },
        )
        val below = problem ?: help
        if (below != null) Words(below, Type.bodySmall, if (problem != null) c.textError else c.textSecondary, Modifier.semantics { if (problem != null) liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, focus: FocusRequester, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val c = colours
    BasicTextField(
        value, onChange, modifier.focusRequester(focus).semantics { contentDescription = "Search shop, note or amount" },
        textStyle = Type.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.ink), singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onDone() }),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(c.surface).border(1.dp, c.strong, CircleShape).padding(start = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(R.drawable.ic_search, c.textSecondary)
                Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (value.isEmpty()) Words("Search shop, note or amount", Type.bodyLarge, c.textSecondary, Modifier.clearAndSetSemantics {}, lines = 1)
                    field()
                }
                if (value.isNotEmpty()) IconAction(R.drawable.ic_close, "Clear search", { onChange("") })
            }
        },
    )
}

/** The app's own number pad, so adding a payment never waits for a keyboard. */
@Composable
fun Keypad(onKey: (Char) -> Unit, onErase: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(colours.sunken).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in listOf("123", "456", "789", ".0<")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (key in row) {
                    Box(
                        Modifier.weight(1f).heightIn(min = 52.dp).clip(Rounded).background(colours.surface).clickable(role = Role.Button) { if (key == '<') onErase() else onKey(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == '<') Glyph(R.drawable.ic_backspace, label = "Erase") else Words(key.toString(), Type.titleScreen, modifier = if (key == '.') Modifier.semantics { contentDescription = "Point" } else Modifier)
                    }
                }
            }
        }
    }
}

/** One month at a time. With [range], the first tap starts a range and the second ends it. */
@Composable
fun MonthCalendar(chosen: Period?, today: LocalDate, rules: CalendarRules, range: Boolean, onChoose: (Period) -> Unit) {
    val c = colours
    var shown by rememberSaveable { mutableStateOf((chosen?.to ?: today).toString().take(7)) }
    val month = YearMonth.parse(shown)
    val weekdays = List(7) { rules.weekStart.plus(it.toLong()) }
    val blanks = (month.atDay(1).dayOfWeek.value - rules.weekStart.value + 7) % 7
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_previous, "Earlier month", { shown = month.minusMonths(1).toString() })
            Words(monthName(month.atDay(1)), Type.labelLarge, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, align = TextAlign.Center)
            IconAction(R.drawable.ic_next, "Later month", { shown = month.plusMonths(1).toString() }, enabled = month < YearMonth.from(today))
        }
        Row {
            for (d in weekdays) Words(d.getDisplayName(DayStyle.SHORT, Locale.ENGLISH), Type.labelSmall, c.textSecondary, Modifier.weight(1f).clearAndSetSemantics {}, align = TextAlign.Center)
        }
        for (week in (List<LocalDate?>(blanks) { null } + List(month.lengthOfMonth()) { month.atDay(it + 1) }).chunked(7)) {
            Row {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    if (day == null) { Box(Modifier.weight(1f)); continue }
                    val future = day > today
                    val inside = chosen != null && day in chosen
                    val edge = chosen != null && (day == chosen.from || day == chosen.to)
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).background(if (inside) c.selected else Color.Transparent)
                            .selectable(inside, enabled = !future, role = Role.Button) {
                                val single = chosen != null && chosen.from == chosen.to
                                onChoose(if (range && single && day > chosen!!.from) Period(chosen.from, day) else Period(day, day))
                            }.semantics { contentDescription = dayName(day, today) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(Rounded).background(if (edge) c.ink else Color.Transparent).then(if (day == today && !edge) Modifier.border(1.dp, c.strong, Rounded) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) { Words(day.dayOfMonth.toString(), Type.figuresSmall, if (edge) c.onInk else if (future) c.strong else c.text, Modifier.clearAndSetSemantics {}) }
                    }
                }
            }
        }
    }
}
