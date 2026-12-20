package me.amitportfolio.readmoney.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.data.CASH_BADGE
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

val Rounded = RoundedCornerShape(12.dp)

/** Text in a colour token. Amounts and labels all go through here. */
@Composable
fun Words(text: String, style: TextStyle, colour: Color = colours.text, modifier: Modifier = Modifier, align: TextAlign? = null, lines: Int = Int.MAX_VALUE) {
    Text(text, modifier, color = colour, style = style, textAlign = align, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Glyph(@DrawableRes icon: Int, colour: Color = colours.text, size: Dp = 24.dp, label: String? = null) {
    Icon(painterResource(icon), label, Modifier.size(size), tint = colour)
}

/** A full-width white band between two ruled lines, as in a passbook. Used instead of cards. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(colours.surface)) {
        Rule()
        content()
        Rule()
    }
}

@Composable
fun Rule(start: Dp = 0.dp) {
    Box(Modifier.fillMaxWidth().padding(start = start).height(1.dp).background(colours.rule))
}

@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Words(title, Type.titleSection, modifier = Modifier.weight(1f).padding(vertical = 12.dp).semantics { heading() })
        if (action != null) TextAction(action, onAction)
    }
}

/** A short text button with a full-size tap area. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, colour: Color = colours.textInk, style: TextStyle = Type.labelMedium, edge: Dp = 16.dp) {
    Box(
        Modifier.defaultMinSize(48.dp, 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = edge),
        contentAlignment = Alignment.CenterEnd,
    ) { Words(text, style, colour) }
}

enum class ButtonKind { PRIMARY, SECONDARY, TEXT, DANGER }

@Composable
fun AppButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: ButtonKind = ButtonKind.PRIMARY, enabled: Boolean = true, busy: Boolean = false, busyText: String = "Saving…") {
    val c = colours
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val fill = when {
        !enabled && kind != ButtonKind.TEXT -> c.sunken
        kind == ButtonKind.PRIMARY -> if (pressed) c.inkPressed else c.ink
        kind == ButtonKind.DANGER -> c.error
        pressed -> c.sunken
        else -> Color.Transparent
    }
    val ink = when {
        !enabled -> c.textSecondary
        kind == ButtonKind.PRIMARY -> c.onInk
        kind == ButtonKind.DANGER -> c.onError
        else -> c.textInk
    }
    Row(
        modifier.heightIn(min = 48.dp).clip(Rounded).background(fill)
            .then(if (kind == ButtonKind.SECONDARY) Modifier.border(1.dp, c.strong, Rounded) else Modifier)
            .clickable(touch, ripple(), enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) LoadingIcon(18.dp, colour = ink, last = ink)
        Words(if (busy) busyText else text, Type.labelLarge, ink, align = TextAlign.Center)
    }
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Glyph(icon, if (enabled) colours.text else colours.rule, label = label)
    }
}

/** A filter or choice. It looks 36 high, but the whole 48 can be tapped. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, @DrawableRes trailing: Int? = null, label: String? = null, role: Role = Role.Button) {
    val c = colours
    val fill by animateColorAsState(if (selected) c.selected else c.surface, Motion.feedback(), label = "chip")
    Box(
        Modifier.heightIn(min = 48.dp).selectable(selected, interactionSource = null, indication = null, role = role, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier).padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.heightIn(min = 36.dp).clip(CircleShape).background(fill).border(1.dp, if (selected) c.ink else c.strong, CircleShape)
                .padding(start = 16.dp, end = if (trailing == null) 16.dp else 12.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Words(text, Type.labelMedium, if (selected) c.textInk else c.text, lines = 1)
            if (trailing != null) Glyph(trailing, if (selected) c.textInk else c.text, 18.dp)
        }
    }
}

/** One choice out of a few, such as Day, Week, Month and Custom. With large text it takes two lines, so no word is cut. */
@Composable
fun <T> Segments(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = colours
    val lines = if (LocalDensity.current.fontScale > 1.4f) options.chunked(2) else listOf(options)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.sunken).padding(4.dp).selectableGroup()) {
        // The background slides to the choice. On two lines it changes in place.
        val place by animateFloatAsState(options.indexOf(selected).toFloat(), Motion.move(), label = "segment")
        for (line in lines) {
            Row(if (lines.size > 1) Modifier else Modifier.slidingPill(c.ink, options.size) { place }) {
                for (option in line) {
                    val on = option == selected
                    val fill by animateColorAsState(if (on && lines.size > 1) c.ink else Color.Transparent, Motion.feedback(), label = "segment")
                    val ink by animateColorAsState(if (on) c.onInk else c.text, Motion.feedback(), label = "segment text")
                    Box(
                        Modifier.weight(1f).heightIn(min = 40.dp).clip(CircleShape).background(fill).selectable(on, role = Role.RadioButton) { onSelect(option) }.padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { Words(label(option), Type.labelMedium, ink, align = TextAlign.Center, lines = 1) }
                }
            }
        }
    }
}

/** One background that slides between [count] equal places. [place] is read while drawing. */
fun Modifier.slidingPill(colour: Color, count: Int, place: () -> Float): Modifier = drawBehind {
    val slot = size.width / count
    val at = if (layoutDirection == LayoutDirection.Rtl) count - 1 - place() else place()
    drawRoundRect(colour, Offset(slot * at, 0f), Size(slot, size.height), CornerRadius(size.height / 2))
}

/** For the few words that cannot grow without being cut, such as the tab names. Everything else grows to 200%. */
@Composable
fun ScaleAtMost(most: Float, content: @Composable () -> Unit) {
    val now = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(now.density, minOf(now.fontScale, most)), content = content)
}

@Composable
fun Tag(text: String) {
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(colours.attentionSoft).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Words(text, Type.labelSmall, colours.textAttention, lines = 1)
    }
}

@DrawableRes
fun categoryIcon(key: String?): Int = when (key) {
    "food" -> R.drawable.ic_food
    "groceries" -> R.drawable.ic_groceries
    "travel" -> R.drawable.ic_travel
    "bills" -> R.drawable.ic_bills
    "shopping" -> R.drawable.ic_shopping
    "health" -> R.drawable.ic_health
    "entertainment" -> R.drawable.ic_entertainment
    "house" -> R.drawable.ic_house
    "salary" -> R.drawable.ic_salary
    "income" -> R.drawable.ic_income
    "phone" -> R.drawable.ic_phone
    "gift" -> R.drawable.ic_gift
    "pets" -> R.drawable.ic_pets
    "school" -> R.drawable.ic_school
    "fitness" -> R.drawable.ic_fitness
    "beauty" -> R.drawable.ic_beauty
    "fuel" -> R.drawable.ic_fuel
    "flight" -> R.drawable.ic_flight
    "child" -> R.drawable.ic_child
    "repair" -> R.drawable.ic_repair
    "category" -> R.drawable.ic_category
    else -> R.drawable.ic_uncategorised
}

/** Icons offered for your own categories, with the name a screen reader says. */
val categoryIconChoices = listOf(
    "food" to "Food", "groceries" to "Basket", "travel" to "Bus", "bills" to "Electricity", "shopping" to "Bag", "health" to "Medical", "entertainment" to "Film",
    "house" to "Home", "phone" to "Phone", "gift" to "Gift", "pets" to "Pets", "school" to "School", "fitness" to "Fitness", "beauty" to "Beauty", "fuel" to "Fuel",
    "flight" to "Flight", "child" to "Child", "repair" to "Repairs", "salary" to "Work", "category" to "Shapes",
)

/** Every category has the same ink colour. Colour is kept for money in, today, and your banks and apps. */
@Composable
fun CategoryIcon(@DrawableRes icon: Int) {
    Box(Modifier.size(40.dp).clip(Rounded).background(colours.sunken), contentAlignment = Alignment.Center) { Glyph(icon, colours.textInk) }
}

/** Squares are banks, cards and cash. Circles are payment apps. The letters carry the meaning, the colour only helps. */
@Composable
fun SourceBadge(letters: String, colour: Int, isApp: Boolean, size: Dp = 32.dp) {
    val shape: Shape = if (isApp) CircleShape else RoundedCornerShape(8.dp)
    // The full name is always beside it, so a screen reader skips the letters.
    Box(Modifier.size(size).clip(shape).background(colours.surface).border(2.dp, sourceColour(colour), shape).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        // Cash and "without an app" have no name to shorten, so they show a picture.
        when (letters) {
            PaidWith.NO_APP.badge -> Glyph(R.drawable.ic_card, size = size / 2)
            CASH_BADGE -> Glyph(R.drawable.ic_cash, size = size / 2)
            else -> ScaleAtMost(1.2f) { Words(letters, Type.labelSmall, lines = 1) }
        }
    }
}

@Composable
fun sourceColour(place: Int): Color = colours.sources.getOrElse(place) { colours.sources.last() }

/** Apps keep one fixed place in the colour order, whatever is on screen. */
val PaidWith.colour: Int
    get() = when (this) {
        PaidWith.GOOGLE_PAY -> 0
        PaidWith.PAYTM -> 1
        PaidWith.SAMSUNG_PAY -> 2
        PaidWith.NO_APP -> 3
        PaidWith.UNKNOWN -> 5
    }
