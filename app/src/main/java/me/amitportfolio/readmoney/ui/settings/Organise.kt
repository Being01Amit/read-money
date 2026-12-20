package me.amitportfolio.readmoney.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.PeriodKind
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.NameTaken
import me.amitportfolio.readmoney.data.badge
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.AppTextField
import me.amitportfolio.readmoney.ui.components.BottomButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.ChoiceRow
import me.amitportfolio.readmoney.ui.components.ConfirmDialog
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rounded
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.components.categoryIcon
import me.amitportfolio.readmoney.ui.components.categoryIconChoices
import me.amitportfolio.readmoney.ui.payments.accountIcon
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

// Categories

class CategoriesModel(session: Session) : ViewModel() {
    private val repository = session.repository
    private val lines = repository.linesBetween(repository.today.withDayOfMonth(1), repository.today)
    val state = combine(repository.categories(), lines, session.settings.choices) { categories, lines, choices ->
        val month = choices.calendar.range(PeriodKind.MONTH, repository.today, repository.today).shown
        categories to lines.filter { it.type != PaymentType.REFUND && it.localDate in month }.groupingBy { it.categoryId }.eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun CategoriesScreen() {
    val model = screenModel { CategoriesModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    InnerScreen("Categories", { go.back() }) {
        val (all, use) = state ?: run { LoadingRows(8); return@InnerScreen }
        val row = @Composable { c: Category ->
            ListItem(categoryIcon(c.icon), c.name, if (c.isArchived) "Hidden" else "${payments(use[c.id] ?: 0)} this month") { go.open(if (c.kind == CategoryKind.EXPENSE && !c.isArchived) Screen.Category(c.id) else Screen.CategoryForm(c.id)) }
        }
        Panel { Ruled(all.filter { it.kind == CategoryKind.EXPENSE && !it.isArchived && !it.isSystem }, 56.dp, row) }
        Column(Modifier.padding(16.dp)) { AppButton("New category", { go.open(Screen.CategoryForm()) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY) }
        SectionHeader("Money in")
        Panel { Ruled(all.filter { it.kind == CategoryKind.INCOME && !it.isArchived }, 56.dp, row) }
        val hidden = all.filter { it.isArchived }
        if (hidden.isNotEmpty()) {
            SectionHeader("Hidden")
            Panel { Ruled(hidden, 56.dp, row) }
        }
    }
}

class CategoryFormModel(session: Session, private val screen: Screen.CategoryForm) : ViewModel() {
    private val repository = session.repository
    val existing = repository.categories().map { all -> all.find { it.id == screen.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var nameTaken by mutableStateOf(false)

    fun save(name: String, icon: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                val old = existing.value
                if (old != null) repository.save(old.copy(name = name, icon = icon, isArchived = false)) else repository.newCategory(name, icon, if (screen.income) CategoryKind.INCOME else CategoryKind.EXPENSE)
                onDone()
            } catch (_: NameTaken) {
                nameTaken = true
            }
        }
    }

    fun remove(onDone: () -> Unit) {
        viewModelScope.launch {
            existing.value?.let { repository.remove(it) }
            onDone()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryFormScreen(screen: Screen.CategoryForm) {
    val model = screenModel { CategoryFormModel(it, screen) }
    val old by model.existing.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(old?.id) { old?.let { name = it.name; icon = it.icon } }
    val hidden = old?.isArchived == true

    InnerScreen(
        if (screen.id == null) "New category" else "Edit category", { go.back() }, closes = true,
        actions = { if (old?.isSystem == false && !hidden) IconAction(R.drawable.ic_delete, "Remove category", { removing = true }) },
        bottom = {
            BottomButton(if (hidden) "Save and show again" else if (screen.id == null) "Save category" else "Save changes", {
                model.save(name, icon ?: "category") { go.back(); messages.show("${name.trim()} saved") }
            }, enabled = name.isNotBlank() && icon != null)
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField("Name", name, { name = it.take(24); model.nameTaken = false }, hint = "For example, Pets", help = "Up to 24 letters", problem = if (model.nameTaken) "This name is already used" else null)
            Words("Icon", Type.labelMedium, colours.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((key, label) in categoryIconChoices) {
                    val on = key == icon
                    Box(
                        Modifier.size(48.dp).clip(Rounded).background(if (on) colours.selected else colours.surface).border(if (on) 2.dp else 1.dp, if (on) colours.ink else colours.rule, Rounded)
                            .selectable(on, role = Role.RadioButton) { icon = key }.semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { Glyph(categoryIcon(key), if (on) colours.textInk else colours.text) }
                }
            }
            Words("All icons use one colour, so colour stays free for money in, today and your banks and apps.", Type.bodySmall, colours.textSecondary)
        }
    }
    if (removing) {
        ConfirmDialog(
            "Remove ${old?.name}?", "If payments use this category, it is only hidden, so your reports stay right. You can show it again later.", "Remove",
            { removing = false; model.remove { go.back(); messages.show("${old?.name ?: "Category"} removed") } }, { removing = false },
        )
    }
}

// Accounts and cards

class AccountListModel(session: Session) : ViewModel() {
    val accounts = session.repository.accounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun AccountListScreen() {
    val model = screenModel { AccountListModel(it) }
    val accounts by model.accounts.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    InnerScreen("Accounts and cards", { go.back() }) {
        val all = accounts ?: run { LoadingRows(); return@InnerScreen }
        val row = @Composable { a: Account ->
            ListItem(accountIcon(a.type), a.name, if (a.isArchived) "Hidden" else a.type.label + a.maskedDigits?.let { ", ends $it" }.orEmpty()) { go.open(Screen.AccountForm(a.id)) }
        }
        Panel { Ruled(all.filter { !it.isArchived }, 56.dp, row) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton("Add an account", { go.open(Screen.AccountForm()) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
            Words("Only the last digits are kept. Accounts with payments are hidden, not deleted.", Type.bodySmall, colours.textSecondary)
        }
        val hidden = all.filter { it.isArchived }
        if (hidden.isNotEmpty()) {
            SectionHeader("Hidden")
            Panel { Ruled(hidden, 56.dp, row) }
        }
    }
}

class AccountFormModel(session: Session, private val id: String?) : ViewModel() {
    private val repository = session.repository
    val existing = repository.accounts().map { all -> all.find { it.id == id } }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var nameTaken by mutableStateOf(false)

    fun save(name: String, type: AccountType, digits: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                val old = existing.value
                val masked = digits.ifEmpty { null }
                if (old == null) {
                    repository.newAccount(name, type, masked)
                } else {
                    // A new name gets new letters. The short name belonged to the old one.
                    val renamed = old.name != name.trim()
                    repository.save(old.copy(name = name, shortName = old.shortName.takeUnless { renamed }, badge = if (renamed) badge(name) else old.badge, type = type, maskedDigits = masked, isArchived = false))
                }
                onDone()
            } catch (_: NameTaken) {
                nameTaken = true
            }
        }
    }

    fun remove(onDone: () -> Unit) {
        viewModelScope.launch {
            existing.value?.let { repository.remove(it) }
            onDone()
        }
    }
}

@Composable
fun AccountFormScreen(id: String?) {
    val model = screenModel { AccountFormModel(it, id) }
    val old by model.existing.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    var name by rememberSaveable { mutableStateOf("") }
    var digits by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AccountType.BANK) }
    var removing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(old?.id) { old?.let { name = it.name; digits = it.maskedDigits.orEmpty(); type = it.type } }
    val hidden = old?.isArchived == true

    InnerScreen(
        if (id == null) "Add an account" else "Edit account", { go.back() }, closes = true,
        actions = { if (old != null && !hidden) IconAction(R.drawable.ic_delete, "Remove account", { removing = true }) },
        bottom = {
            BottomButton(if (hidden) "Save and show again" else if (id == null) "Save account" else "Save changes", {
                model.save(name, type, if (type == AccountType.CASH) "" else digits) { go.back(); messages.show("${name.trim()} saved") }
            }, enabled = name.isNotBlank() && (digits.isEmpty() || digits.length == 4 || type == AccountType.CASH))
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField("Name", name, { name = it.take(30); model.nameTaken = false }, hint = "For example, Axis Bank", help = "Up to 30 letters", problem = if (model.nameTaken) "This name is already used" else null)
            if (type != AccountType.CASH) {
                AppTextField("Last 4 digits", digits, { text -> digits = text.filter { it.isDigit() }.take(4) }, hint = "1234", help = "Optional. The full number is never stored", keyboard = KeyboardType.Number)
            }
            Words("Type", Type.labelMedium, colours.textSecondary)
        }
        Panel { Ruled(AccountType.entries, 52.dp) { t -> ChoiceRow(t.label, t == type, { type = t }, many = false) } }
    }
    if (removing) {
        ConfirmDialog(
            "Remove ${old?.name}?", "If payments use this account, it is only hidden, so your reports stay right. You can show it again later.", "Remove",
            { removing = false; model.remove { go.back(); messages.show("${old?.name ?: "Account"} removed") } }, { removing = false },
        )
    }
}
