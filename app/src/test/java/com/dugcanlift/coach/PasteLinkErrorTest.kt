package com.dugcanlift.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.ui.adaptive.LocalWindowWidth
import com.dugcanlift.coach.ui.adaptive.WindowWidth
import java.nio.file.Files
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A refused pasted link says why inside the paste sheet. A snackbar would be drawn behind the
 * sheet, where the coach cannot see it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PasteLinkErrorTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var root: java.io.File

    @Before fun setUp() {
        root = Files.createTempDirectory("coach-paste").toFile()
    }

    @After fun tearDown() {
        root.deleteRecursively()
    }

    private fun paste(link: String) {
        compose.setContent {
            CompositionLocalProvider(LocalWindowWidth provides WindowWidth.COMPACT) {
                CoachNavHost(repo = ClientRepository(root), navController = rememberNavController())
            }
        }
        compose.onAllNodesWithText(str(R.string.roster_paste_a_link)).onFirst().performClick()
        compose.onNode(hasSetTextAction()).performTextInput(link)
        compose.onNodeWithText(str(R.string.paste_import)).performClick()
    }

    private fun assertSaidInTheSheet(message: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText(message) and hasAnySibling(hasText(str(R.string.paste_import_log))))
            .assertExists()
    }

    @Test fun aMalformedLinkIsSaidInTheSheet() {
        paste("1zAAAA")
        assertSaidInTheSheet(str(R.string.roster_link_malformed))
    }

    @Test fun aNewerLinkIsSaidInTheSheet() {
        paste("9zAAAA")
        assertSaidInTheSheet(str(R.string.roster_link_newer))
    }
}
