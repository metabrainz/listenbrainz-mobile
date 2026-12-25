package org.listenbrainz.android.navigation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.listenbrainz.shared.ui.navigation.isLoggedInUser

class OwnProfileLinkTest {

    @Test
    fun `same username is the logged in user`() {
        assertTrue(isLoggedInUser(username = "rob", loggedInUsername = "rob"))
    }

    @Test
    fun `usernames match regardless of case`() {
        assertTrue(isLoggedInUser(username = "Rob", loggedInUsername = "rob"))
    }

    @Test
    fun `another username is not the logged in user`() {
        assertFalse(isLoggedInUser(username = "alice", loggedInUsername = "rob"))
    }

    @Test
    fun `look-alike letters are different users`() {
        assertFalse(isLoggedInUser(username = "rıb", loggedInUsername = "rib"))
    }

    @Test
    fun `nobody is the logged in user when logged out`() {
        assertFalse(isLoggedInUser(username = "rob", loggedInUsername = null))
        assertFalse(isLoggedInUser(username = "", loggedInUsername = ""))
    }
}
