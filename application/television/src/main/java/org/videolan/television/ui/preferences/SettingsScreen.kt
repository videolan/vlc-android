/*
 * ************************************************************************
 *  SettingsScreen.kt
 * *************************************************************************
 * Copyright © 2026 VLC authors and VideoLAN
 * Author: Nicolas POMEPUY
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 * **************************************************************************
 *
 *
 */

package org.videolan.television.ui.preferences

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.videolan.television.ui.compose.composable.components.rememberRegisteredFocusRequester
import org.videolan.television.ui.compose.theme.VlcTVSettingsTheme
import org.videolan.vlc.R

/**
 * CompositionLocal to provide a [SettingsProvider] down the UI tree.
 */
val LocalSettingsProvider = staticCompositionLocalOf<SettingsProvider> {
    error("No SettingsProvider provided")
}

/**
 * Main screen for TV settings, implementing a two-pane layout (Sidebar + Detail).
 *
 * @param viewModel The [SettingsViewModel] managing the settings state.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val provider = viewModel as SettingsProvider

    CompositionLocalProvider(LocalSettingsProvider provides provider) {
        SettingsScreenContent()
    }
}

/**
 * Internal content for the settings screen.
 */
@Composable
private fun SettingsScreenContent() {
    val context = LocalContext.current

    val detailFocusRequester = remember { FocusRequester() }
    val selectedCategoryFocusRequester = remember { FocusRequester() }
    var isDetailFocused by remember { mutableStateOf(false) }

    // Intercept Back button when focus is in the detail pane
    BackHandler(enabled = isDetailFocused) {
        selectedCategoryFocusRequester.requestFocus()
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sidebar (Left Pane)
        SettingsSidebar(
            onCategoryAction = { detailFocusRequester.requestFocus() },
            selectedCategoryFocusRequester = selectedCategoryFocusRequester,
            detailFocusRequester = detailFocusRequester,
            modifier = Modifier
                .width(320.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface) // Use surface for sidebar background
                .padding(
                    bottom = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_vertical)
                )
        )

        // Detail (Right Pane)
        SettingsDetail(
            onFocusChanged = { isDetailFocused = it },
            focusRequester = detailFocusRequester,
            sidebarRecallFocusRequester = selectedCategoryFocusRequester,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(
                    end = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_horizontal),
                    bottom = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_vertical),
                    start = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_horizontal)
                )
        )
    }
}

@Composable
fun SettingsSidebar(
    onCategoryAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    selectedCategoryFocusRequester: FocusRequester = remember { FocusRequester() },
    detailFocusRequester: FocusRequester? = null
) {
    val provider = LocalSettingsProvider.current
    val categories by provider.categories.collectAsStateWithLifecycle()
    val selectedCategory by provider.selectedCategory.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    var initialFocusDone by remember { mutableStateOf(false) }
    // Only the user moving in the sidebar selects the focused category. The other focus moves
    // (initial focus, focused item removed during a navigation, back from the detail) must not.
    var userNavigation by remember { mutableStateOf(false) }

    // Sync scroll when the selected category changes externally (e.g., via search or a deep link)
    LaunchedEffect(selectedCategory) {
        selectedCategory?.let { sel ->
            val index = categories.indexOfFirst { it.title == sel.title }
            if (index != -1) {
                listState.scrollToItem(index)
                if (!initialFocusDone) {
                    // The requester is only attached once the item is composed
                    snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.index == index } }.first { it }
                    // A pending item focus means the detail pane takes the focus
                    if (provider.pendingFocusKey.value == null) selectedCategoryFocusRequester.requestFocus()
                    initialFocusDone = true
                }
            }
        }
    }

    Column(modifier = modifier) {
        Text(
            text = stringResource(id = org.videolan.television.R.string.preferences),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, bottom = 24.dp, top = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_vertical))
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown && (it.key == Key.DirectionUp || it.key == Key.DirectionDown)) userNavigation = true
                    false
                }
                .onFocusChanged { if (!it.hasFocus) userNavigation = false },
            contentPadding = PaddingValues(horizontal = 24.dp)
        ) {
            items(categories, key = { it.title }) { category ->
                val isSelected = category.title == selectedCategory?.title
                val itemFocusRequester = remember { FocusRequester() }
                
                CategoryItem(
                    category = category,
                    isSelected = isSelected,
                    onSelected = {
                        if (userNavigation) provider.selectCategory(category)
                    },
                    onAction = {
                        provider.selectCategory(category)
                        onCategoryAction()
                    },
                    focusRequester = if (isSelected) selectedCategoryFocusRequester else itemFocusRequester,
                    modifier = Modifier.focusProperties { 
                        detailFocusRequester?.let { right = it }
                    }
                )
            }
        }
    }
}

@Composable
fun SettingsDetail(
    modifier: Modifier = Modifier,
    onFocusChanged: (Boolean) -> Unit = {},
    focusRequester: FocusRequester,
    sidebarRecallFocusRequester: FocusRequester? = null
) {
    val provider = LocalSettingsProvider.current
    val category by provider.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by provider.searchQuery.collectAsStateWithLifecycle()
    val searchResults by provider.searchResults.collectAsStateWithLifecycle()
    val pendingFocusKey by provider.pendingFocusKey.collectAsStateWithLifecycle()

    var detailPaneHasFocus by remember { mutableStateOf(false) }

    // Track the last focused item key for each category
    val lastFocusedItemPerCategory = remember { mutableMapOf<Int, String?>() }
    val listState = rememberLazyListState()
    // Focus requesters of the composed items
    val itemFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }

    // Handle scrolling to the target item when navigation happens
    LaunchedEffect(category?.title, pendingFocusKey) {
        val currentCategory = category
        if (currentCategory != null) {
            val target = pendingFocusKey
            if (target != null) {
                val index = currentCategory.items.indexOfFirst { it.key == target }
                if (index != -1) {
                    listState.scrollToItem(index)
                    // The requester is only attached once the item is composed
                    val requester = snapshotFlow { itemFocusRequesters[target] }.filterNotNull().first()
                    withFrameNanos { }
                    requester.requestFocus()
                }
                // Consumed even if the focus failed (e.g. touch mode): a pending key blocks the sidebar
                provider.consumeFocusKey()
            }
        }
    }

    // A category selected from the sidebar starts at the top. Not when navigating to one of its items.
    LaunchedEffect(category?.title) {
        val currentCategory = category ?: return@LaunchedEffect
        if (provider.pendingFocusKey.value == null && !detailPaneHasFocus) {
            listState.scrollToItem(0)
            // Reset the memory for this category since we are resetting its scroll to the top
            lastFocusedItemPerCategory.remove(currentCategory.title)
        }
    }

    Column(
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                detailPaneHasFocus = state.hasFocus
                onFocusChanged(detailPaneHasFocus)
            }
    ) {
        val context = LocalContext.current
        LaunchedEffect(detailPaneHasFocus) {
            if (detailPaneHasFocus) {
                provider.onDetailFocused(context)
            }
        }

        val currentCategory = category
        if (currentCategory != null) {
            val categoryId = currentCategory.title
            val firstFocusableKey = remember(currentCategory) { 
                currentCategory.items.firstOrNull { it !is SettingItem.Header }?.key 
            }

            Row(
                modifier = Modifier.padding(top = dimensionResource(id = org.videolan.resources.R.dimen.tv_overscan_vertical)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                currentCategory.icon?.let { iconRes ->
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                }
                Text(
                    text = stringResource(id = currentCategory.title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            if (currentCategory.title == R.string.search) {
                val searchFocusRequester = remember { FocusRequester() }
                SearchPane(
                    query = searchQuery,
                    results = searchResults,
                    onQueryChanged = { provider.setSearchQuery(it) },
                    onResultClick = { provider.init(it) },
                    focusRequester = searchFocusRequester,
                    modifier = Modifier.focusProperties { 
                        sidebarRecallFocusRequester?.let { left = it }
                    }
                )

                // Redirect focus to search input when detail pane gains focus
                LaunchedEffect(detailPaneHasFocus) {
                    if (detailPaneHasFocus) {
                        searchFocusRequester.requestFocus()
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(currentCategory.items, key = { it.key }) { item ->
                        val isEnabled = provider.isEnabled(item)
                        val isHeader = item is SettingItem.Header
                        val itemFocusRequester = rememberRegisteredFocusRequester(itemFocusRequesters, item.key)

                        val itemModifier = Modifier
                            .onFocusChanged { state ->
                                if (state.hasFocus) {
                                    lastFocusedItemPerCategory[categoryId] = item.key
                                }
                            }
                            .focusProperties { 
                                sidebarRecallFocusRequester?.let { left = it }
                            }
                            .focusRequester(itemFocusRequester)

                        SettingItemContent(
                            item = item,
                            provider = provider,
                            modifier = itemModifier
                        )

                        // When the detail pane receives focus (e.g. via DPAD RIGHT from sidebar),
                        // redirect it to the last focused item in this category.
                        // A pending navigation focuses its own target.
                        LaunchedEffect(detailPaneHasFocus, category?.title, pendingFocusKey) {
                            if (detailPaneHasFocus && !isHeader && isEnabled && pendingFocusKey == null) {
                                val lastKey = lastFocusedItemPerCategory[categoryId]
                                if (lastKey == item.key || (lastKey == null && item.key == firstFocusableKey)) {
                                    itemFocusRequester.requestFocus()
                                }
                            }
                        }

                        if (!isHeader) Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Preview(device = "id:tv_1080p")
@Composable
private fun SettingsScreenPreview() {
    val categories = listOf(
        SettingCategory(R.string.video_prefs_category, listOf(
            SettingItem.Toggle("video_toggle", R.string.auto_rescan, R.string.auto_rescan_summary),
            SettingItem.Action("video_action", R.string.medialibrary_directories, R.string.directories_summary)
        ), R.drawable.ic_pref_video),
        SettingCategory(R.string.audio_prefs_category, emptyList(), R.drawable.ic_pref_audio)
    )
    
    VlcTVSettingsTheme {
        CompositionLocalProvider(LocalSettingsProvider provides MockSettingsProvider(categories)) {
            SettingsScreenContent()
        }
    }
}
