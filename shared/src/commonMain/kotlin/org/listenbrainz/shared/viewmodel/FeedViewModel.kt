package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.model.LinkedService
import org.listenbrainz.shared.model.ResponseError
import org.listenbrainz.shared.model.feed.FeedEvent
import org.listenbrainz.shared.model.feed.FeedEventDeletionData
import org.listenbrainz.shared.model.feed.FeedEventType
import org.listenbrainz.shared.model.feed.FeedEventVisibilityData
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.feed.FeedRepository
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.repository.social.SocialRepository
import org.listenbrainz.shared.ui.screens.feed.FeedUiEventData
import org.listenbrainz.shared.ui.screens.feed.FeedUiEventItem
import org.listenbrainz.shared.ui.screens.feed.FeedUiState
import org.listenbrainz.shared.ui.screens.feed.FollowListensPagingSource
import org.listenbrainz.shared.ui.screens.feed.MyFeedPagingSource
import org.listenbrainz.shared.ui.screens.feed.SimilarListensPagingSource
import org.listenbrainz.shared.util.Log
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.LowMemorySignal
import org.listenbrainz.shared.util.PageHistory
import org.listenbrainz.shared.util.MemoryBoundedPager

class FeedViewModel(
    private val feedRepository: FeedRepository,
    private val socialRepository: SocialRepository,
    private val listensRepository: ListensRepository,
    private val appPreferences: AppPreferences,
    private val lowMemorySignal: LowMemorySignal,
    private val ioDispatcher: CoroutineDispatcher,
    private val defaultDispatcher: CoroutineDispatcher,
    private val logger: Log = Log
): BaseViewModel<FeedUiState, ResponseError, SnackbarMessage>() {

    // My Feed
    private val myFeedPaging = MemoryBoundedPager(
        lowMemorySignal = lowMemorySignal,
        pageSize = FeedRepository.FeedEventCount,
        createSource = ::createNewMyFeedPagingSource
    )
    private val myFeedPager: Flow<PagingData<FeedUiEventItem>> = myFeedPaging.pagingData.cachedIn(viewModelScope)

    private val isDeletedMap: SnapshotStateMap<Int, Boolean> = mutableStateMapOf()
    private val isHiddenMap: SnapshotStateMap<Int, Boolean> = mutableStateMapOf()
    private val myFeedFlow = MutableStateFlow(
        FeedUiEventData(
            isHiddenMap,
            isDeletedMap,
            myFeedPager
        )
    )


    // Follow Listens
    private val followListensPaging = MemoryBoundedPager(
        lowMemorySignal = lowMemorySignal,
        pageSize = FeedRepository.FeedListensCount,
        createSource = ::createNewFollowListensPagingSource
    )
    private val followListensPager: Flow<PagingData<FeedUiEventItem>> = followListensPaging.pagingData.cachedIn(viewModelScope)
    private val followListensFlow = MutableStateFlow(FeedUiEventData(eventList = followListensPager))


    // Similar Listens
    private val similarListensPaging = MemoryBoundedPager(
        lowMemorySignal = lowMemorySignal,
        pageSize = FeedRepository.FeedListensCount,
        createSource = ::createNewSimilarListensPagingSource
    )
    private val similarListensPager: Flow<PagingData<FeedUiEventItem>> = similarListensPaging.pagingData.cachedIn(viewModelScope)
    private val similarListensFlow = MutableStateFlow(FeedUiEventData(eventList = similarListensPager))

    // Exposed UI state
    override val uiState = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<FeedUiState> {
        return combine(
            myFeedFlow,
            followListensFlow,
            similarListensFlow
        ){ feedScreenState, followListensState, similarListensState ->
            FeedUiState(feedScreenState, followListensState, similarListensState)
        }
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                FeedUiState()
            )
    }

    private fun createNewMyFeedPagingSource(history: PageHistory<Long>): MyFeedPagingSource =
        MyFeedPagingSource(
            username = { appPreferences.username.get() },
            addEntryToMap = { id, value ->
                isHiddenMap[id] = value
            },
            feedRepository = feedRepository,
            ioDispatcher = ioDispatcher,
            history = history
        )

    private fun createNewFollowListensPagingSource(history: PageHistory<Long>): FollowListensPagingSource =
        FollowListensPagingSource(
            username = { appPreferences.username.get() } ,
            feedRepository = feedRepository,
            ioDispatcher = ioDispatcher,
            history = history
        )

    private fun createNewSimilarListensPagingSource(history: PageHistory<Long>): SimilarListensPagingSource =
        SimilarListensPagingSource(
            username = { appPreferences.username.get() },
            feedRepository = feedRepository,
            ioDispatcher = ioDispatcher,
            history = history
        )
        suspend fun getOriginalFeedEvent(eventId: Int) =
        withContext(ioDispatcher) {
            feedRepository.getFeedEvent(
                username = appPreferences.username.get(),
                eventId = eventId
            )
        }

    suspend fun refreshMyFeed(): ResponseError? = myFeedPaging.refresh()

    suspend fun refreshFollowListens(): ResponseError? = followListensPaging.refresh()

    suspend fun refreshSimilarListens(): ResponseError? = similarListensPaging.refresh()

    suspend fun isCritiqueBrainzLinked(): Boolean? {
        val result = listensRepository.getLinkedServices(
            appPreferences.lbAccessToken.get(),
            appPreferences.username.get()
        )
        if (!result.status.isSuccessful()) {
            emitError(result.error)
        }
        return result.data?.toLinkedServicesList()?.contains(LinkedService.CRITIQUEBRAINZ)
    }

    fun hideOrDeleteEvent(event: FeedEvent, eventType: FeedEventType, parentUser: String) {

        viewModelScope.launch(defaultDispatcher) {
            if (FeedEventType.isActionDelete(event, eventType, parentUser)){
                deleteEvent(event.id!!, event.type)
            } else if (isHiddenMap[event.id] == true){
                unhideEvent(data = FeedEventVisibilityData(event.type, event.id.toString()))
            } else {
                // null means false
                hideEvent(data = FeedEventVisibilityData(event.type, event.id.toString()))
            }

        }
    }

    private suspend fun deleteEvent(id: Int, type: String) {

        // Optimistically inverting state
        isDeletedMap[id] = true

        val result = withContext(ioDispatcher) {
            if (type == FeedEventType.RECORDING_PIN.type) {
                socialRepository.deletePin(id)
            } else {
                feedRepository.deleteEvent(
                    appPreferences.username.get(),
                    FeedEventDeletionData(eventId = id.toString(), eventType = type)
                )
            }
        }

        when (result.status) {
            Resource.Status.FAILED -> {
                // Toggle back on failure.
                isDeletedMap[id] = false
                emitError(result.error)
            }
            else -> Unit
        }
    }

    private suspend fun hideEvent(data: FeedEventVisibilityData) {

        // Optimistically toggle
        toggleHiddenStatus(data)

        val result = withContext(ioDispatcher) {
            feedRepository.hideEvent(appPreferences.username.get(), data)
        }

        when (result.status) {
            Resource.Status.FAILED -> {
                // Toggle back on failure.
                toggleHiddenStatus(data)
                emitError(result.error)
            }
            else -> Unit
        }

    }

    private suspend fun unhideEvent(data: FeedEventVisibilityData) {

        // Optimistically toggle
        toggleHiddenStatus(data)

        val result = withContext(ioDispatcher) {
            feedRepository.unhideEvent(appPreferences.username.get(), data)
        }

        when (result.status) {
            Resource.Status.FAILED -> {
                // Toggle back on failure.
                toggleHiddenStatus(data)
                emitError(result.error)
            }
            else -> Unit
        }

    }

    private suspend fun toggleHiddenStatus(data: FeedEventVisibilityData) {
        try {
            val currentState = isHiddenMap[data.eventId!!.toInt()]
            isHiddenMap[data.eventId!!.toInt()] = currentState == null || currentState == false
        } catch (e: Exception) {
            emitError(ResponseError.Unknown())
            e.printStackTrace()
        }
    }
}
