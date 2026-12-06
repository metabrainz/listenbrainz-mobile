package org.listenbrainz.shared.di

import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.listenbrainz.shared.viewmodel.NewsListViewModel
import org.listenbrainz.shared.viewmodel.PlaybackViewModel
import org.listenbrainz.shared.viewmodel.DashBoardViewModel
import org.listenbrainz.shared.viewmodel.FeaturesViewModel
import org.listenbrainz.shared.viewmodel.AlbumViewModel
import org.listenbrainz.shared.viewmodel.ArtistViewModel
import org.listenbrainz.shared.viewmodel.FeedViewModel
import org.listenbrainz.shared.viewmodel.LoginViewModel
import org.listenbrainz.shared.viewmodel.ListeningNowViewModel
import org.listenbrainz.shared.viewmodel.ListenSubmissionSettingsViewModel
import org.listenbrainz.shared.viewmodel.SelectPlaylistViewModel
import org.listenbrainz.shared.viewmodel.PlaylistEditorViewModel
import org.listenbrainz.shared.viewmodel.SearchViewModel
import org.listenbrainz.shared.viewmodel.SettingsViewModel
import org.listenbrainz.shared.viewmodel.UserViewModel
import org.listenbrainz.shared.viewmodel.SocialViewModel
import org.listenbrainz.shared.viewmodel.PlaylistDetailViewModel

val sharedViewModelModule = module {
    viewModel { DashBoardViewModel(get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(),get()) }
    viewModel { NewsListViewModel(get(),get(named(IO_DISPATCHER))) }
    viewModel { FeaturesViewModel(get()) }
    viewModel { params ->
        ArtistViewModel(
            artistMbid = params.get(),
            repository = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { params ->
        AlbumViewModel(
            albumMbid = params.get(),
            repository = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel {
        ListenSubmissionSettingsViewModel(
            repository = get(),
            appPreferences = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { ListeningNowViewModel(get(),get(),get(),get(named(IO_DISPATCHER))) }
    viewModel {
        SelectPlaylistViewModel(
            appPreferences = get(),
            repository = get(),
            lowMemorySignal = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { params ->
        PlaylistEditorViewModel(
            playlistMbid = params.getOrNull(),
            loadedPlaylist = params.getOrNull(),
            appPreferences = get(),
            repository = get(),
            socialRepository = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { params ->
        PlaylistDetailViewModel(
            playlistMbid = params.get(),
            appPreferences = get(),
            repository = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { SocialViewModel(get(),get(),get(),get(named(IO_DISPATCHER))) }
    viewModel { PlaybackViewModel(get(),get(named(IO_DISPATCHER))) }
    viewModel {
        FeedViewModel(
            feedRepository = get(),
            socialRepository = get(),
            listensRepository = get(),
            appPreferences = get(),
            lowMemorySignal = get(),
            ioDispatcher = get(named(IO_DISPATCHER)),
            defaultDispatcher = get(named(DEFAULT_DISPATCHER))
        )
    }
    viewModel {
        SearchViewModel(
            userRepository = get(),
            playlistRepository = get(),
            artistRepository = get(),
            albumRepository = get(),
            lowMemorySignal = get(),
            ioDispatcher = get(named(IO_DISPATCHER)),
            defaultDispatcher = get(named(DEFAULT_DISPATCHER))
        )
    }
    viewModel { params ->
        UserViewModel(
            profileUsername = params.getOrNull(),
            appPreferences = get(),
            userRepository = get(),
            listensRepository = get(),
            socialRepository = get(),
            playlistDataRepository = get(),
            lowMemorySignal = get(),
            ioDispatcher = get(named(IO_DISPATCHER))
        )
    }
    viewModel { LoginViewModel(get(),get(),get(named(IO_DISPATCHER))) }
}