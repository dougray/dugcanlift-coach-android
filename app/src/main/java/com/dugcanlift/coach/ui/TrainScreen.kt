package com.dugcanlift.coach.ui

import androidx.compose.ui.res.pluralStringResource
import com.dugcanlift.coach.str

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import com.dugcanlift.coach.ui.adaptive.BackArrowButton

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.saveable.rememberSaveable
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.adaptive.GridRow
import com.dugcanlift.coach.ui.adaptive.rowMajor
import com.dugcanlift.coach.ui.theme.DclAccentText
import com.dugcanlift.coach.ui.theme.dclCardBorder
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.coach.ui.theme.dclTextFieldColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.PaddingValues
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.EQUIPMENT_FILTERS
import com.dugcanlift.coach.data.ExerciseLibraryStore
import com.dugcanlift.coach.data.LibraryExercise
import com.dugcanlift.coach.data.searchExerciseLibrary
import com.dugcanlift.coach.data.titleCaseAscii
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.data.PlanWeek
import com.dugcanlift.coach.data.EffortStore
import com.dugcanlift.coach.data.PlanPrintout
import com.dugcanlift.coach.data.LB_PER_KG
import com.dugcanlift.coach.data.PrescribedSet
import com.dugcanlift.coach.data.Routine
import com.dugcanlift.coach.data.SentPlanRepository
import com.dugcanlift.coach.data.TrainPlanSend
import com.dugcanlift.coach.data.PrescriptionSides
import com.dugcanlift.coach.data.RoutineEditing
import com.dugcanlift.coach.data.SetSide
import com.dugcanlift.coach.data.SetKind
import com.dugcanlift.coach.data.PrescriptionTypes
import com.dugcanlift.coach.data.RoutineExercise
import com.dugcanlift.coach.data.ScheduledSession
import com.dugcanlift.coach.data.TrainRepository
import com.dugcanlift.coach.data.forClient
import com.dugcanlift.kit.DayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * TRAIN for Coach: the routines a coach writes and the sessions they book onto
 * a client's calendar.
 *
 * Two sections behind one chip row rather than Cook's three -- a routine has no
 * shopping list. Otherwise the shape is deliberately Cook's, down to which
 * state lives where: the picked client is held here, not inside the Schedule
 * section, so switching sections does not lose it.
 */
private enum class TrainSection(private val labelId: Int) {
    ROUTINES(R.string.train_routines), SCHEDULE(R.string.train_schedule);

    val label: String get() = str(labelId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainScreen(
    repo: ClientRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBack: Boolean = true
) {
    val context = LocalContext.current
    val train = remember { TrainRepository(context.filesDir) }
    // What this screen sends is recorded here, so the client page can put it beside what came back.
    val sentPlans = remember { SentPlanRepository(context.filesDir) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var revision by remember { mutableStateOf(0) }
    val library = remember(revision) { train.load() }
    val clients = remember { repo.all() }

    var section by rememberSaveable { mutableStateOf(TrainSection.ROUTINES) }
    // Saved as an id, as Cook does, so a recreated activity reopens the same editor.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = editingId?.let { id -> library.routines.firstOrNull { it.id == id } ?: Routine(id = id, name = "") }
    var confirmingDelete by remember { mutableStateOf<Routine?>(null) }
    var planClientId by rememberSaveable { mutableStateOf(clients.firstOrNull()?.id) }
    // The week on screen, and the week a Send carries. Saved as its first day,
    // as Coach iOS holds `planWeekStart`: a theme change mid-plan should not
    // throw a coach back to today.
    var weekStart by rememberSaveable { mutableStateOf(DayKey.today()) }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.train_train)) },
                navigationIcon = { if (showBack) BackArrowButton(onClick = onBack) }
            )
        }
    ) { padding ->
      BoxWithConstraints(Modifier.padding(padding)) {
        // Below 600 dp every grid here is one column: the phone layout, unchanged.
        val columns = AdaptiveLayout.cardColumns(maxWidth.value - 32f)
        Column(Modifier.padding(horizontal = 16.dp)) {

            if (library.isUnreadable) {
                Text(
                    stringResource(R.string.train_unreadable),
                    style = MaterialTheme.typography.bodyMedium
                )
                return@Column
            }

            // Tabs, not filter chips: these switch between views rather than filter one list,
            // and a tab announces itself as selected to TalkBack.
            PrimaryTabRow(
                selectedTabIndex = section.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                // The labels are text: the readable rust. The indicator keeps the brand fill.
                contentColor = DclAccentText
            ) {
                TrainSection.entries.forEach { entry ->
                    Tab(
                        selected = section == entry,
                        onClick = { section = entry },
                        text = { Text(entry.label, maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            val routinesById = library.routines.associateBy { it.id }
            val clientId = planClientId
            val clientName = clients.firstOrNull { it.id == clientId }?.name
            val booked = clientId?.let { library.sessions.forClient(it) } ?: emptyList()

            when (section) {
                TrainSection.ROUTINES -> RoutineList(
                    routines = library.routines,
                    columns = columns,
                    onAdd = { editingId = Routine(name = "").id },
                    onEdit = { editingId = it.id },
                    onDelete = { confirmingDelete = it },
                    // A copy saved at once under the kit's copy name, then its editor: Cancel keeps it.
                    onDuplicate = { routine ->
                        runCatching { train.duplicate(routine.id) }
                            .onSuccess { copy -> revision++; copy?.let { editingId = it.id } }
                            .onFailure { scope.launch { snackbar.showSnackbar(str(R.string.couldnt_save_copy)) } }
                    }
                )

                TrainSection.SCHEDULE -> {
                    // What the Send would carry, computed once per change rather
                    // than on every recomposition: it filters, builds JSON and
                    // DEFLATEs, and the button, the note and the tap all read the
                    // same answer. Coach iOS computes it into state for the same
                    // reason.
                    val send = remember(revision, clientId, weekStart) {
                        TrainPlanSend.build(
                            clientId = clientId,
                            clientName = clientName,
                            week = PlanWeek(weekStart),
                            sessions = library.sessions,
                            routines = library.routines,
                            coachName = TrainPlanSend.coachName(
                                context.getSharedPreferences("connect", android.content.Context.MODE_PRIVATE)
                                    .getString("coachName", "")
                            )
                        )
                    }
                    ScheduleList(
                        clients = clients,
                        selectedClientId = clientId,
                        onPickClient = { planClientId = it },
                        clientName = clientName,
                        week = PlanWeek(weekStart),
                        onWeek = { weekStart = it.startDayKey },
                        sessions = booked,
                        routinesById = routinesById,
                        routines = library.routines,
                        send = send,
                        onBook = { routine, day ->
                            train.upsertSession(
                                ScheduledSession(
                                    clientId = clientId ?: return@ScheduleList,
                                    dayKey = day,
                                    routineId = routine.id
                                )
                            )
                            revision++
                        },
                        onRemove = { train.deleteSession(it.id); revision++ },
                        onSend = {
                            // What was sent, kept: this link is built fresh on every render and a
                            // routine edited tomorrow leaves the store no longer saying what the
                            // client got. Filed when the chooser opens, because that is the last
                            // moment this app can see (see TrainPlanSend.sentPlan), and off the
                            // main thread because it is a read-modify-write of a file.
                            send.sentPlan(java.util.UUID.randomUUID().toString(), System.currentTimeMillis() / 1000)
                                ?.let { row ->
                                    scope.launch(Dispatchers.IO) {
                                        // A record that cannot be written must never stop a plan
                                        // being sent, and must never be written over an unreadable
                                        // file -- SentPlanRepository.record throws rather than
                                        // saving an empty read over the real one.
                                        runCatching { sentPlans.record(row) }
                                    }
                                }
                            // Cook's Send, mechanism for mechanism: a plain-text
                            // ACTION_SEND through the chooser, so a coach picks
                            // the mail or message app they already use with this
                            // client. Nothing is copied to a server on the way.
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, send.message)
                            }
                            context.startActivity(
                                android.content.Intent.createChooser(intent, str(R.string.send_this_week))
                            )
                        },
                        onPrint = {
                            // Paper, for the client who wants it printed. Not a send:
                            // nothing is recorded, because a printout is not a plan the
                            // client's app received.
                            val week = PlanWeek(weekStart)
                            val locale = java.util.Locale.getDefault()
                            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
                            val coach = context.getSharedPreferences("connect", android.content.Context.MODE_PRIVATE)
                                .getString("coachName", "")
                            val name = clientName ?: str(R.string.printout_plan)
                            val lines = PlanPrintout.lines(
                                clientName = name,
                                weekStart = weekStart,
                                coachName = coach,
                                // Effort reads as the cards read it: "@8", or "RIR 2" under Connect's RIR.
                                days = PlanPrintout.days(week, clientId ?: return@ScheduleList,
                                                         library.sessions, library.routines,
                                                         EffortStore.get(context).scale.value),
                                dayTitle = { PlanPrintout.dayTitle(it, locale, pattern) }
                            )
                            PlanPrintoutDocument.print(context, PlanPrintout.fileName(name, weekStart), lines)
                        },
                        columns = columns
                    )
                }
            }
        }
      }
    }

    editing?.let { routine ->
        RoutineEditor(
            routine = routine,
            onCancel = { editingId = null },
            onSave = {
                train.upsertRoutine(it)
                editingId = null
                revision++
                scope.launch { snackbar.showSnackbar(str(R.string.saved_name, it.name)) }
            }
        )
    }

    confirmingDelete?.let { routine ->
        val booked = library.sessions.count { it.routineId == routine.id }
        AlertDialog(
            onDismissRequest = { confirmingDelete = null },
            title = { Text(stringResource(R.string.delete_name_title, routine.name)) },
            text = {
                Text(
                    if (booked > 0)
                        pluralStringResource(R.plurals.train_delete_removes_sessions, booked, booked)
                    else stringResource(R.string.cannot_be_undone)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    train.deleteRoutine(routine.id); confirmingDelete = null; revision++
                }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = null }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_keep)) } }
        )
    }
}

@Composable
private fun RoutineList(
    routines: List<Routine>,
    columns: Int,
    onAdd: () -> Unit,
    onEdit: (Routine) -> Unit,
    onDelete: (Routine) -> Unit,
    onDuplicate: (Routine) -> Unit
) {
    Button(onClick = onAdd, modifier = Modifier.wideButton(columns)) { Text(stringResource(R.string.train_write_a_routine)) }
    Spacer(Modifier.height(12.dp))

    if (routines.isEmpty()) {
        Text(
            stringResource(R.string.train_no_routines),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    val card: @Composable (Routine, Modifier) -> Unit = { routine, modifier ->
        Card(modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Text(routine.name.ifBlank { stringResource(R.string.untitled) }, style = MaterialTheme.typography.titleMedium)
                Text(
                    pluralStringResource(R.plurals.train_exercise_count, routine.exercises.size, routine.exercises.size) + " · " +
                        pluralStringResource(R.plurals.train_set_count, routine.setCount, routine.setCount),
                    style = MaterialTheme.typography.bodySmall
                )
                if (routine.exercises.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    // A superset or circuit member carries its place in it, "A1 Bench Press",
                    // as Coach web's workout list does.
                    val groupLabels = PrescriptionTypes.groupLabels(routine.exercises)
                    Text(
                        routine.exercises.withIndex().joinToString(", ") { (i, e) ->
                            groupLabels[i]?.let { "${it.member} ${e.displayName}" } ?: e.displayName
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onEdit(routine) }, colors = dclOutlinedButtonColors()) { Text(stringResource(R.string.train_edit)) }
                    TextButton(
                        onClick = { onDuplicate(routine) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.duplicate_name, routine.name.ifBlank { str(R.string.untitled) }) },
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.train_duplicate)) }
                    TextButton(onClick = { onDelete(routine) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_delete)) }
                }
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (columns == 1) {
            items(routines, key = { it.id }) { routine -> card(routine, Modifier) }
        } else {
            items(rowMajor(routines, columns), key = { row -> row.first().id }) { row ->
                GridRow(row, columns) { routine -> card(routine, Modifier.fillMaxHeight()) }
            }
        }
    }
}

/**
 * A client's week: which routine is booked on which day, and the link that
 * sends it.
 *
 * The week is Coach iOS's `TrainPlanView` and Coach web's training week --
 * seven days from a start a coach can move, a day at a time down the list on a
 * phone and side by side where there is room. What the Send carries is
 * [TrainPlanSend]'s decision, not this composable's; this only draws it.
 */
@Composable
private fun ScheduleList(
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    clientName: String?,
    week: PlanWeek,
    onWeek: (PlanWeek) -> Unit,
    sessions: List<ScheduledSession>,
    routinesById: Map<String, Routine>,
    routines: List<Routine>,
    send: TrainPlanSend,
    onBook: (Routine, String) -> Unit,
    onRemove: (ScheduledSession) -> Unit,
    onSend: () -> Unit,
    onPrint: () -> Unit,
    columns: Int = 1
) {
    if (clients.isEmpty()) {
        Text(
            stringResource(R.string.train_no_clients),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    Text(stringResource(R.string.train_booking_for), style = MaterialTheme.typography.labelMedium)
    Spacer(Modifier.height(4.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        clients.forEach { client ->
            FilterChip(
                selected = client.id == selectedClientId,
                onClick = { onPickClient(client.id) },
                label = { Text(client.name) }
            )
        }
    }
    Spacer(Modifier.height(12.dp))

    if (clientName == null) {
        Text(stringResource(R.string.train_pick_a_client_to_book), style = MaterialTheme.typography.bodyMedium)
        return
    }

    if (routines.isEmpty()) {
        Text(stringResource(R.string.train_write_a_routine_first_a),
             style = MaterialTheme.typography.bodyMedium)
        return
    }

    // ‹ This week ›, the control Coach iOS shares between Cook's and Train's
    // plan screens so a coach learns it once.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        TextButton(onClick = { onWeek(week.advanced(-1)) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_earlier)) }
        Text(
            week.label(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
        TextButton(onClick = { onWeek(week.advanced(1)) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_later)) }
    }
    Spacer(Modifier.height(8.dp))

    // Only with something booked to send: a link offering nothing is an import
    // prompt on a client's phone that adds nothing, which is Coach iOS's reason
    // for gating the same button.
    if (send.isSendable) {
        Button(onClick = onSend, modifier = Modifier.wideButton(columns)) {
            Text(stringResource(R.string.send_this_week_to, clientName))
        }
        Spacer(Modifier.height(4.dp))
    }
    // Beside Send, as Coach iOS has it, and shown for any booking this week --
    // a booking whose routine is gone prints as "Removed workout", as iOS's does.
    if (sessions.any { it.dayKey in week.days }) {
        OutlinedButton(
            onClick = onPrint,
            modifier = Modifier.wideButton(columns),
            colors = dclOutlinedButtonColors()
        ) {
            Text(stringResource(R.string.train_print_or_save_as_pdf))
        }
        Spacer(Modifier.height(4.dp))
    }
    Text(
        send.note,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (send.removedBookings > 0) {
        Text(
            pluralStringResource(R.plurals.train_removed_bookings, send.removedBookings, send.removedBookings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(12.dp))

    val dayCard: @Composable (String, Modifier) -> Unit = { day, modifier ->
        Card(modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Text(formatShortDay(day), style = MaterialTheme.typography.titleSmall)
                Text(day, style = MaterialTheme.typography.bodySmall)
                val booked = sessions.filter { it.dayKey == day }
                if (booked.isEmpty()) {
                    Text(stringResource(R.string.train_rest), style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                booked.forEach { session ->
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            // Coach iOS's name for a booking whose template is
                            // gone. It is dropped from the link rather than sent
                            // as a day carrying nothing.
                            routinesById[session.routineId]?.name?.ifBlank { stringResource(R.string.untitled) } ?: stringResource(R.string.removed_workout),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(onClick = { onRemove(session) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_remove)) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                BookMenu(routines = routines, onBook = { onBook(it, day) })
            }
        }
    }

    val days = week.days
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (columns == 1) {
            items(days, key = { it }) { day -> dayCard(day, Modifier) }
        } else {
            items(rowMajor(days, columns), key = { row -> "day-${row.first()}" }) { row ->
                GridRow(row, columns) { day -> dayCard(day, Modifier.fillMaxHeight()) }
            }
        }
    }
}

/** "Book" on a day, and the routines it can book, as one menu. */
@Composable
private fun BookMenu(routines: List<Routine>, onBook: (Routine) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, colors = dclOutlinedButtonColors()) { Text(stringResource(R.string.train_book)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            routines.forEach { routine ->
                DropdownMenuItem(
                    text = { Text(routine.name.ifBlank { stringResource(R.string.untitled) }) },
                    onClick = { open = false; onBook(routine) }
                )
            }
        }
    }
}

/**
 * One exercise per line, `name | equipment | sets x reps @ kg`, which is the
 * shortest thing that still round-trips through [Routine] without inventing a
 * multi-screen editor. Weights are kilograms, as stored -- see `Train.kt`.
 *
 * Under the box, each exercise it names gets its sides (PLAN-FORMAT "Sides"):
 * an "Each side" toggle, and a Both / L / R control per set that stays out of
 * sight until the exercise is each side or the coach taps "Set a side" -- so a
 * bench press looks exactly as it always did.
 *
 * And its set types (PLAN-FORMAT "Set types"): "Superset with next" beside
 * "Each side" on every exercise but the last (joining onto a superset makes a
 * circuit; tapping again splits), a "Superset A · A1" line over a grouped
 * exercise, and a Straight / Drop / Rest-pause control on every set but the
 * first, out of sight in the same way until a set has a kind or the coach taps
 * "Drop / rest-pause". The rules are [PrescriptionSides], [PrescriptionTypes]
 * and [RoutineEditing]; this only draws them.
 */
@Composable
private fun RoutineEditor(routine: Routine, onCancel: () -> Unit, onSave: (Routine) -> Unit) {
    val context = LocalContext.current
    val eachSideChoices = remember { EachSideChoices(context) }
    var name by rememberSaveable(routine.id) { mutableStateOf(routine.name) }
    var lines by rememberSaveable(routine.id) {
        mutableStateOf(routine.exercises.joinToString("\n", transform = RoutineEditing::renderLine))
    }
    // Held as JSON text: what rememberSaveable can put in a Bundle is what
    // survives a theme change with the editor open.
    var sidesText by rememberSaveable(routine.id) { mutableStateOf(RoutineEditing.encode(RoutineEditing.initial(routine))) }
    val sides = remember(sidesText) { RoutineEditing.decode(sidesText) }
    val parsed = remember(lines) { parseExercises(lines) }
    val keys = remember(parsed) { RoutineEditing.keys(parsed) }
    val edited = RoutineEditing.apply(parsed, routine, sides, eachSideChoices::get)
    fun update(index: Int, change: (RoutineEditing.ExerciseSides) -> RoutineEditing.ExerciseSides) {
        val key = keys[index]
        val current = RoutineEditing.sidesFor(sides, key, parsed[index], eachSideChoices::get)
        // An exercise that has not been touched yet starts from the sets it has.
        var base = current
        if (base.sides.isEmpty()) base = base.copy(sides = edited[index].sets.map { it.side })
        if (base.kinds.isEmpty()) base = base.copy(kinds = edited[index].sets.map { it.kind })
        sidesText = RoutineEditing.encode(sides + (key to change(base)))
    }
    val groupLabels = PrescriptionTypes.groupLabels(edited)
    val wireGroups = edited.map { it.group }

    // Against the routine itself, not a first-composition snapshot, so an edit
    // still counts after a rotation.
    val changed = name != routine.name ||
        lines != routine.exercises.joinToString("\n", transform = RoutineEditing::renderLine) ||
        sidesText != RoutineEditing.encode(RoutineEditing.initial(routine))
    var confirmingDiscard by rememberSaveable(routine.id) { mutableStateOf(false) }
    val requestCancel = { if (changed) confirmingDiscard = true else onCancel() }
    AlertDialog(
        onDismissRequest = requestCancel,
        properties = EditorDialogProperties,
        title = { Text(stringResource(if (routine.name.isBlank()) R.string.train_new_routine else R.string.train_edit_routine)) },
        text = {
            // Scrolls: the picker below can add forty rows to this dialog, and
            // an AlertDialog's own content does not scroll for you.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                                  label = { Text(stringResource(R.string.train_name)) }, singleLine = true, colors = dclTextFieldColors())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = lines, onValueChange = { lines = it },
                    label = { Text(stringResource(R.string.train_one_exercise_per_line_weights)) },
                    supportingText = { Text(stringResource(R.string.train_bench_barbell_3_x_8)) },
                    colors = dclTextFieldColors()
                )
                edited.forEachIndexed { index, exercise ->
                    Spacer(Modifier.height(12.dp))
                    ExerciseSidesEditor(
                        exercise = exercise,
                        asked = sides[keys[index]]?.asked == true,
                        onEachSide = { on ->
                            eachSideChoices.set(exercise.name, exercise.equipment, on)
                            update(index) { it.copy(eachSide = on) }
                        },
                        onAsk = { update(index) { it.copy(asked = true) } },
                        onSide = { setIndex, side -> update(index) { RoutineEditing.withSide(it, setIndex, side) } },
                        groupLabel = groupLabels[index],
                        // The last exercise has no next to join.
                        groupedWithNext = if (index + 1 < edited.size) PrescriptionTypes.groupedWithNext(wireGroups, index) else null,
                        onGroupedWithNext = { on ->
                            sidesText = RoutineEditing.encode(
                                RoutineEditing.withGroupedWithNext(sides, parsed, index, on, eachSideChoices::get))
                        },
                        askedKinds = sides[keys[index]]?.askedKinds == true,
                        onAskKinds = { update(index) { it.copy(askedKinds = true) } },
                        onKind = { setIndex, kind -> update(index) { RoutineEditing.withKind(it, setIndex, kind) } }
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                ExerciseLibraryPicker(
                    onPick = { exercise ->
                        // Appended rather than inserted at the cursor: the box
                        // is a whole routine, and a picked exercise goes at the
                        // end of it like a typed one would.
                        lines = if (lines.isBlank()) exercise.routineLine
                        else lines.trimEnd('\n') + "\n" + exercise.routineLine
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    // Through RoutineEditing, not straight from the box: an
                    // unchanged line keeps its ramp and its note.
                    onSave(routine.copy(name = name.trim(), exercises = edited))
                },
                colors = dclTextButtonColors()
            ) { Text(stringResource(R.string.train_save)) }
        },
        dismissButton = { TextButton(onClick = requestCancel, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_cancel)) } }
    )
    // After the editor's dialog, so it is stacked on top of it even when both are composed
    // at once, as after a rotation or a dark-mode change. Before it, it came back underneath,
    // where nobody could see it, and Cancel and Back did nothing.
    if (confirmingDiscard) {
        DiscardChangesDialog(
            what = routine.name.ifBlank { stringResource(R.string.train_this_routine) },
            onKeepEditing = { confirmingDiscard = false },
            onDiscard = { confirmingDiscard = false; onCancel() }
        )
    }
}

/**
 * One exercise's sides and set types: its group ("Superset A · A1"), its name
 * and what it asks for ("3 × 30 × 8 each side + 1 L"), the "Each side" and
 * "Superset with next" toggles, and -- once shown -- a row per set reading
 * "30 × 8 L drop" with its Both / L / R and Straight / Drop / Rest-pause
 * controls.
 *
 * [groupedWithNext] is null on the last exercise, which has no next to join.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseSidesEditor(
    exercise: RoutineExercise,
    asked: Boolean,
    onEachSide: (Boolean) -> Unit,
    onAsk: () -> Unit,
    onSide: (Int, SetSide?) -> Unit,
    groupLabel: PrescriptionTypes.GroupLabel?,
    groupedWithNext: Boolean?,
    onGroupedWithNext: (Boolean) -> Unit,
    askedKinds: Boolean,
    onAskKinds: () -> Unit,
    onKind: (Int, SetKind?) -> Unit
) {
    // "@8", or "RIR 2" when Connect shows effort as RIR. The template still stores RPE.
    val context = LocalContext.current
    val effort by remember(context) { EffortStore.get(context) }.scale.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        groupLabel?.let {
            Text(it.text, style = MaterialTheme.typography.labelMedium, color = DclAccentText)
        }
        Text(exercise.displayName, style = MaterialTheme.typography.titleSmall)
        Text(
            PrescriptionSides.summary(exercise, effort) + weightUnitSuffix(exercise.sets),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val shown = PrescriptionSides.showsSides(exercise, asked)
        // A first set never has a kind, so an exercise of one set has nothing to offer.
        val kindsShown = exercise.sets.size > 1 && PrescriptionTypes.showsKinds(exercise, askedKinds)
        // Flows onto a second line at phone width rather than squeezing four controls into one.
        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = exercise.eachSide,
                onClick = { onEachSide(!exercise.eachSide) },
                label = { Text(stringResource(R.string.train_each_side)) },
                modifier = Modifier.semantics {
                    stateDescription = if (exercise.eachSide) str(R.string.train_each_side_on)
                    else str(R.string.train_each_side_off)
                }
            )
            if (groupedWithNext != null) {
                FilterChip(
                    selected = groupedWithNext,
                    onClick = { onGroupedWithNext(!groupedWithNext) },
                    label = { Text(stringResource(R.string.train_superset_with_next)) },
                    modifier = Modifier.semantics {
                        stateDescription = if (groupedWithNext) str(R.string.train_grouped_on)
                        else str(R.string.train_grouped_off)
                    }
                )
            }
            if (!shown && exercise.sets.isNotEmpty()) {
                TextButton(onClick = onAsk, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_set_a_side)) }
            }
            if (!kindsShown && exercise.sets.size > 1) {
                TextButton(onClick = onAskKinds, colors = dclTextButtonColors()) { Text(stringResource(R.string.train_drop_rest_pause)) }
            }
        }
        if (shown || kindsShown) {
            // Beside the set where there is room; on a line of its own under it
            // at phone width, where a column beside it squeezed "14 × 8" onto
            // three lines -- Coach web's rule for the same control.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val beside = maxWidth >= 380.dp
                Column {
                    exercise.sets.forEachIndexed { i, set ->
                        val label: @Composable (Modifier) -> Unit = { modifier ->
                            Text(
                                "${i + 1}.  ${PrescriptionSides.setText(set, effort)}${weightUnitSuffix(listOf(set))}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = modifier
                            )
                        }
                        // The first set has no kind control: there is no set before it
                        // to drop from or pause after.
                        val hasKind = kindsShown && i > 0
                        val control: @Composable () -> Unit = {
                            if (shown) SideControl(i, set.side) { onSide(i, it) }
                        }
                        if (beside && !hasKind) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                label(Modifier.weight(1f))
                                control()
                            }
                        } else {
                            // Two controls never fit beside a set's numbers; both go under it.
                            Spacer(Modifier.height(4.dp))
                            label(Modifier)
                            control()
                            if (hasKind) {
                                if (shown) Spacer(Modifier.height(4.dp))
                                KindControl(i, set.kind) { onKind(i, it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * " (kg)" after a prescription that carries a weight. [PrescriptionSides]'
 * text is shared with Coach web's port and pinned by tests, so the unit is
 * said here, where the coach reads it.
 */
internal fun weightUnitSuffix(sets: List<PrescribedSet>): String =
    if (sets.any { it.targetWeightKg != null }) " (kg)" else ""

/** Both / L / R for one set, the chosen segment filled. */
@Composable
private fun SideControl(setIndex: Int, current: SetSide?, onChoose: (SetSide?) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        val choices = listOf<Pair<SetSide?, String>>(
            null to stringResource(R.string.side_both),
            SetSide.LEFT to SetSide.LEFT.short,
            SetSide.RIGHT to SetSide.RIGHT.short
        )
        choices.forEachIndexed { c, (side, label) ->
            SegmentedButton(
                selected = current == side,
                onClick = { onChoose(side) },
                shape = SegmentedButtonDefaults.itemShape(index = c, count = choices.size),
                icon = {},
                modifier = Modifier.semantics {
                    contentDescription = str(R.string.train_set_side_description, setIndex + 1, side?.label ?: str(R.string.train_both_sides))
                }
            ) { Text(label, maxLines = 1) }
        }
    }
}

/** Straight / Drop / Rest-pause for one set after the first, the chosen segment filled. */
@Composable
private fun KindControl(setIndex: Int, current: SetKind?, onChoose: (SetKind?) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        val choices = listOf<Pair<SetKind?, String>>(null to stringResource(R.string.set_kind_straight)) + SetKind.entries.map { it to it.displayName }
        choices.forEachIndexed { c, (kind, label) ->
            SegmentedButton(
                selected = current == kind,
                onClick = { onChoose(kind) },
                shape = SegmentedButtonDefaults.itemShape(index = c, count = choices.size),
                icon = {},
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics {
                    contentDescription = str(R.string.train_set_side_description, setIndex + 1, when (kind) {
                        null -> str(R.string.train_kind_straight_description)
                        SetKind.DROP -> str(R.string.train_kind_drop_description)
                        SetKind.REST_PAUSE -> str(R.string.train_kind_rest_pause_description)
                    })
                }
            ) {
                // A third of the dialog each: "Descendente" needs the tight spacing, and
                // "Descanso-pausa" a second line. The zero-width space puts that break at the
                // hyphen; without it Android splits the last word ("pau-sa").
                Text(label.replace("-", "-\u200B"), maxLines = 2, textAlign = TextAlign.Center,
                    style = LocalTextStyle.current.copy(letterSpacing = 0.sp))
            }
        }
    }
}

/**
 * The coach's own answer to "Each side" for a lift, kept once given, so the
 * next time that lift is written the toggle starts where they left it rather
 * than where the name guesses. Keyed `name|equipment`, as LIFT keys its
 * per-side preference. On this device only: Coach web keeps its copy in its
 * own settings.
 */
private class EachSideChoices(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("coach_settings", android.content.Context.MODE_PRIVATE)
    private fun key(lift: String) = "each_side|$lift"
    fun get(lift: String): Boolean? = if (prefs.contains(key(lift))) prefs.getBoolean(key(lift), false) else null
    fun set(name: String, equipment: String, on: Boolean) {
        prefs.edit().putBoolean(key(PrescriptionSides.eachSideKey(name, equipment)), on).apply()
    }
}

/**
 * `name | equipment | sets x reps @ kg`, every part after the name optional.
 *
 * Internal rather than private so it can be tested directly: it is the one
 * piece of this screen with rules rather than layout.
 */
internal fun parseExercises(text: String): List<RoutineExercise> =
    text.lines().mapNotNull { raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@mapNotNull null
        val parts = line.split("|").map { it.trim() }
        val name = parts.getOrNull(0).orEmpty()
        if (name.isEmpty()) return@mapNotNull null
        val equipment = parts.getOrNull(1).orEmpty()
        val scheme = parts.getOrNull(2).orEmpty()

        // "3 x 8 @ 60 kg" -- sets, reps, load. A load with no unit is
        // kilograms, as stored; "@ 135 lb" is converted, so a coach who thinks
        // in pounds can say so rather than prescribe 2.2x the weight. A line
        // with no scheme is an exercise with no prescribed sets, which is a
        // legitimate thing to write down and not an error.
        val load = parseLoadKg(scheme.substringAfter("@", ""))
        val counts = scheme.substringBefore("@").split("x", "X")
            .mapNotNull { it.trim().toIntOrNull() }
        val setCount = counts.getOrNull(0) ?: 0
        val reps = counts.getOrNull(1)
        RoutineExercise(
            name = name,
            equipment = equipment,
            sets = List(setCount) { PrescribedSet(targetWeightKg = load, targetReps = reps) }
        )
    }

/**
 * "60", "60 kg", "60kg", "135 lb", "135 lbs" -> kilograms. Bare numbers are
 * kilograms; anything else after the number is not a load.
 */
internal fun parseLoadKg(text: String): Double? {
    val match = Regex("""^\s*([0-9]+(?:[.,][0-9]+)?)\s*(kg|kgs|lb|lbs)?\s*$""", RegexOption.IGNORE_CASE)
        .matchEntire(text) ?: return null
    val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
    return if (match.groupValues[2].lowercase().startsWith("lb")) number / LB_PER_KG else number
}

/**
 * Search over the bundled 873, appending a correctly-spelled `name | equipment`
 * line to the routine box.
 *
 * It sits under the text box rather than replacing it. Writing a whole routine
 * as six lines of text is the fast path and stays the fast path; this is for
 * the name you want spelled the way the client's app spells it, which is every
 * name that has to line up with a logged set.
 *
 * Typing a line by hand still works, and still works when the asset fails to
 * load. A coach's own vocabulary is not an error.
 */
@Composable
private fun ExerciseLibraryPicker(onPick: (LibraryExercise) -> Unit) {
    val context = LocalContext.current

    var library by remember { mutableStateOf<List<LibraryExercise>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        library = ExerciseLibraryStore.load(context)
        loadError = ExerciseLibraryStore.lastError
        loading = false
    }

    val results = remember(library, query, filter) {
        library?.let { searchExerciseLibrary(it, query, filter) }.orEmpty()
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(stringResource(R.string.train_find_an_exercise)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = dclTextFieldColors()
    )

    Spacer(Modifier.height(8.dp))

    when {
        loading -> Text(stringResource(R.string.train_loading_the_exercise_library),
                        style = MaterialTheme.typography.bodySmall)

        loadError != null -> Text(
            stringResource(R.string.train_library_failed, loadError.toString()),
            style = MaterialTheme.typography.bodySmall
        )

        else -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = filter.isEmpty(), onClick = { filter = "" },
                           label = { Text(stringResource(R.string.train_all)) })
                EQUIPMENT_FILTERS.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = if (filter == option) "" else option },
                        label = { Text(titleCaseAscii(option)) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (results.isEmpty()) {
                Text(stringResource(R.string.train_nothing_matches_that), style = MaterialTheme.typography.bodySmall)
            } else {
                results.forEach { hit ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.train_add_to_routine)) { onPick(hit) }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(hit.name, style = MaterialTheme.typography.bodyMedium)
                        Text(hit.detailLabel, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
