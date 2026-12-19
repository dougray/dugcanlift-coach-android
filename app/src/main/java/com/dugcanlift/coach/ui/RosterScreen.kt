package com.dugcanlift.coach.ui

import androidx.compose.ui.res.pluralStringResource
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.adaptive.LocalVerticalHinge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.data.ImportResult
import com.dugcanlift.coach.data.RemovalOutcome
import com.dugcanlift.coach.data.Roster
import com.dugcanlift.coach.data.RosterLoader
import com.dugcanlift.coach.data.RosterRow
import com.dugcanlift.coach.data.ShareLinkImporter
import com.dugcanlift.coach.ui.theme.DclAccent
import com.dugcanlift.coach.ui.theme.DclAccentText
import com.dugcanlift.coach.ui.theme.DclMuted
import com.dugcanlift.coach.ui.theme.DclText
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The coach's roster: clients quietest-first, a banner naming anyone silent 7+ days, and the
 * paste-a-link entry point (a bottom sheet, or the empty state's own button when there are no
 * clients yet). All the sorting/labelling/banner logic lives in [Roster] -- this composable only
 * renders [Roster.buildViewState]'s output and reacts to user actions.
 *
 * @param onOpen called with a client's id when its row is tapped (navigates to `client/{id}`).
 * @param onImport called with the raw pasted fragment whenever an import is attempted, in
 *   addition to this screen performing the import itself (it already holds [repo]) -- a hook for
 *   callers that need to react to an import attempt beyond this screen's own snackbar/refresh.
 * @param onConnect called when the bottom bar's Connect action is tapped.
 * @param pendingImportFragment a fragment extracted from a tap-to-import intent (App Links or a
 *   share-sheet target) waiting to be imported -- see [com.dugcanlift.coach.MainActivity]. Handled
 *   exactly once via a [LaunchedEffect] keyed on its value, then [onImportHandled] is called to
 *   clear it so the same fragment is never imported twice (e.g. if this screen recomposes, or the
 *   activity is recreated on rotation and redelivers null here since [MainActivity] only sets a
 *   fresh value from a genuinely new intent).
 * @param onImportHandled called once the pending import above has been submitted, so the caller
 *   can clear it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterScreen(
    repo: ClientRepository,
    onOpen: (String) -> Unit,
    onImport: (String) -> Unit,
    onConnect: () -> Unit = {},
    onCook: () -> Unit = {},
    onTrain: () -> Unit = {},
    pendingImportFragment: String? = null,
    onImportHandled: () -> Unit = {},
    showBottomBar: Boolean = true,
    twoPane: Boolean = false,
    selectedClientId: String? = null,
    notice: String? = null,
    onNoticeShown: () -> Unit = {},
    onClientRemoved: (String) -> Unit = {},
    detail: @Composable (clientId: String, reloadKey: Any, onRemoved: (RemovalOutcome) -> Unit) -> Unit = { _, _, _ -> }
) {
    var clients by remember { mutableStateOf<List<Client>>(emptyList()) }
    var showPasteSheet by rememberSaveable { mutableStateOf(false) }
    // Why the last link was refused, while the paste sheet is open to say so.
    var pasteError by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Serialises this screen's loads of `clients` -- see RosterLoader's doc for why this exists.
    // A cold launch through an App Link or the share sheet starts the initial load below and the
    // pending import's post-import reload at effectively the same time, with no ordering between
    // their two Dispatchers.IO reads; without this, whichever finishes last wins, and a slow
    // initial read can overwrite the just-imported client even though it was issued first.
    val loader = remember { RosterLoader() }

    val viewState = remember(clients) { Roster.buildViewState(clients) }
    // The client whose row's long-press menu is open, and the one being confirmed for removal.
    var menuClientId by remember { mutableStateOf<String?>(null) }
    var removingClientId by rememberSaveable { mutableStateOf<String?>(null) }

    // Loads off the main thread; re-fires (fresh disk read) every time this composable is entered
    // fresh -- including on return from ClientScreen, since navigating away disposes this
    // composition and navigating back re-runs it -- so the roster always reflects the latest saves.
    LaunchedEffect(Unit) {
        clients = loader.refresh { withContext(Dispatchers.IO) { repo.all() } }
    }

    // The sheet is a window over the Scaffold, so a snackbar would be drawn behind it: with the
    // sheet open the refusal is said inside it, as Coach iOS says it. A tapped or shared link has
    // no sheet, and keeps the snackbar.
    suspend fun refused(message: Int) {
        if (showPasteSheet) pasteError = message else snackbarHostState.showSnackbar(str(message))
    }

    fun handleSubmit(fragment: String) {
        pasteError = null
        onImport(fragment)
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { ShareLinkImporter.import(fragment, repo) }) {
                is ImportResult.Imported -> {
                    clients = loader.refresh { withContext(Dispatchers.IO) { repo.all() } }
                    showPasteSheet = false
                    snackbarHostState.showSnackbar(
                        plural(R.plurals.roster_imported_days, result.daysImported, result.daysImported, result.clientName)
                    )
                }
                ImportResult.UnsupportedVersion -> refused(R.string.roster_link_newer)
                ImportResult.Malformed -> refused(R.string.roster_link_malformed)
            }
        }
    }

    /** After a removal from the row menu or the detail pane: reload, clear the selection, say how it went. */
    fun handleRemoved(clientId: String, outcome: RemovalOutcome) {
        if (outcome.removed) onClientRemoved(clientId)
        scope.launch {
            clients = loader.refresh { withContext(Dispatchers.IO) { repo.all() } }
            snackbarHostState.showSnackbar(outcome.message)
        }
    }

    // A message from a removal made on the phone's client screen, which has returned here to show it.
    LaunchedEffect(notice) {
        notice?.let { message ->
            onNoticeShown()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Tap-to-import: submit exactly once per non-null value, then hand it back to the caller to
    // clear -- this is what keeps a rotation (which redelivers the same Composable state but not a
    // fresh pendingImportFragment; see MainActivity) from importing the same link twice.
    LaunchedEffect(pendingImportFragment) {
        pendingImportFragment?.let { fragment ->
            handleSubmit(fragment)
            onImportHandled()
        }
    }

    val list: @Composable () -> Unit = {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.roster_roster)) },
                    actions = {
                        TextButton(onClick = { showPasteSheet = true }, colors = dclTextButtonColors()) { Text(stringResource(R.string.roster_paste_a_link)) }
                    }
                )
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(snackbarData = data)
                }
            },
            bottomBar = {
                // From medium width up the navigation rail carries these instead.
                if (showBottomBar) BottomAppBar {
                    // Train and Cook sit beside Connect rather than inside a client,
                    // matching Coach iOS's tab bar. With Train here the two apps
                    // finally offer the same four destinations. The recipe library belongs to the coach,
                    // not to any one client, so reaching it through a client made the
                    // library look like it was theirs -- and made it unreachable at
                    // all until the coach had imported someone.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onTrain, colors = dclTextButtonColors()) { Text(stringResource(R.string.roster_train)) }
                        TextButton(onClick = onCook, colors = dclTextButtonColors()) { Text(stringResource(R.string.roster_cook)) }
                        TextButton(onClick = onConnect, colors = dclTextButtonColors()) { Text(stringResource(R.string.roster_connect)) }
                    }
                }
            }
        ) { padding ->
            if (viewState.rows.isEmpty()) {
                RosterEmptyState(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    onPasteClick = { showPasteSheet = true }
                )
            } else {
                Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                    if (viewState.silentNames.isNotEmpty()) {
                        SilenceBanner(names = viewState.silentNames)
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(viewState.rows, key = { it.client.id }) { row ->
                            RosterRowItem(
                                row = row,
                                selected = twoPane && row.client.id == selectedClientId,
                                onClick = { onOpen(row.client.id) },
                                menuOpen = menuClientId == row.client.id,
                                onLongClick = { menuClientId = row.client.id },
                                onDismissMenu = { menuClientId = null },
                                onRemove = {
                                    menuClientId = null
                                    removingClientId = row.client.id
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (twoPane && viewState.rows.isNotEmpty()) {
        // List + detail. The split normally sits at a fixed list width, but moves onto a
        // separating vertical fold when there is one, so neither pane is drawn across the hinge.
        val hinge = LocalVerticalHinge.current
        val density = LocalDensity.current.density
        var paneStartDp by remember { mutableFloatStateOf(0f) }
        BoxWithConstraints(
            Modifier.fillMaxSize().onGloballyPositioned { paneStartDp = it.positionInWindow().x / density }
        ) {
            val split = AdaptiveLayout.listDetailSplit(paneStartDp, maxWidth.value, hinge)
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier.width(split.listWidthDp.dp).fillMaxHeight()
                        .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                ) { list() }
                if (split.gapDp > 0f) Spacer(Modifier.width(split.gapDp.dp)) else VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (selectedClientId != null) {
                        detail(selectedClientId, clients) { outcome -> handleRemoved(selectedClientId, outcome) }
                    } else {
                        Text(
                            stringResource(R.string.roster_pick_a_client),
                            style = MaterialTheme.typography.bodyLarge,
                            color = DclMuted,
                            modifier = Modifier.align(Alignment.Center).padding(32.dp)
                        )
                    }
                }
            }
        }
    } else {
        list()
    }

    removingClientId?.let { clientId ->
        RemoveClientDialog(
            clientId = clientId,
            repo = repo,
            onDismiss = { removingClientId = null },
            onDone = { outcome ->
                removingClientId = null
                handleRemoved(clientId, outcome)
            }
        )
    }

    if (showPasteSheet) {
        PasteLinkSheet(
            onSubmit = ::handleSubmit,
            onDismissRequest = {
                showPasteSheet = false
                pasteError = null
            },
            error = pasteError?.let { stringResource(it) }
        )
    }
}

@Composable
private fun SilenceBanner(names: List<String>, modifier: Modifier = Modifier) {
    Text(
        text = pluralStringResource(R.plurals.roster_silent, names.size, names.size, names.joinToString(", ")),
        style = MaterialTheme.typography.bodyMedium,
        color = DclAccentText,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun RosterRowItem(
    row: RosterRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    menuOpen: Boolean = false,
    onLongClick: () -> Unit = {},
    onDismissMenu: () -> Unit = {},
    onRemove: () -> Unit = {}
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // A tonal rust fill, as Coach iOS marks the open client (`accentMuted`): `surface`
                // on `background` was about 1.1:1, so the open client could not be picked out.
                .then(if (selected) Modifier.background(DclAccent.copy(alpha = 0.18f)) else Modifier)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.roster_client_actions))
                .semantics { this.selected = selected }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(text = row.client.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = row.label,
                style = MaterialTheme.typography.bodyMedium,
                // The readable rust, not the fill. On the selected row's tint neither rust nor muted
                // reaches 4.5:1 (4.4 / 4.0 for the rust), so the open client's label is body text.
                color = when {
                    selected -> DclText
                    (row.daysSinceLastLogged ?: Int.MAX_VALUE) >= Roster.SILENCE_THRESHOLD_DAYS -> DclAccentText
                    else -> DclMuted
                }
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = onDismissMenu) {
            DropdownMenuItem(text = { Text(stringResource(R.string.roster_remove_client)) }, onClick = onRemove)
        }
    }
}

@Composable
private fun RosterEmptyState(onPasteClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.roster_no_clients_yet),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.roster_paste_to_start),
            style = MaterialTheme.typography.bodyLarge,
            color = DclMuted,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )
        // Filled, not text: the browser build renders a primary action as a
        // solid accent pill. On an empty roster this is the only thing to do,
        // and a text button reads as optional. The one in the top bar stays a
        // text button -- a filled pill in a toolbar shouts.
        Button(onClick = onPasteClick) { Text(stringResource(R.string.roster_paste_a_link)) }
    }
}
