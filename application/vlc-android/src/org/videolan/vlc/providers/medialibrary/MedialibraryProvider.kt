/*****************************************************************************
 * MedialibraryProvider.kt
 *****************************************************************************
 * Copyright © 2019 VLC authors and VideoLAN
 *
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
 *****************************************************************************/

package org.videolan.vlc.providers.medialibrary

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.paging.Config
import androidx.paging.DataSource
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.PositionalDataSource
import androidx.paging.cachedIn
import androidx.paging.toLiveData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.videolan.medialibrary.interfaces.Medialibrary
import org.videolan.medialibrary.interfaces.media.MediaWrapper
import org.videolan.medialibrary.media.MediaLibraryItem
import org.videolan.resources.MEDIALIBRARY_PAGE_SIZE
import org.videolan.resources.util.HeaderProvider
import org.videolan.resources.util.waitForML
import org.videolan.tools.Settings
import org.videolan.vlc.PlaybackService
import org.videolan.vlc.media.MediaUtils
import org.videolan.vlc.util.ModelsHelper
import org.videolan.vlc.util.Permissions
import org.videolan.vlc.util.SortModule
import org.videolan.vlc.viewmodels.SortableModel
import kotlin.math.min

private const val TAG = "VLC/MedialibraryProvider"
abstract class MedialibraryProvider<T : MediaLibraryItem>(val context: Context, val model: SortableModel) : HeaderProvider(),
        SortModule
{
    private val settings = Settings.getInstance(context)
    protected val medialibrary = Medialibrary.getInstance()
    private lateinit var dataSource : DataSource<Int, T>
    val loading = MutableLiveData<Boolean>().apply { value = true }
    private var refreshDeferred : CompletableDeferred<Unit>? = null
    var isRefreshing = true
        private set(value) {
            refreshDeferred = if (value) CompletableDeferred()
            else {
                refreshDeferred?.complete(Unit)
                null
            }
            loading.postValue((value || medialibrary.isWorking) && Permissions.canReadStorage(context))
            field = value
        }

    lateinit var pagingSource:MedialibraryPagingSource
    val pager = Pager(PagingConfig(pageSize = MEDIALIBRARY_PAGE_SIZE, initialLoadSize = MEDIALIBRARY_PAGE_SIZE)) {
        pagingSource = MedialibraryPagingSource()
        pagingSource
    }.flow
        .cachedIn(model.viewModelScope)

    open val isVideoPermDependant = false
    open val isAudioPermDependant = false

    protected open val sortKey : String = this.javaClass.simpleName
    var sort = settings.getInt(sortKey, Medialibrary.SORT_DEFAULT)
    var desc = settings.getBoolean("${sortKey}_desc", false)
    var onlyFavorites = settings.getBoolean("${sortKey}_only_favs", false)

    private val pagingConfig = Config(
            pageSize = MEDIALIBRARY_PAGE_SIZE,
            prefetchDistance = MEDIALIBRARY_PAGE_SIZE / 5,
            enablePlaceholders = true,
            initialLoadSizeHint = MEDIALIBRARY_PAGE_SIZE,
            maxSize = MEDIALIBRARY_PAGE_SIZE * 2
    )

    val pagedList by lazy(LazyThreadSafetyMode.NONE) { MLDatasourceFactory().toLiveData(pagingConfig) }

    /**
     * With pagedLists when a list is over the MEDIALIBRARY_SIZE_LIMIT, media over it won't be set.
     * This method forces the initialisation of all items, and then loads the media files.
     * @param context Context
     * @param pageSizeLambda lambda for the case count in 1..MEDIALIBRARY_PAGE_SIZE
     * @param loadLambda lambda to load list to service
     */
    fun loadPagedList(context: Context, pageSizeLambda: (service: PlaybackService) -> List<MediaWrapper>,
                              loadLambda: (list: List<MediaWrapper>, service: PlaybackService) -> Unit) {
        MediaUtils.SuspendDialogCallback(context) { service ->
            val list =  withContext(Dispatchers.IO) {
                when (val count = getTotalCount()) {
                    0 -> listOf()
                    in 1..MEDIALIBRARY_PAGE_SIZE -> pageSizeLambda(service)
                    else -> mutableListOf<MediaWrapper>().apply {
                        var index = 0
                        while (index < count) {
                            val pageCount = min(MEDIALIBRARY_PAGE_SIZE, count - index)
                            val page = getPage(pageCount, index)
                            for (item in page) addAll(item.tracks)
                            index += pageCount
                        }
                    }
                }
            }
            loadLambda(list, service)
        }
    }

    abstract fun getTotalCount(): Int
    abstract fun getPage(loadSize: Int, startposition: Int): Array<T>
    abstract fun getAll(): Array<out T>

    /**
     * Load all the items, page by page. Blocking: call it from a background thread.
     */
    fun loadAll(): List<T> = buildList {
        while (true) {
            val page = getPage(MEDIALIBRARY_PAGE_SIZE, size)
            addAll(page)
            if (page.size < MEDIALIBRARY_PAGE_SIZE) break
        }
    }

    override fun sort(sort: Int) {
        if (canSortBy(sort)) {
            desc = when (this.sort) {
                Medialibrary.SORT_DEFAULT -> sort == Medialibrary.SORT_ALPHA
                sort -> !desc
                else -> false
            }
            this.sort = sort
            refresh()
            settings.edit {
                putInt(sortKey, sort)
                putBoolean("${sortKey}_desc", desc)
            }
        }
    }

    fun saveSort() {
        settings.edit {
            putInt(sortKey, sort)
            putBoolean("${sortKey}_desc", desc)
        }
    }

    fun showOnlyFavs(showOnlyFavs:Boolean) {
        onlyFavorites = showOnlyFavs
        settings.edit {
            putBoolean("${sortKey}_only_favs", onlyFavorites)
        }
    }

    suspend fun awaitRefresh() {
        refresh()
        refreshDeferred?.await()
    }

    fun checkPermissions() = (isVideoPermDependant && !Permissions.canReadVideos(context)) ||
            (isAudioPermDependant && !Permissions.canReadAudios(context))

    fun refresh(): Boolean {
        if ((isRefreshing && medialibrary.isWorking) || !medialibrary.isStarted || (!this::dataSource.isInitialized && !this::pagingSource.isInitialized)) return false
        if (checkPermissions()) {
            loading.postValue(false)
            return false
        }
        privateHeaders.clear()
        if (::dataSource.isInitialized && !dataSource.isInvalid) {
            isRefreshing = true
            dataSource.invalidate()
        }
        if (::pagingSource.isInitialized && !pagingSource.invalid) {
            isRefreshing = true
            pagingSource.invalidate()
        }
        return true
    }

    fun isEmpty() = pagedList.value.isNullOrEmpty()

    fun completeHeaders(list: Array<T>, startposition: Int) {
        for ((position, item) in list.withIndex()) {
            val previous = when {
                position > 0 -> list[position - 1]
                startposition > 0 -> pagedList.value?.getOrNull(startposition + position - 1)
                else -> null
            }
            ModelsHelper.getHeader(context, sort, item, previous)?.let {
                privateHeaders.put(startposition + position, it)
            }
        }
        (liveHeaders as MutableLiveData).postValue(privateHeaders.clone())
    }

    inner class MLDataSource : PositionalDataSource<T>() {

        override fun loadInitial(params: LoadInitialParams, callback: LoadInitialCallback<T>) {
            if (checkPermissions()) {
                loading.postValue(false)
                return callback.onResult(emptyList(), 0, 0)
            }
            val page = getPage(params.requestedLoadSize, params.requestedStartPosition)
            val count = if (page.size < params.requestedLoadSize) page.size else getTotalCount()
            try {
                callback.onResult(page.toList(), params.requestedStartPosition, count)
            } catch (e: IllegalArgumentException) {}
            isRefreshing = !medialibrary.isStarted
        }

        override fun loadRange(params: LoadRangeParams, callback: LoadRangeCallback<T>) {
            val result = getPage(params.loadSize, params.startPosition).toList()
            callback.onResult(result)
        }
    }

    inner class MLDatasourceFactory : DataSource.Factory<Int, T>() {
        override fun create() = MLDataSource().also { dataSource = it }
    }

    /**
     * Paging 3 source. Keys are page indexes: page `n` holds the items from `n * MEDIALIBRARY_PAGE_SIZE`.
     */
    inner class MedialibraryPagingSource() : PagingSource<Int, T>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
            if (checkPermissions()) {
                loading.postValue(false)
                return LoadResult.Page(data = emptyList(), prevKey = null, nextKey = null)
            }
            return try {
                val pageIndex = params.key ?: 0
                val page = withContext(Dispatchers.IO) {
                    waitForML()
                    getPage(MEDIALIBRARY_PAGE_SIZE, pageIndex * MEDIALIBRARY_PAGE_SIZE)
                }
                LoadResult.Page(
                    data = page.toList(),
                    prevKey = if (pageIndex > 0) pageIndex - 1 else null,
                    nextKey = if (page.size < MEDIALIBRARY_PAGE_SIZE) null else pageIndex + 1,
                    itemsBefore = pageIndex * MEDIALIBRARY_PAGE_SIZE
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, e.message, e)
                LoadResult.Error(e)
            } finally {
                if (params is LoadParams.Refresh) isRefreshing = !medialibrary.isStarted
            }
        }

        override fun getRefreshKey(state: PagingState<Int, T>): Int? {
            // Reload the page containing the last accessed item
            return state.anchorPosition?.let { it / MEDIALIBRARY_PAGE_SIZE }
        }
    }
}