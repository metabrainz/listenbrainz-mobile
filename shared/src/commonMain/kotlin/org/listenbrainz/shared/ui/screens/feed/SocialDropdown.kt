package org.listenbrainz.shared.ui.screens.feed

import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_NIGHT_YES
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.DrawableResource
import org.listenbrainz.shared.resources.Res
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import org.listenbrainz.shared.model.Metadata
import org.listenbrainz.shared.model.feed.ReviewEntityType
import org.listenbrainz.shared.ui.components.dialogs.PersonalRecommendationDialog
import org.listenbrainz.shared.ui.components.dialogs.PinDialog
import org.listenbrainz.shared.ui.components.dialogs.ReviewDialog
import org.listenbrainz.shared.ui.components.dialogs.SocialDropdownState
import org.listenbrainz.shared.ui.screens.playlist.CreateEditPlaylistScreen
import org.listenbrainz.shared.ui.screens.playlist.SelectPlaylist
import org.listenbrainz.shared.ui.theme.ListenBrainzTheme
import org.listenbrainz.shared.viewmodel.SocialViewModel

/** This layer tries to define what options in the dropdown menu are to be shown.*/
@Composable
fun SocialDropdownDefault(
    state: SocialDropdownState,
    onStateChange: (SocialDropdownState) -> Unit,
    metadata: Metadata?,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    if (metadata == null || LocalInspectionMode.current) return

    val viewModel: SocialViewModel = koinViewModel()
    val uriHandler = LocalUriHandler.current
    val hide = { onStateChange(SocialDropdownState.HIDDEN) }

    SocialDropdown(
        isExpanded = state == SocialDropdownState.MENU,
        onDismiss = hide,
        metadata = metadata,
        onOpenInMusicBrainz = onOpenInMusicBrainz@{
            uriHandler.openUri("https://musicbrainz.org/recording/${metadata.trackMetadata?.mbidMapping?.recordingMbid ?: return@onOpenInMusicBrainz}")
        },
        onPin = {
            onStateChange(SocialDropdownState.PIN)
        },
        onRecommend = {
            viewModel.recommend(metadata)
            hide()
        },
        onPersonallyRecommend = {
            onStateChange(SocialDropdownState.PERSONAL_RECOMMENDATION)
        },
        onReview = {
            onStateChange(SocialDropdownState.REVIEW)
        },
        onAddToPlaylist = {
            onStateChange(SocialDropdownState.SELECT_PLAYLIST)
        },
        onRemoveFromPlaylist = if (onRemoveFromPlaylist != null) {
            {
                onRemoveFromPlaylist()
                hide()
            }
        } else null,
        onDelete = if (onDelete != null) {
            {
                onDelete()
                hide()
            }
        } else null
    )

    when (state) {
        SocialDropdownState.HIDDEN, SocialDropdownState.MENU -> Unit

        SocialDropdownState.PIN -> {
            PinDialog(
                trackName = metadata.trackMetadata?.trackName
                    ?: metadata.entityName ?: return,
                artistName = metadata.trackMetadata?.artistName ?: return,
                onDismiss = hide,
                onSubmit = { blurbContent ->
                    viewModel.pin(metadata, blurbContent)
                }
            )
        }

        SocialDropdownState.PERSONAL_RECOMMENDATION -> {
            PersonalRecommendationDialog(
                trackName = metadata.trackMetadata?.trackName
                    ?: metadata.entityName ?: return,
                onDismiss = hide,
                onSubmit = { users, blurbContent ->
                    viewModel.personallyRecommend(metadata, users, blurbContent)
                }
            )
        }

        SocialDropdownState.REVIEW -> {
            ReviewDialog(
                trackName = metadata.trackMetadata?.trackName
                    ?: if (metadata.entityType == ReviewEntityType.RECORDING.code) metadata.entityName else return,
                artistName = metadata.trackMetadata?.artistName
                    ?: if (metadata.entityType == ReviewEntityType.ARTIST.code) metadata.entityName else null,
                releaseName = metadata.trackMetadata?.releaseName
                    ?: if (metadata.entityType == ReviewEntityType.RELEASE_GROUP.code) metadata.entityName else null,
                onDismiss = hide,
                isCritiqueBrainzLinked = viewModel::isCritiqueBrainzLinked,
                onSubmit = { type, blurbContent, rating, locale ->
                    viewModel.review(
                        metadata = metadata,
                        entityType = type,
                        blurbContent = blurbContent,
                        rating = rating,
                        locale = locale
                    )
                }
            )
        }

        SocialDropdownState.SELECT_PLAYLIST -> {
            SelectPlaylist(
                trackMetadata = metadata,
                onCreateNewPlaylist = {
                    onStateChange(SocialDropdownState.CREATE_PLAYLIST)
                },
                onDismiss = hide
            )
        }

        SocialDropdownState.CREATE_PLAYLIST -> {
            CreateEditPlaylistScreen(
                onDismiss = {
                    onStateChange(SocialDropdownState.SELECT_PLAYLIST)
                },
                isVisible = true,
                mbid = null
            )
        }
    }
}


/** This layer tries to define what options in the dropdown menu are to be shown.*/
@Composable
fun SocialDropdown(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    metadata: Metadata,
    onOpenInMusicBrainz: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    onRecommend: (() -> Unit)? = null,
    onPersonallyRecommend: (() -> Unit)? = null,
    onReview: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,

    // TODO: Implement these
    onLink: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onInspect: (() -> Unit)? = null
) {
    val list = remember(onDelete,onOpenInMusicBrainz,onPin,onRecommend,onPersonallyRecommend,onReview,onAddToPlaylist,onRemoveFromPlaylist,onLink,onInspect) {
        val trackName = metadata.trackMetadata?.trackName
            ?: if (metadata.entityType == ReviewEntityType.RECORDING.code) metadata.entityName else null
        val artistName = metadata.trackMetadata?.artistName
            ?: if (metadata.entityType == ReviewEntityType.ARTIST.code) metadata.entityName else null
        val releaseName = metadata.trackMetadata?.releaseName
            ?: if (metadata.entityType == ReviewEntityType.RELEASE_GROUP.code) metadata.entityName else null
        val recordingMbid = metadata.trackMetadata?.mbidMapping?.recordingMbid
            ?: metadata.reviewMbid
            ?: metadata.trackMetadata?.additionalInfo?.recordingMbid

        mutableListOf<SocialDropdownItem>().apply {
            if (recordingMbid != null) {
                add(SocialDropdownItem.OPEN_IN_MUSICBRAINZ(onOpenInMusicBrainz))
            }

            if (trackName != null && artistName != null) {
                add(SocialDropdownItem.PIN(onPin))

                // Mbid or msid
                if (recordingMbid != null || metadata.trackMetadata?.additionalInfo?.recordingMsid != null) {
                    add(SocialDropdownItem.RECOMMEND(onRecommend))
                    add(SocialDropdownItem.PERSONALLY_RECOMMEND(onPersonallyRecommend))
                }
            }

            if (trackName != null || artistName != null || releaseName != null)
                add(SocialDropdownItem.REVIEW(onReview))

            if (recordingMbid != null && trackName != null)
                add(SocialDropdownItem.ADD_TO_PLAYLIST(onAddToPlaylist))

            if (onRemoveFromPlaylist != null)
                add(SocialDropdownItem.REMOVE_FROM_PLAYLIST(onRemoveFromPlaylist))

            // TODO: Add these in future once we have its metadata conditions.
            //add(SocialDropdownItem.LINK(onLink))
            if (onDelete != null) {
                add(SocialDropdownItem.DELETE(onDelete))
            }
            //add(SocialDropdownItem.INSPECT(onInspect))
        }
    }

    SocialDropdown(
        isExpanded = isExpanded,
        onDismiss = onDismiss,
        itemList = list
    )
}

@Composable
private fun SocialDropdown(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    itemList: List<SocialDropdownItem>
) {
    DropdownMenu(expanded = isExpanded, onDismissRequest = onDismiss) {
        itemList.forEach { item ->
            DropdownItem(
                icon = item.icon,
                title = item.title,
                onClick = item.onClick
                    ?: return@forEach   // We are sure that we would get the same result everytime.
            )
        }
    }
}


@Composable
private fun DropdownItem(
    icon: DrawableResource,
    title: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        leadingIcon = {
            Icon(
                modifier = Modifier.size(ListenBrainzTheme.sizes.dropdownItem),
                painter = painterResource(icon),
                contentDescription = title
            )
        },
        text = {
            Text(
                text = title,
                style = ListenBrainzTheme.textStyles.dropdownItem
            )
        },
        onClick = onClick
    )
}

@Preview(uiMode = UI_MODE_NIGHT_YES)
@Composable
fun SocialDropDownPreview() {
    ListenBrainzTheme {
        Surface {
            Box {
                Surface(modifier = Modifier.size(20.dp)) {}
                SocialDropdown(
                    isExpanded = true,
                    onDismiss = {},
                    itemList = listOf(
                        SocialDropdownItem.OPEN_IN_MUSICBRAINZ {},
                        SocialDropdownItem.PIN {},
                        SocialDropdownItem.RECOMMEND {},
                        SocialDropdownItem.PERSONALLY_RECOMMEND {},
                        SocialDropdownItem.LINK {},
                        SocialDropdownItem.REVIEW {},
                        SocialDropdownItem.DELETE {},
                        SocialDropdownItem.ADD_TO_PLAYLIST {},
                        SocialDropdownItem.INSPECT {},
                        SocialDropdownItem.REMOVE_FROM_PLAYLIST {},
                    )
                )
            }
        }
    }
}