package me.amitportfolio.readmoney.ui.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Filter
import me.amitportfolio.readmoney.data.Bucket
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SearchField
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchModel(private val session: Session) : ViewModel() {
    private val repository = session.repository
    val text = MutableStateFlow("")
    val recent = session.recentSearches
    val today get() = repository.today

    private val search = text.debounce { if (it.isBlank()) 0L else 200L }.map { it.trim() }
    val rows = search.flatMapLatest { if (it.isEmpty()) flowOf(PagingData.empty()) else repository.matching(Filter(text = it)) }.withHeadings(monthly = true).cachedIn(viewModelScope)

    /** The text that the totals belong to, so an empty result never flashes while you type. */
    val totals = search.flatMapLatest { t -> if (t.isEmpty()) flowOf(t to emptyMap<String, Bucket>()) else repository.buckets(Filter(text = t), monthly = true).map { t to it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "" to emptyMap())

    fun remember() {
        val t = text.value.trim()
        if (t.isNotEmpty()) session.recentSearches.update { (listOf(t) + (it - t)).take(5) }
    }
}

@Composable
fun SearchScreen() {
    val model = screenModel { SearchModel(it) }
    val text by model.text.collectAsStateWithLifecycle()
    val recent by model.recent.collectAsStateWithLifecycle()
    val found by model.totals.collectAsStateWithLifecycle()
    val rows = model.rows.collectAsLazyPagingItems()
    val go = LocalNavigator.current
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(colours.page).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_back, "Back", { model.remember(); go.back() })
            SearchField(text, { model.text.value = it }, focus, Modifier.weight(1f)) { model.remember(); focusManager.clearFocus() }
        }
        when {
            text.isBlank() -> if (recent.isNotEmpty()) {
                SectionHeader("Recent searches")
                Panel {
                    Ruled(recent, 16.dp) { item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { model.text.value = item; focusManager.clearFocus() }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(R.drawable.ic_search, colours.textSecondary)
                            Words(item, Type.bodyLarge)
                        }
                    }
                }
            }
            found.first != text.trim() -> {}
            found.second.isEmpty() -> EmptyState(R.drawable.ic_search, "Nothing found", "No shop, note or amount matches “${text.trim()}”.")
            else -> {
                Box(Modifier.readable()) { Summary(found.second.values, Direction.ALL, null) }
                PaymentList(rows, found.second, model.today, Direction.ALL, monthly = true, shows = found.first) {}
            }
        }
    }
}
