package org.listenbrainz.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import org.listenbrainz.shared.model.AppNavigationItem
import org.listenbrainz.shared.navigation.NavigationItem
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeNavigatorTest {
    @Test
    fun repeatedSettingsCloseKeepsFeedSelected() {
        val navigator = navigatorOnFeed()
        navigator.navigate(NavigationItem.SettingsScreen)

        navigator.closeSettings()
        navigator.closeSettings()

        assertEquals(AppNavigationItem.Feed, navigator.currentTab)
        assertEquals(NavigationItem.FeedScreen, navigator.feedDestination())
    }

    @Test
    fun staleSettingsCloseLeavesAnotherScreenOpen() {
        val navigator = navigatorOnFeed()
        navigator.navigate(NavigationItem.SearchScreen)

        navigator.closeSettings()

        assertEquals(AppNavigationItem.Feed, navigator.currentTab)
        assertEquals(NavigationItem.SearchScreen, navigator.feedDestination())
    }

    @Test
    fun backClosesSettingsThenReturnsFromFeedRootToStartTab() {
        val navigator = navigatorOnFeed()
        navigator.navigate(NavigationItem.SettingsScreen)

        navigator.pop()

        assertEquals(AppNavigationItem.Feed, navigator.currentTab)
        assertEquals(NavigationItem.FeedScreen, navigator.feedDestination())

        navigator.pop()

        assertEquals(AppNavigationItem.Profile, navigator.currentTab)
    }

    private fun navigatorOnFeed() = HomeNavigator(
        tabStacks = mapOf(
            AppNavigationItem.Profile to NavBackStack<NavKey>(NavigationItem.ProfileScreen()),
            AppNavigationItem.Feed to NavBackStack<NavKey>(NavigationItem.FeedScreen)
        ),
        startTab = mutableStateOf<AppNavigationItem>(AppNavigationItem.Profile),
        selectedTabRoute = mutableStateOf<String?>(null)
    ).apply { selectTab(AppNavigationItem.Feed) }

    private fun HomeNavigator.feedDestination() = tabStacks.getValue(AppNavigationItem.Feed).last()
}
