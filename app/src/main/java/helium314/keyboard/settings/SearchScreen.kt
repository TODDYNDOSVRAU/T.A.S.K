// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.SearchIcon

private data class SettingsGroup(
    val headerResId: Int?,
    val keys: List<Any>
)

private fun groupSettingsIntoSections(settings: List<Any?>): List<SettingsGroup> {
    val groups = mutableListOf<SettingsGroup>()
    var currentHeader: Int? = null
    var currentItems = mutableListOf<Any>()
    for (entry in settings) {
        if (entry == null) continue
        if (entry is Int) {
            if (currentItems.isNotEmpty() || currentHeader != null) {
                groups.add(SettingsGroup(currentHeader, currentItems))
                currentItems = mutableListOf()
            }
            currentHeader = entry
        } else {
            currentItems.add(entry)
        }
    }
    if (currentItems.isNotEmpty()) {
        groups.add(SettingsGroup(currentHeader, currentItems))
    }
    return groups
}

/**
 * HIG Inset-Grouped Settings Screen used across all T.A.S.K. sub-screens:
 * - Large Collapsing Navigation Title over translucent chrome
 * - Automatic grouping into HIG Inset Grouped Cards with hairline inset dividers
 * - Inline HIG Capsule Search across all settings
 */
@Composable
fun SearchSettingsScreen(
    onClickBack: () -> Unit,
    title: String,
    settings: List<Any?>,
    backLabel: String = "T.A.S.K.",
    content: @Composable (ColumnScope.() -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    var searchText by remember { mutableStateOf(TextFieldValue()) }
    var showSearch by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun setShowSearch(value: Boolean) {
        showSearch = value
        if (!value) searchText = TextFieldValue()
    }

    LaunchedEffect(showSearch) {
        if (showSearch) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    BackHandler {
        if (showSearch || searchText.text.isNotEmpty()) setShowSearch(false)
        else onClickBack()
    }

    HigNavigationScaffold(
        inlineTitle = title,
        scrollState = if (searchText.text.isBlank()) scrollState else null,
        onClickBack = {
            if (showSearch) setShowSearch(false)
            else onClickBack()
        },
        backLabel = backLabel,
        trailingActions = {
            HigTopBarIconButton(
                iconRes = R.drawable.sym_keyboard_search_rounded,
                contentDescription = "Buscar",
                onClick = { setShowSearch(!showSearch) }
            )
        },
        headerExtra = {
            AnimatedVisibility(visible = showSearch) {
                HigSearchField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = "Buscar ajustes…",
                    focusRequester = focusRequester,
                    showCancel = true,
                    onCancel = { setShowSearch(false) },
                    modifier = Modifier.padding(horizontal = HigTokens.ScreenMargin, vertical = 8.dp)
                )
            }
        }
    ) {
        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyLarge) {
            if (searchText.text.isBlank()) {
                if (content != null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!showSearch) {
                            HigLargeTitleHeader(
                                title = title,
                                scrollState = scrollState,
                                modifier = Modifier.padding(
                                    start = HigTokens.ScreenMargin,
                                    end = HigTokens.ScreenMargin,
                                    top = 6.dp,
                                    bottom = 12.dp
                                )
                            )
                        }
                        content()
                    }
                } else {
                    val groups = remember(settings) { groupSettingsIntoSections(settings) }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = HigTokens.ScreenMargin),
                        verticalArrangement = Arrangement.spacedBy(HigTokens.SectionGap)
                    ) {
                        HigLargeTitleHeader(
                            title = title,
                            scrollState = scrollState,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        groups.forEach { group ->
                            val validPrefs = group.keys.mapNotNull { SettingsActivity.settingsContainer[it] }
                            if (validPrefs.isNotEmpty()) {
                                HigInsetGroupedSection(
                                    header = group.headerResId?.let { stringResource(it) }
                                ) {
                                    validPrefs.forEachIndexed { idx, setting ->
                                        setting.Preference()
                                        if (idx < validPrefs.lastIndex) {
                                            HigInsetDivider(hasLeadingIcon = false)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(HigTokens.SectionGap))
                    }
                }
            } else {
                val items = SettingsActivity.settingsContainer.filter(searchText.text)
                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(HigTokens.ScreenMargin)
                    ) {
                        HigInsetGroupedSection(
                            header = "Resultados",
                            footer = "Nenhuma opção encontrada para \"${searchText.text}\"."
                        ) {
                            HigMetricRow(label = "Status", value = "0 resultados")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = HigTokens.ScreenMargin, vertical = 12.dp)
                    ) {
                        item {
                            HigInsetGroupedSection(header = "Resultados (${items.size})") {
                                items.forEachIndexed { idx, setting ->
                                    setting.Preference()
                                    if (idx < items.lastIndex) {
                                        HigInsetDivider(hasLeadingIcon = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T : Any?> SearchScreen(
    onClickBack: () -> Unit,
    title: @Composable () -> Unit,
    filteredItems: (String) -> List<T>,
    itemContent: @Composable (T) -> Unit,
    icon: @Composable (() -> Unit)? = null,
    menu: List<Pair<String, () -> Unit>>? = null,
    content: @Composable (ColumnScope.() -> Unit)? = null,
) {
    var searchText by remember { mutableStateOf(TextFieldValue()) }
    var showSearch by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun setShowSearch(value: Boolean) {
        showSearch = value
        if (!value) searchText = TextFieldValue()
    }

    LaunchedEffect(showSearch) {
        if (showSearch) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    BackHandler {
        if (showSearch || searchText.text.isNotEmpty()) setShowSearch(false)
        else onClickBack()
    }

    HigNavigationScaffold(
        inlineTitle = "",
        scrollState = null,
        onClickBack = {
            if (showSearch) setShowSearch(false)
            else onClickBack()
        },
        backLabel = "T.A.S.K.",
        trailingActions = {
            if (icon == null) {
                HigTopBarIconButton(
                    iconRes = R.drawable.sym_keyboard_search_rounded,
                    contentDescription = "Buscar",
                    onClick = { setShowSearch(!showSearch) }
                )
            } else {
                icon()
            }
            if (menu != null) {
                Box {
                    var showMenu by remember { mutableStateOf(false) }
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_left),
                            contentDescription = "Menu",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.rotate(-90f)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        menu.forEach {
                            DropdownMenuItem(
                                text = { Text(it.first) },
                                onClick = { showMenu = false; it.second() }
                            )
                        }
                    }
                }
            }
        },
        headerExtra = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = HigTokens.ScreenMargin, vertical = 6.dp)
            ) {
                CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.headlineMedium) {
                    title()
                }
            }
            AnimatedVisibility(visible = showSearch) {
                HigSearchField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = "Buscar ajustes…",
                    focusRequester = focusRequester,
                    showCancel = true,
                    onCancel = { setShowSearch(false) },
                    modifier = Modifier.padding(horizontal = HigTokens.ScreenMargin, vertical = 8.dp)
                )
            }
        }
    ) {
        CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyLarge) {
            if (searchText.text.isBlank() && content != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            } else {
                val items = filteredItems(searchText.text)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = HigTokens.ScreenMargin, vertical = 12.dp)
                ) {
                    itemsIndexed(items) { idx, item ->
                        itemContent(item)
                        if (idx < items.lastIndex) {
                            HigInsetDivider(hasLeadingIcon = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpandableSearchField(
    expanded: Boolean,
    onDismiss: () -> Unit,
    search: TextFieldValue,
    onSearchChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    colors: TextFieldColors = TextFieldDefaults.colors(),
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(expanded) {
        if (expanded) runCatching { focusRequester.requestFocus() }
    }
    AnimatedVisibility(visible = expanded, modifier = Modifier.fillMaxWidth()) {
        HigSearchField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = "Buscar ajustes…",
            focusRequester = focusRequester,
            showCancel = true,
            onCancel = onDismiss,
            modifier = modifier
        )
    }
}
