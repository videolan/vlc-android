/*
 * ************************************************************************
 *  PaginatedLazyColumn.kt
 * *************************************************************************
 * Copyright © 2025 VLC authors and VideoLAN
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

package org.videolan.television.ui.compose.composable.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import org.videolan.medialibrary.media.MediaLibraryItem
import org.videolan.television.ui.compose.utils.TvGridBringIntoViewSpec

/**
 * A [FocusRequester] registered in [registry] with [key] while the caller is in the composition.
 * The registry then only contains the requesters of the composed items, which can be safely focused.
 */
@Composable
fun rememberRegisteredFocusRequester(registry: MutableMap<String, FocusRequester>, key: String): FocusRequester {
    val requester = remember { FocusRequester() }
    DisposableEffect(key) {
        registry[key] = requester
        onDispose { if (registry[key] === requester) registry.remove(key) }
    }
    return requester
}

/**
 * Stable key of an item. Ids are only unique per type (e.g. a video group and a video can share an id).
 */
private fun getItemKey(item: MediaLibraryItem): String {
    return if (item.id != 0L) {
        "${item.itemType}_${item.id}"
    } else {
        "0_${item.itemType}_${System.identityHashCode(item)}"
    }
}

/**
 * Paginated lazy grid
 *
 * @param modifier Modifier for the lazy grid
 * @param listState [LazyGridState] for the lazy grid
 * @param items List of items to display
 * @param refreshVersion Version counter to force recomposition
 * @param verticalArrangement Arrangement for the lazy grid
 * @param horizontalArrangement Arrangement for the lazy grid
 * @param contentPadding PaddingValues for the lazy grid
 * @param loaderAspectRatio Aspect ratio for the loader
 * @param content Composable to render each item
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PaginatedGrid(
    modifier: Modifier = Modifier,
    listState: LazyGridState,
    verticalArrangement: Arrangement.HorizontalOrVertical,
    horizontalArrangement: Arrangement.HorizontalOrVertical,
    contentPadding: PaddingValues,
    columns: GridCells = GridCells.Adaptive(150.dp),
    loaderAspectRatio: Float = 1f,
    items: LazyPagingItems<out MediaLibraryItem>,
    refreshVersion: Int = 0,
    appendPlaceholder: @Composable () -> Unit = {
        VideoItemPlaceholder(
            inCard = true,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(loaderAspectRatio)
        )
    },
    content: @Composable (item: MediaLibraryItem, index: Int,  modifier: Modifier) -> Unit
) {
    val focusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var lastFocusedItemKey by rememberSaveable { mutableStateOf("") }
    var focusRestored by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(items.loadState.refresh) {
        if (items.loadState.refresh is LoadState.Loading) {
            focusRestored = false
        }
    }
    val isRefreshing = items.loadState.refresh is LoadState.Loading

    CompositionLocalProvider(LocalBringIntoViewSpec provides TvGridBringIntoViewSpec) {
        LazyVerticalGrid(
            columns = columns,
            modifier = modifier
                .focusGroup()
                .focusProperties {
                    onEnter = {
                        if (lastFocusedItemKey.isNotEmpty()) {
                            focusRequesters[lastFocusedItemKey]?.requestFocus()
                        }
                    }
                },
            verticalArrangement = verticalArrangement,
            horizontalArrangement = horizontalArrangement,
            contentPadding = contentPadding,
            state = listState
        ) {
            items(
                count = items.itemCount,
                key = items.itemKey { getItemKey(it) },
                contentType = items.itemContentType { it.itemType }
            ) { index ->
                items[index]?.let { video ->
                    val itemKey = getItemKey(video)
                    val requester = rememberRegisteredFocusRequester(focusRequesters, itemKey)

                    if (!focusRestored && itemKey == lastFocusedItemKey && !isRefreshing) {
                        LaunchedEffect(itemKey) {
                            requester.requestFocus()
                            focusRestored = true
                        }
                    }

                    content(
                        video, index, Modifier
                            .onFocusChanged {
                                if (it.isFocused) {
                                    lastFocusedItemKey = itemKey
                                    focusRestored = true
                                }
                            }
                            .focusRequester(requester))
                } ?: appendPlaceholder()
            }

            if (items.loadState.append == LoadState.Loading) {
                item {
                    appendPlaceholder()
                }
            }
        }
    }
}

/**
 * Paginated lazy list
 *
 * @param modifier Modifier for the lazy list
 * @param listState [LazyListState] for the lazy list
 * @param items List of items to display
 * @param refreshVersion Version counter to force recomposition
 * @param verticalArrangement Arrangement for the lazy list
 * @param contentPadding PaddingValues for the lazy list
 * @param loaderAspectRatio Aspect ratio for the loader
 * @param content Composable to render each item
 */
@Composable
fun PaginatedList(
    modifier: Modifier = Modifier,
    listState: LazyListState,
    verticalArrangement: Arrangement.HorizontalOrVertical,
    contentPadding: PaddingValues,
    items: LazyPagingItems<out MediaLibraryItem>,
    refreshVersion: Int = 0,
    appendPlaceholder: @Composable () -> Unit = {
        VideoItemPlaceholder(
            inCard = false,
            modifier = Modifier
                .padding(bottom = 16.dp)
                .fillMaxWidth()
        )
    },
    content: @Composable (item: MediaLibraryItem, index: Int, modifier: Modifier) -> Unit
) {
    val focusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var lastFocusedItemKey by rememberSaveable { mutableStateOf("") }
    var focusRestored by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(items.loadState.refresh) {
        if (items.loadState.refresh is LoadState.Loading) {
            focusRestored = false
        }
    }
    val isRefreshing = items.loadState.refresh is LoadState.Loading

    LazyColumn(
        modifier = modifier
            .focusGroup()
            .focusProperties {
                onEnter = {
                    if (lastFocusedItemKey.isNotEmpty()) {
                        focusRequesters[lastFocusedItemKey]?.requestFocus()
                    }
                }
            },
        verticalArrangement = verticalArrangement,
        contentPadding = contentPadding,
        state = listState
    ) {
        items(
            count = items.itemCount,
            key = items.itemKey { getItemKey(it) },
            contentType = items.itemContentType { it.itemType }
        ) { index ->
            items[index]?.let { video ->
                val itemKey = getItemKey(video)
                val requester = rememberRegisteredFocusRequester(focusRequesters, itemKey)

                if (!focusRestored && itemKey == lastFocusedItemKey && !isRefreshing) {
                    LaunchedEffect(itemKey) {
                        requester.requestFocus()
                        focusRestored = true
                    }
                }

                content(
                    video, index, Modifier
                        .onFocusChanged {
                            if (it.isFocused) {
                                lastFocusedItemKey = itemKey
                                focusRestored = true
                            }
                        }
                        .focusRequester(requester))
            } ?: appendPlaceholder()
        }

        if (items.loadState.append == LoadState.Loading) {
            item {
                appendPlaceholder()
            }
        }
    }
}
