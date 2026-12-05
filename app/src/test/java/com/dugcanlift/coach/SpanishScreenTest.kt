package com.dugcanlift.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.navigation.compose.rememberNavController
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.ui.adaptive.LocalWindowWidth
import com.dugcanlift.coach.ui.adaptive.WindowWidth
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Under Spanish, the real Roster screen reads its Spanish words, and a sentence built outside
 * composition (through [str]) does too. Every other test runs in English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "es")
class SpanishScreenTest {
    @get:Rule val compose = createComposeRule()
    private val root = Files.createTempDirectory("coach-es").toFile()

    // The application this test started installed Spanish words; later plain JVM tests read
    // English from the table again.
    @After fun tearDown() {
        root.deleteRecursively()
        Words.install(XmlWords())
    }

    @Test fun theRosterReadsSpanish() {
        compose.setContent {
            CompositionLocalProvider(LocalWindowWidth provides WindowWidth.COMPACT) {
                CoachNavHost(repo = ClientRepository(root), navController = rememberNavController())
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Clientes").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodesWithText("Roster").fetchSemanticsNodes().isEmpty())
    }

    @Test fun aSentenceBuiltOutsideCompositionReadsSpanish() {
        assertEquals("Registró hoy", str(R.string.roster_logged_today))
    }
}
