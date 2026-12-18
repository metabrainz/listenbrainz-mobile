package org.listenbrainz.shared.ui.screens.profile.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.listenbrainz.shared.model.Metadata
import org.listenbrainz.shared.model.TrackMetadata
import org.listenbrainz.shared.model.user.ListeningActivity
import org.listenbrainz.shared.model.user.UserListeningActivity
import org.listenbrainz.shared.resources.Res
import org.listenbrainz.shared.resources.globe
import org.listenbrainz.shared.ui.components.ChipItem
import org.listenbrainz.shared.ui.components.ListenCardSmallDefault
import org.listenbrainz.shared.ui.components.SelectionChipBar
import org.listenbrainz.shared.ui.screens.artist.formatNumber
import org.listenbrainz.shared.ui.components.EmptyState
import org.listenbrainz.shared.ui.components.ErrorState
import org.listenbrainz.shared.ui.screens.profile.StatsTabUIState
import org.listenbrainz.shared.ui.screens.profile.listens.LoadMoreButton
import org.listenbrainz.shared.ui.screens.profile.listens.headerTextVerticalPadding
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.util.PreviewSurface
import org.listenbrainz.shared.util.Resource
import org.listenbrainz.shared.util.Utils.getCoverArtUrl
import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import org.listenbrainz.shared.ui.navigation.ScrollToTopHandler
import kotlin.time.Clock

private const val TOP_ITEMS_COLLAPSED_COUNT = 5
private const val NO_STATS_FOR_PERIOD = "There are no statistics available for this period."
private val ChartHeight = 250.dp
private val ChartShape = RoundedCornerShape(10.dp)

@Composable
fun StatsScreen(
    viewModel: UserViewModel,
    playbackViewModel: PlaybackViewModel,
    goToArtistPage: (String) -> Unit
) {
    val profileUiState by viewModel.uiState.collectAsState()
    val uiState by viewModel.statsTabUiState.collectAsState()

    StatsScreen(
        username = profileUiState.username,
        uiState = uiState,
        onRangeSelected = viewModel::selectStatsRange,
        onDataScopeSelected = viewModel::selectStatsDataScope,
        onCategorySelected = viewModel::selectStatsCategory,
        onRefresh = viewModel::refreshStatsTab,
        onRetrySection = viewModel::loadMissingStats,
        playListen = {
            playbackViewModel.playListen(it)
        },
        goToArtistPage = goToArtistPage
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun StatsScreen(
    username: String?,
    uiState: StatsTabUIState,
    onRangeSelected: (StatsRange) -> Unit,
    onDataScopeSelected: (DataScope) -> Unit,
    onCategorySelected: (CategoryState) -> Unit,
    onRefresh: () -> Unit,
    onRetrySection: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    var isTopItemsCollapsed by rememberSaveable(
        uiState.selectedCategory,
        uiState.selectedRange
    ) {
        mutableStateOf(true)
    }

    val pullRefreshState = rememberPullRefreshState(
        refreshing = uiState.isRefreshing,
        onRefresh = onRefresh
    )

    val shimmerInstance = rememberShimmer(
        shimmerBounds = ShimmerBounds.View
    )

    val listState = rememberLazyListState()
    ScrollToTopHandler {
        listState.scrollToItem(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(
                state = pullRefreshState,
                enabled = !uiState.isLoading
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("statsScreenScrollableContainer"),
            contentPadding = PaddingValues(bottom = ListenBrainzTheme.paddings.sectionSeparation)
        ) {
            when {
                uiState.isLoading -> {
                    item {
                        ShimmerChipBar(
                            chipCount = StatsRange.entries.size,
                            shimmer = shimmerInstance
                        )
                    }
                    item {
                        ShimmerChipBar(
                            chipCount = DataScope.entries.size,
                            shimmer = shimmerInstance
                        )
                    }
                    item {
                        ListeningActivityHeader()
                    }
                    item {
                        ShimmerChart(shimmer = shimmerInstance)
                    }
                    item {
                        TopItemsHeader()
                    }
                    item {
                        ShimmerChipBar(
                            chipCount = CategoryState.entries.size,
                            shimmer = shimmerInstance
                        )
                    }
                    item {
                        ShimmerTopItems(
                            category = uiState.selectedCategory,
                            shimmer = shimmerInstance
                        )
                    }
                }

                else -> {
                    item {
                        SelectionChipBar(
                            items = StatsRange.entries.map {
                                ChipItem(
                                    label = it.rangeString,
                                    id = it
                                )
                            },
                            selectedItemId = uiState.selectedRange,
                            onItemSelected = { onRangeSelected(it.id) }
                        )
                    }
                    item {
                        SelectionChipBar(
                            items = listOf(
                                ChipItem(
                                    label = username.orEmpty(),
                                    id = DataScope.USER
                                ),
                                ChipItem(
                                    label = "Global",
                                    id = DataScope.GLOBAL,
                                    icon = painterResource(Res.drawable.globe)
                                )
                            ),
                            selectedItemId = uiState.selectedDataScope,
                            onItemSelected = { onDataScopeSelected(it.id) }
                        )
                    }
                    item {
                        ListeningActivityHeader()
                    }
                    item {
                        ListeningActivitySection(
                            listeningActivity = uiState.selectedListeningActivity,
                            range = uiState.selectedRange,
                            shimmer = shimmerInstance,
                            onRetry = onRetrySection
                        )
                    }
                    item {
                        TopItemsHeader()
                    }
                    item {
                        SelectionChipBar(
                            items = CategoryState.entries.map {
                                ChipItem(
                                    label = stringResource(it.text),
                                    id = it
                                )
                            },
                            selectedItemId = uiState.selectedCategory,
                            onItemSelected = { onCategorySelected(it.id) }
                        )
                    }
                    item {
                        TopItemsSection(
                            uiState = uiState,
                            shimmer = shimmerInstance,
                            isCollapsed = isTopItemsCollapsed,
                            onToggleCollapse = { isTopItemsCollapsed = !isTopItemsCollapsed },
                            onRetry = onRetrySection,
                            playListen = playListen,
                            goToArtistPage = goToArtistPage
                        )
                    }
                }
            }
        }

        PullRefreshIndicator(
            modifier = Modifier.align(Alignment.TopCenter),
            refreshing = uiState.isRefreshing,
            contentColor = ListenBrainzTheme.colorScheme.lbSignatureInverse,
            backgroundColor = ListenBrainzTheme.colorScheme.level1,
            state = pullRefreshState
        )
    }
}

@Composable
private fun ListeningActivityHeader() {
    StatsSectionHeader(
        text = "Listening activity",
        modifier = Modifier.padding(
            top = ListenBrainzTheme.paddings.sectionSeparation,
            bottom = 10.dp
        )
    )
}

@Composable
private fun TopItemsHeader() {
    StatsSectionHeader(
        text = "Top ...",
        modifier = Modifier.headerTextVerticalPadding()
    )
}

@Composable
private fun StatsSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        color = ListenBrainzTheme.colorScheme.text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp)
    )
}

@Composable
private fun <T> StatsSection(
    resource: Resource<T>?,
    errorTitle: String,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit,
    content: @Composable (data: T?) -> Unit,
) {
    when {
        resource == null -> loading()

        resource.data != null -> content(resource.data)

        resource.isFailed -> ErrorState(
            error = resource.error,
            onRetry = onRetry,
            title = errorTitle
        )

        resource.isLoading -> loading()

        else -> content(null)
    }
}

@Composable
private fun ListeningActivitySection(
    listeningActivity: Resource<UserListeningActivity?>?,
    range: StatsRange,
    shimmer: Shimmer,
    onRetry: () -> Unit,
) {
    StatsSection(
        resource = listeningActivity,
        errorTitle = "Couldn't load listening activity",
        onRetry = onRetry,
        loading = { ShimmerChart(shimmer) }
    ) { data ->
        val activity = data?.payload?.listeningActivity.orEmpty()
        if (activity.isEmpty()) {
            EmptyState(
                title = "No listening activity",
                message = NO_STATS_FOR_PERIOD
            )
        }  else {
            val legendLabel = getListeningActivityLabels(range)

            legendLabel?.let { (firstLabel, secLabel) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(ListenBrainzTheme.colorScheme.lbSignature)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = firstLabel,
                            color = ListenBrainzTheme.colorScheme.text
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(ListenBrainzTheme.colorScheme.lbSignatureInverse)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = secLabel,
                            color = ListenBrainzTheme.colorScheme.text
                        )
                    }
                }
            }
        ListeningActivityChart(
            activity = activity,
            range = range
        )


    }
    }
    }


@Composable
private fun ListeningActivityChart(
    activity: List<ListeningActivity?>,
    range: StatsRange,
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(activity, range) {
        val splitIndex = minOf(chartSplitIndex(range), activity.size)
        val listenCountsFirstPart = activity
            .subList(0, splitIndex)
            .mapNotNull { it?.listenCount }
        val listenCountsSecondPart = activity
            .subList(splitIndex, activity.size)
            .mapNotNull { it?.listenCount }

        modelProducer.runTransaction {
            columnSeries {
                if (listenCountsFirstPart.isNotEmpty()) {
                    series(y = listenCountsFirstPart)
                }
                if (listenCountsSecondPart.isNotEmpty()) {
                    series(y = listenCountsSecondPart)
                }
            }
        }
    }

    val columnProvider = ColumnCartesianLayer.ColumnProvider.series(
        listOf(
            rememberLineComponent(
                fill = Fill(ListenBrainzTheme.colorScheme.lbSignature),
                thickness = 25.dp,
            ),
            rememberLineComponent(
                fill = Fill(ListenBrainzTheme.colorScheme.lbSignatureInverse),
                thickness = 25.dp,
            )
        )
    )

    val axisLabelStyle = TextStyle(
        color = ListenBrainzTheme.colorScheme.text,
        fontSize = 11.sp
    )

    CartesianChartHost(
        modifier = Modifier
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
            .fillMaxWidth()
            .height(ChartHeight)
            .clip(ChartShape)
            .testTag("listeningActivityChart"),
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = columnProvider,
                columnCollectionSpacing = 25.dp,
                mergeMode = { ColumnCartesianLayer.MergeMode.Grouped() },
            ),
            startAxis = VerticalAxis.rememberStart(
                label = rememberTextComponent(
                    style = axisLabelStyle,
                    padding = Insets(ListenBrainzTheme.paddings.tinyPadding)
                )
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                label = rememberTextComponent(
                    style = axisLabelStyle,
                    overflow = TextOverflow.Clip,
                    padding = Insets(ListenBrainzTheme.paddings.tinyPadding)
                ),
                guideline = null,
                valueFormatter = remember(range) {
                    CartesianValueFormatter { _, value, _ ->
                        valueFormatter(value.toInt(), range)
                    }
                },
            ),
        ),
        modelProducer = modelProducer,
    )
}

private fun chartSplitIndex(range: StatsRange): Int = when (range) {
    StatsRange.THIS_WEEK -> 7
    StatsRange.LAST_WEEK -> 7
    StatsRange.THIS_MONTH -> 30
    StatsRange.LAST_MONTH -> 30
    StatsRange.LAST_YEAR -> 12
    StatsRange.THIS_YEAR -> 12
    StatsRange.ALL_TIME -> 0
}
private fun getListeningActivityLabels(range: StatsRange): Pair<String,String>?{
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    fun monthLabel(date: LocalDate): String {
        val month = date.month.name.lowercase().replaceFirstChar { it.uppercase() }
        return "$month ${date.year}"
    }
    fun weekLabel(eDate: LocalDate): String{
        val startDate= eDate.minus(6, DateTimeUnit.DAY)
        fun format(date : LocalDate) :String{
            val month =date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }

            return "${date.dayOfMonth} $month ${date.year}"
        }
        return "${format(startDate)} - ${format(eDate)}"


    }
    return when(range){
        StatsRange.THIS_WEEK-> {
            val currDay = today
            val preDay = today.minus(7,DateTimeUnit.DAY)

            weekLabel(currDay) to weekLabel(preDay)
        }
        StatsRange.THIS_MONTH-> monthLabel(today) to monthLabel(today.minus(1, DateTimeUnit.MONTH))
        StatsRange.THIS_YEAR-> today.year.toString() to (today.year -1).toString()
        StatsRange.LAST_WEEK ->{
            val lastDay =today.minus(7,DateTimeUnit.DAY)
            val sLastDay = today.minus(14, DateTimeUnit.DAY)
            weekLabel(lastDay) to weekLabel(sLastDay)
        }
        StatsRange.LAST_MONTH ->monthLabel(today.minus(1, DateTimeUnit.MONTH)) to monthLabel(today.minus(2, DateTimeUnit.MONTH))
        StatsRange.LAST_YEAR -> (today.year -1).toString() to (today.year -2).toString()
        StatsRange.ALL_TIME -> null;
    }

}

@Composable
private fun TopItemsSection(
    uiState: StatsTabUIState,
    shimmer: Shimmer,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onRetry: () -> Unit,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
) {
    val cardModifier = Modifier.padding(
        vertical = ListenBrainzTheme.paddings.lazyListAdjacent,
        horizontal = ListenBrainzTheme.paddings.horizontal
    )

    val loading = @Composable {
        ShimmerTopItems(
            category = uiState.selectedCategory,
            shimmer = shimmer
        )
    }

    when (uiState.selectedCategory) {
        CategoryState.ARTISTS -> StatsSection(
            resource = uiState.topArtists[uiState.selectedDataScope to uiState.selectedRange],
            errorTitle = "Couldn't load top artists",
            onRetry = onRetry,
            loading = loading
        ) { topArtists ->
            TopItemsList(
                items = topArtists?.payload?.artists.orEmpty(),
                emptyTitle = "No top artists",
                isCollapsed = isCollapsed,
                onToggleCollapse = onToggleCollapse
            ) { topArtist ->
                ArtistCard(
                    modifier = cardModifier,
                    artistName = topArtist.artistName ?: "",
                    listenCountLabel = formatNumber(topArtist.listenCount ?: 0)
                ) {
                    topArtist.artistMbid?.let { goToArtistPage(it) }
                }
            }
        }

        CategoryState.ALBUMS -> StatsSection(
            resource = uiState.topAlbums[uiState.selectedDataScope to uiState.selectedRange],
            errorTitle = "Couldn't load top albums",
            onRetry = onRetry,
            loading = loading
        ) { topAlbums ->
            TopItemsList(
                items = topAlbums?.payload?.releases.orEmpty(),
                emptyTitle = "No top albums",
                isCollapsed = isCollapsed,
                onToggleCollapse = onToggleCollapse
            ) { topAlbum ->
                val metadata = topAlbum.toMetadata()
                TopItemCard(
                    modifier = cardModifier,
                    metadata = metadata,
                    coverArtUrl = getCoverArtUrl(
                        topAlbum.caaReleaseMbid,
                        topAlbum.caaId
                    ),
                    listenCount = topAlbum.listenCount,
                    playListen = playListen,
                    goToArtistPage = goToArtistPage
                )
            }
        }

        CategoryState.SONGS -> StatsSection(
            resource = uiState.topSongs[uiState.selectedRange],
            errorTitle = "Couldn't load top songs",
            onRetry = onRetry,
            loading = loading
        ) { topSongs ->
            TopItemsList(
                items = topSongs?.payload?.recordings.orEmpty(),
                emptyTitle = "No top songs",
                isCollapsed = isCollapsed,
                onToggleCollapse = onToggleCollapse
            ) { topSong ->
                TopItemCard(
                    modifier = cardModifier,
                    metadata = Metadata(trackMetadata = topSong.toTrackMetadata()),
                    coverArtUrl = getCoverArtUrl(
                        topSong.caaReleaseMbid,
                        topSong.caaId
                    ),
                    listenCount = topSong.listenCount,
                    playListen = playListen,
                    goToArtistPage = goToArtistPage
                )
            }
        }
    }
}

@Composable
private fun <T> TopItemsList(
    items: List<T>,
    emptyTitle: String,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(
            title = emptyTitle,
            message = NO_STATS_FOR_PERIOD
        )
    } else {
        val visibleItems = when (isCollapsed) {
            true -> items.take(TOP_ITEMS_COLLAPSED_COUNT)
            false -> items
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            visibleItems.forEach { itemContent(it) }

            if (items.size > TOP_ITEMS_COLLAPSED_COUNT) {
                LoadMoreButton(
                    modifier = Modifier.padding(
                        vertical = 16.dp,
                        horizontal = ListenBrainzTheme.paddings.horizontal
                    ),
                    state = isCollapsed,
                    onClick = onToggleCollapse
                )
            }
        }
    }
}

@Composable
private fun TopItemCard(
    metadata: Metadata,
    coverArtUrl: String?,
    listenCount: Int?,
    playListen: (TrackMetadata) -> Unit,
    goToArtistPage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ListenCardSmallDefault(
        modifier = modifier,
        metadata = metadata,
        coverArtUrl = coverArtUrl,
        titleColor = ListenBrainzTheme.colorScheme.followerChipSelected,
        subtitleColor = ListenBrainzTheme.colorScheme.listenText.copy(alpha = 0.7f),
        trailingContent = {
            listenCount?.let { count -> ListenCountChip(formatNumber(count)) }
        },
        goToArtistPage = goToArtistPage,
        onClick = {
            metadata.trackMetadata?.let { playListen(it) }
        }
    )
}

@Composable
private fun ShimmerChipBar(
    chipCount: Int,
    shimmer: Shimmer,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal),
        horizontalArrangement = Arrangement.spacedBy(ListenBrainzTheme.paddings.horizontal),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(chipCount) {
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .height(32.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        ListenBrainzTheme.shapes.signatureChips
                    )
            )
        }
    }
}

@Composable
private fun ShimmerTopItems(
    category: CategoryState,
    shimmer: Shimmer,
) {
    Column {
        repeat(TOP_ITEMS_COLLAPSED_COUNT) {
            when (category) {
                CategoryState.ARTISTS -> ShimmerTopArtistItem(shimmer)
                CategoryState.ALBUMS,
                CategoryState.SONGS -> ShimmerTopAlbumsAndSongsItem(shimmer)
            }
        }
    }
}

@Composable
private fun ShimmerChart(shimmer: Shimmer) {
    Box(
        modifier = Modifier
            .padding(horizontal = ListenBrainzTheme.paddings.horizontal)
            .fillMaxWidth()
            .height(ChartHeight)
            .shimmer(shimmer)
            .background(
                Color.Gray.copy(alpha = 0.8f),
                ChartShape
            )
    )
}

@Composable
private fun ShimmerTopArtistItem(shimmer: Shimmer) {
    Row(
        modifier = Modifier
            .padding(
                vertical = ListenBrainzTheme.paddings.lazyListAdjacent,
                horizontal = ListenBrainzTheme.paddings.horizontal
            )
            .fillMaxWidth()
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                ListenBrainzTheme.shapes.listenCardSmall
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .width(140.dp)
                .height(18.dp)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(2.dp)
                )
        )
        Spacer(modifier = Modifier.weight(1f))
        ShimmerListenCountChip(shimmer)
    }
}

@Composable
private fun ShimmerTopAlbumsAndSongsItem(shimmer: Shimmer) {
    Row(
        modifier = Modifier
            .padding(
                vertical = ListenBrainzTheme.paddings.lazyListAdjacent,
                horizontal = ListenBrainzTheme.paddings.horizontal
            )
            .fillMaxWidth()
            .height(ListenBrainzTheme.sizes.listenCardHeight)
            .background(
                Color.Gray.copy(alpha = 0.1f),
                ListenBrainzTheme.shapes.listenCardSmall
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ListenBrainzTheme.sizes.listenCardHeight)
                .shimmer(shimmer)
                .background(
                    Color.Gray.copy(alpha = 0.8f),
                    RoundedCornerShape(
                        topStart = ListenBrainzTheme.sizes.listenCardCorner,
                        bottomStart = ListenBrainzTheme.sizes.listenCardCorner
                    )
                )
        )
        Spacer(modifier = Modifier.width(ListenBrainzTheme.paddings.coverArtAndTextGap))
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(10.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(8.dp)
                    .shimmer(shimmer)
                    .background(
                        Color.Gray.copy(alpha = 0.8f),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        ShimmerListenCountChip(shimmer)
    }
}

@Composable
private fun ShimmerListenCountChip(shimmer: Shimmer) {
    Box(
        modifier = Modifier
            .padding(end = 10.dp)
            .width(36.dp)
            .height(20.dp)
            .shimmer(shimmer)
            .background(
                Color.Gray.copy(alpha = 0.8f),
                CircleShape
            )
    )
}

@Composable
fun ArtistCard(
    modifier: Modifier = Modifier,
    artistName: String,
    listenCountLabel: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ListenBrainzTheme.shapes.listenCardSmall,
        shadowElevation = 4.dp,
        color = ListenBrainzTheme.colorScheme.followerCardColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ListenBrainzTheme.sizes.listenCardHeight)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = artistName,
                modifier = Modifier.weight(1f),
                color = ListenBrainzTheme.colorScheme.followerChipSelected,
                style = ListenBrainzTheme.textStyles.listenTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (listenCountLabel != null) {
                Spacer(modifier = Modifier.width(ListenBrainzTheme.paddings.insideCard))
                ListenCountChip(listenCountLabel)
            }
        }
    }
}

@Composable
fun ListenCountChip(
    listenCountLabel: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ListenBrainzTheme.colorScheme.followerChipSelected)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = listenCountLabel,
            fontWeight = FontWeight.Bold,
            color = ListenBrainzTheme.colorScheme.followerChipUnselected,
            fontSize = 14.sp
        )
    }
}

private fun valueFormatter(value: Int, statsRange: StatsRange): String {
    val label: String = when (statsRange) {
        StatsRange.THIS_WEEK, StatsRange.LAST_WEEK -> when (value % 7) {
            0 -> "Mon"
            1 -> "Tue"
            2 -> "Wed"
            3 -> "Thu"
            4 -> "Fri"
            5 -> "Sat"
            6 -> "Sun"
            else -> ""
        }

        StatsRange.THIS_MONTH, StatsRange.LAST_MONTH -> value.toString()
        StatsRange.THIS_YEAR, StatsRange.LAST_YEAR -> when (value % 12) {
            0 -> "Jan"
            1 -> "Feb"
            2 -> "Mar"
            3 -> "Apr"
            4 -> "May"
            5 -> "Jun"
            6 -> "Jul"
            7 -> "Aug"
            8 -> "Sep"
            9 -> "Oct"
            10 -> "Nov"
            11 -> "Dec"
            else -> ""
        }

        StatsRange.ALL_TIME -> (value + 2002).toString()
    }
    return label
}

@Composable
private fun StatsScreenPreview(uiState: StatsTabUIState) {
    PreviewSurface {
        StatsScreen(
            username = "test_user",
            uiState = uiState,
            onRangeSelected = {},
            onDataScopeSelected = {},
            onCategorySelected = {},
            onRefresh = {},
            onRetrySection = {},
            playListen = {},
            goToArtistPage = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun StatsScreenLoadingPreview() {
    StatsScreenPreview(StatsScreenMockData.loadingState)
}

@PreviewLightDark
@Composable
private fun StatsScreenEmptyPreview() {
    StatsScreenPreview(StatsScreenMockData.emptyState)
}

@PreviewLightDark
@Composable
private fun StatsScreenSuccessPreview() {
    StatsScreenPreview(StatsScreenMockData.successState)
}

@PreviewLightDark
@Composable
private fun StatsScreenFailurePreview() {
    StatsScreenPreview(StatsScreenMockData.failureState)
}
