package me.amitportfolio.readmoney.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.FloatingFrame
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.colours

/** What a screen can be besides a whole window. */
enum class Role {
    /** A list that shows what you choose beside it. */
    LIST,
    /** Something chosen from a list. */
    DETAIL,
    /** Adding or editing one thing. */
    FORM,
}

private const val ROLE = "read-money-role"
fun role(role: Role): Map<String, Any> = mapOf(ROLE to role)
private val NavEntry<*>.role get() = metadata[ROLE] as? Role

/** A list beside what is chosen in it, in windows with room for both. */
class ListAndDetail(private val shape: WindowShape, private val navigator: Navigator) : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
        if (!shape.hasTwoPanes) return null
        val details = entries.takeLastWhile { it.role == Role.DETAIL }
        val list = entries.getOrNull(entries.size - details.size - 1)?.takeIf { it.role == Role.LIST } ?: return null
        return ListAndDetailScene(list, details.lastOrNull(), details.size > 1, entries.dropLast(1), shape, navigator)
    }
}

private data class ListAndDetailScene(
    private val list: NavEntry<NavKey>, private val detail: NavEntry<NavKey>?, private val deeper: Boolean, override val previousEntries: List<NavEntry<NavKey>>,
    private val shape: WindowShape, private val navigator: Navigator,
) : Scene<NavKey> {
    // Another choice in the same list changes only the second pane.
    override val key: Any = list.contentKey
    override val entries = listOfNotNull(list, detail)
    override val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxSize()) {
            // With filters in view, the list side holds two things.
            Box(Modifier.weight(if (shape.showsFilters) 0.58f else 0.5f).fillMaxHeight()) {
                CompositionLocalProvider(LocalNavigator provides navigator.fromList, LocalPane provides Pane.LIST) { list.Content() }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(colours.rule))
            Box(Modifier.weight(if (shape.showsFilters) 0.42f else 0.5f).fillMaxHeight().background(colours.page), contentAlignment = Alignment.Center) {
                if (detail == null) EmptyState(R.drawable.ic_list, "Nothing chosen yet", "Choose something from the list to see it here.")
                else key(detail.contentKey) {
                    val shown = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { shown.animateTo(1f, Motion.feedback()) }
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }) {
                        CompositionLocalProvider(LocalPane provides if (deeper) Pane.DEEPER else Pane.DETAIL) { detail.Content() }
                    }
                }
            }
        }
    }
}

/** Forms float above the screen they were opened from, in windows with room around them. */
class FloatingForms(private val shape: WindowShape, private val shown: MutableMap<Any, Animatable<Float, *>>) : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
        val form = entries.last()
        if (!shape.hasFormDialogs || form.role != Role.FORM || entries.size < 2) return null
        return FormScene(form, entries.dropLast(1), shown, onBack)
    }
}

private class FormScene(private val form: NavEntry<NavKey>, override val previousEntries: List<NavEntry<NavKey>>, private val shown: MutableMap<Any, Animatable<Float, *>>, private val onBack: () -> Unit) : OverlayScene<NavKey> {
    override val key: Any = form.contentKey
    override val entries = listOf(form)
    override val overlaidEntries = previousEntries
    @Suppress("UNCHECKED_CAST")
    private val part get() = shown.getOrPut(key) { Animatable(0f) } as Animatable<Float, androidx.compose.animation.core.AnimationVector1D>
    override val content: @Composable () -> Unit = {
        FloatingFrame(onBack, part) { Box(Modifier.heightIn(max = 760.dp)) { form.Content() } }
    }

    override suspend fun onRemove() {
        part.animateTo(0f, Motion.leave())
        shown -= key
    }

    override fun equals(other: Any?) = other is FormScene && form == other.form && previousEntries == other.previousEntries
    override fun hashCode() = form.hashCode() * 31 + previousEntries.hashCode()
}
