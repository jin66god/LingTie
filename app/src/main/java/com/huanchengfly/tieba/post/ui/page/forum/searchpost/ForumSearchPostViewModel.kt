package com.huanchengfly.tieba.post.ui.page.forum.searchpost

import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.utils.DatabaseUtil
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.SearchThreadBean
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.arch.BaseViewModel
import com.huanchengfly.tieba.post.arch.CommonUiEvent
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.PartialChange
import com.huanchengfly.tieba.post.arch.PartialChangeProducer
import com.huanchengfly.tieba.post.arch.UiEvent
import com.huanchengfly.tieba.post.arch.UiIntent
import com.huanchengfly.tieba.post.arch.UiState
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.models.database.SearchPostHistory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

private const val SEARCH_PAGE_SIZE = 20
private const val TIME_SORT_BATCH_PAGES = 3

@HiltViewModel
class ForumSearchPostViewModel @Inject constructor() :
    BaseViewModel<ForumSearchPostUiIntent, ForumSearchPostPartialChange, ForumSearchPostUiState, UiEvent>() {
    override fun createInitialState(): ForumSearchPostUiState = ForumSearchPostUiState()

    override fun createPartialChangeProducer(): PartialChangeProducer<ForumSearchPostUiIntent, ForumSearchPostPartialChange, ForumSearchPostUiState> =
        ForumSearchPostPartialChangeProducer

    override fun dispatchEvent(partialChange: ForumSearchPostPartialChange): UiEvent? =
        when (partialChange) {
            is ForumSearchPostPartialChange.DeleteHistory.Failure -> CommonUiEvent.Toast(
                App.INSTANCE.getString(
                    R.string.toast_delete_failure,
                    partialChange.error.getErrorMessage()
                )
            )

            is ForumSearchPostPartialChange.ClearHistory.Success -> CommonUiEvent.Toast(
                App.INSTANCE.getString(R.string.toast_clear_success)
            )

            is ForumSearchPostPartialChange.ClearHistory.Failure -> CommonUiEvent.Toast(
                App.INSTANCE.getString(
                    R.string.toast_clear_failure,
                    partialChange.error.getErrorMessage()
                )
            )

            else -> null
        }

    private object ForumSearchPostPartialChangeProducer :
        PartialChangeProducer<ForumSearchPostUiIntent, ForumSearchPostPartialChange, ForumSearchPostUiState> {
        @OptIn(ExperimentalCoroutinesApi::class)
        override fun toPartialChangeFlow(intentFlow: Flow<ForumSearchPostUiIntent>): Flow<ForumSearchPostPartialChange> =
            merge(
                intentFlow.filterIsInstance<ForumSearchPostUiIntent.Init>()
                    .flatMapConcat { produceInitPartialChange() },
                intentFlow.filterIsInstance<ForumSearchPostUiIntent.Refresh>()
                    .flatMapConcat { it.producePartialChange() },
                intentFlow.filterIsInstance<ForumSearchPostUiIntent.LoadMore>()
                    .flatMapConcat { it.producePartialChange() },
                intentFlow.filterIsInstance<ForumSearchPostUiIntent.DeleteHistory>()
                    .flatMapConcat { it.producePartialChange() },
                intentFlow.filterIsInstance<ForumSearchPostUiIntent.ClearHistory>()
                    .flatMapConcat { produceClearHistoryPartialChange() },
            )

        private fun produceInitPartialChange(): Flow<ForumSearchPostPartialChange.Init> =
            flow<ForumSearchPostPartialChange.Init> {
                val searchHistories = DatabaseUtil.getAllSearchPostHistories()
                emit(ForumSearchPostPartialChange.Init.Success(searchHistories))
            }.catch {
                emit(ForumSearchPostPartialChange.Init.Failure(it))
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun ForumSearchPostUiIntent.Refresh.producePartialChange(): Flow<ForumSearchPostPartialChange.Refresh> =
            flow {
                val trimmedKeyword = keyword.trim()
                if (trimmedKeyword.isBlank()) return@flow
                DatabaseUtil.saveSearchPostHistory(trimmedKeyword, forumName)
                emit(
                    ForumSearchPostPartialChange.Refresh.Start(
                        keyword,
                        forumName,
                        sortType,
                        filterType
                    )
                )
                val batch = fetchBatch(
                    keyword = trimmedKeyword,
                    forumName = forumName,
                    forumId = forumId,
                    sortType = sortType,
                    filterType = filterType,
                    startPage = 1,
                    maxPages = timeSortBatchPages(sortType),
                )
                emit(
                    ForumSearchPostPartialChange.Refresh.Success(
                        keyword = keyword,
                        data = batch.posts.toImmutableList(),
                        hasMore = batch.hasMore,
                        sortType = sortType,
                        filterType = filterType,
                        page = batch.lastPage,
                    )
                )
            }
                .catch { emit(ForumSearchPostPartialChange.Refresh.Failure(it)) }
                .flowOn(Dispatchers.IO)

        private fun ForumSearchPostUiIntent.LoadMore.producePartialChange(): Flow<ForumSearchPostPartialChange.LoadMore> =
            flow {
                emit(ForumSearchPostPartialChange.LoadMore.Start)
                val batch = fetchBatch(
                    keyword = keyword.trim(),
                    forumName = forumName,
                    forumId = forumId,
                    sortType = sortType,
                    filterType = filterType,
                    startPage = page + 1,
                    maxPages = timeSortBatchPages(sortType),
                )
                emit(
                    ForumSearchPostPartialChange.LoadMore.Success(
                        keyword = keyword,
                        data = batch.posts.toImmutableList(),
                        hasMore = batch.hasMore,
                        page = batch.lastPage,
                        sortType = sortType,
                        filterType = filterType,
                    )
                )
            }
                .catch { emit(ForumSearchPostPartialChange.LoadMore.Failure(it)) }
                .flowOn(Dispatchers.IO)

        private fun timeSortBatchPages(sortType: Int): Int =
            if (sortType == ForumSearchPostSortType.NEWEST) TIME_SORT_BATCH_PAGES else 1

        private suspend fun fetchPage(
            keyword: String,
            forumName: String,
            forumId: Long,
            sortType: Int,
            filterType: Int,
            page: Int,
        ): SearchThreadBean =
            TiebaApi.getInstance()
                .searchPostFlow(keyword, forumName, forumId, sortType, filterType, page, SEARCH_PAGE_SIZE)
                .first()

        private data class PageBatch(
            val posts: List<SearchThreadBean.ThreadInfoBean>,
            val lastPage: Int,
            val hasMore: Boolean,
        )

        /**
         * 时间倒序模式下：底层改用相关性排序（st=2）连续取多页，再由上层按时间重排。
         * 原因：吧内搜索 st=1 的检索池很小且 has_more 常假 0（实测词如「攻略」只有十几条）。
         */
        private suspend fun fetchBatch(
            keyword: String,
            forumName: String,
            forumId: Long,
            sortType: Int,
            filterType: Int,
            startPage: Int,
            maxPages: Int,
        ): PageBatch {
            val effectiveSortType = effectiveSortType(sortType)
            val posts = mutableListOf<SearchThreadBean.ThreadInfoBean>()
            val seenPids = mutableSetOf<String>()
            var lastPage = startPage
            var hasMore = false
            for (page in startPage until startPage + maxPages) {
                val data = fetchPage(
                    keyword = keyword,
                    forumName = forumName,
                    forumId = forumId,
                    sortType = effectiveSortType,
                    filterType = filterType,
                    page = page,
                ).data
                lastPage = page
                val list = data.postList
                // has_more 不能单独作为终止条件（服务端会假 0），本页满页时仍允许再翻
                hasMore = data.hasMore == 1 || list.size >= SEARCH_PAGE_SIZE
                if (list.isEmpty()) break
                val newCount = list.count { seenPids.add(it.pid) }
                posts += list
                if (newCount == 0) break
            }
            return PageBatch(
                posts = posts.distinctBy { it.pid },
                lastPage = lastPage,
                hasMore = hasMore,
            )
        }

        private fun effectiveSortType(sortType: Int): Int =
            if (sortType == ForumSearchPostSortType.NEWEST) {
                ForumSearchPostSortType.RELATIVE
            } else {
                sortType
            }

        private fun ForumSearchPostUiIntent.DeleteHistory.producePartialChange(): Flow<ForumSearchPostPartialChange.DeleteHistory> =
            flow<ForumSearchPostPartialChange.DeleteHistory> {
                DatabaseUtil.deleteSearchPostHistory(id)
                emit(ForumSearchPostPartialChange.DeleteHistory.Success(id))
            }.catch {
                emit(ForumSearchPostPartialChange.DeleteHistory.Failure(it))
            }

        private fun produceClearHistoryPartialChange(): Flow<ForumSearchPostPartialChange.ClearHistory> =
            flow<ForumSearchPostPartialChange.ClearHistory> {
                DatabaseUtil.clearSearchPostHistory()
                emit(ForumSearchPostPartialChange.ClearHistory.Success)
            }.catch {
                emit(ForumSearchPostPartialChange.ClearHistory.Failure(it))
            }
    }
}

sealed interface ForumSearchPostUiIntent : UiIntent {
    data object Init : ForumSearchPostUiIntent

    data class Refresh(
        val keyword: String,
        val forumName: String,
        val forumId: Long,
        val sortType: Int,
        val filterType: Int,
    ) : ForumSearchPostUiIntent

    data class LoadMore(
        val keyword: String,
        val forumName: String,
        val forumId: Long,
        val page: Int,
        val sortType: Int,
        val filterType: Int,
    ) : ForumSearchPostUiIntent

    data class DeleteHistory(val id: Long) : ForumSearchPostUiIntent

    data object ClearHistory : ForumSearchPostUiIntent
}

sealed interface ForumSearchPostPartialChange : PartialChange<ForumSearchPostUiState> {
    sealed class Init : ForumSearchPostPartialChange {
        override fun reduce(oldState: ForumSearchPostUiState): ForumSearchPostUiState =
            when (this) {
                is Success -> oldState.copy(
                    searchHistories = searchHistories.toImmutableList()
                )

                is Failure -> oldState
            }

        data class Success(
            val searchHistories: List<SearchPostHistory>,
        ) : Init()

        data class Failure(
            val error: Throwable,
        ) : Init()
    }

    sealed class Refresh : ForumSearchPostPartialChange {
        override fun reduce(oldState: ForumSearchPostUiState): ForumSearchPostUiState =
            when (this) {
                is Start -> {
                    val newSearchHistories = (oldState.searchHistories
                        .filterNot { it.content == keyword } + SearchPostHistory(
                        content = keyword,
                        forumName = forumName
                    ))
                        .sortedByDescending { it.timestamp }
                    oldState.copy(
                        isRefreshing = true,
                        isLoadingMore = false,
                        error = null,
                        searchHistories = newSearchHistories.toImmutableList(),
                        keyword = keyword,
                        sortType = sortType,
                        filterType = filterType,
                    )
                }

                is Success -> oldState.copy(
                    isRefreshing = false,
                    isLoadingMore = false,
                    error = null,
                    currentPage = page,
                    hasMore = hasMore,
                    keyword = keyword,
                    data = if (sortType == ForumSearchPostSortType.NEWEST) {
                        data.sortedByDescending { it.time.toLongOrNull() ?: 0L }.toImmutableList()
                    } else {
                        data
                    },
                    sortType = sortType,
                    filterType = filterType,
                )

                is Failure -> oldState.copy(
                    isRefreshing = false,
                    isLoadingMore = false,
                    error = error.wrapImmutable()
                )
            }

        data class Start(
            val keyword: String,
            val forumName: String,
            val sortType: Int,
            val filterType: Int,
        ) : Refresh()

        data class Success(
            val keyword: String,
            val data: ImmutableList<SearchThreadBean.ThreadInfoBean>,
            val hasMore: Boolean,
            val sortType: Int,
            val filterType: Int,
            val page: Int = 1,
        ) : Refresh()

        data class Failure(
            val error: Throwable,
        ) : Refresh()
    }

    sealed class LoadMore : ForumSearchPostPartialChange {
        override fun reduce(oldState: ForumSearchPostUiState): ForumSearchPostUiState =
            when (this) {
                is Start -> oldState.copy(
                    isRefreshing = false,
                    isLoadingMore = true,
                    error = null,
                )

                is Success -> {
                    val merged = (oldState.data + data).distinctBy { it.pid }
                    val sorted = if (sortType == ForumSearchPostSortType.NEWEST) {
                        merged.sortedByDescending { it.time.toLongOrNull() ?: 0L }
                    } else {
                        merged
                    }
                    oldState.copy(
                        isRefreshing = false,
                        isLoadingMore = false,
                        error = null,
                        currentPage = page,
                        hasMore = hasMore && sorted.size > oldState.data.size,
                        data = sorted.toImmutableList(),
                    )
                }

                is Failure -> oldState.copy(
                    isRefreshing = false,
                    isLoadingMore = false,
                    error = error.wrapImmutable()
                )
            }

        data object Start : LoadMore()

        data class Success(
            val keyword: String,
            val data: ImmutableList<SearchThreadBean.ThreadInfoBean>,
            val hasMore: Boolean,
            val page: Int,
            val sortType: Int,
            val filterType: Int,
        ) : LoadMore()

        data class Failure(
            val error: Throwable,
        ) : LoadMore()
    }

    sealed class DeleteHistory : ForumSearchPostPartialChange {
        override fun reduce(oldState: ForumSearchPostUiState): ForumSearchPostUiState =
            when (this) {
                is Success -> oldState.copy(
                    searchHistories = oldState.searchHistories.filterNot { it.id == id }
                        .toImmutableList()
                )

                is Failure -> oldState
            }

        data class Success(val id: Long) : DeleteHistory()

        data class Failure(
            val error: Throwable,
        ) : DeleteHistory()
    }

    sealed class ClearHistory : ForumSearchPostPartialChange {
        override fun reduce(oldState: ForumSearchPostUiState): ForumSearchPostUiState =
            when (this) {
                is Success -> oldState.copy(
                    searchHistories = persistentListOf()
                )

                is Failure -> oldState
            }

        data object Success : ClearHistory()

        data class Failure(
            val error: Throwable,
        ) : ClearHistory()
    }
}

data class ForumSearchPostUiState(
    val isRefreshing: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: ImmutableHolder<Throwable>? = null,
    val searchHistories: ImmutableList<SearchPostHistory> = persistentListOf(),
    val currentPage: Int = 1,
    val hasMore: Boolean = true,
    val keyword: String = "",
    val data: ImmutableList<SearchThreadBean.ThreadInfoBean> = persistentListOf(),
    val sortType: Int = ForumSearchPostSortType.NEWEST,
    val filterType: Int = ForumSearchPostFilterType.ALL,
) : UiState

object ForumSearchPostSortType {
    const val NEWEST = 1
    const val RELATIVE = 2
}

object ForumSearchPostFilterType {
    const val ONLY_THREAD = 1
    const val ALL = 2
}