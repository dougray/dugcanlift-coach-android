package com.dugcanlift.coach.ui

import android.provider.Settings

import android.os.Build

import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import com.dugcanlift.coach.ui.adaptive.BackArrowButton

import com.dugcanlift.coach.data.AppAppearance
import com.dugcanlift.coach.data.AppearanceStore
import com.dugcanlift.coach.data.EffortStore
import com.dugcanlift.kit.EffortScale
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Row
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.saveable.rememberSaveable
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.data.BackupOutcome
import com.dugcanlift.coach.data.BackupService
import com.dugcanlift.coach.data.CookRepository
import com.dugcanlift.coach.data.RoadPickRepository
import com.dugcanlift.coach.data.SentPlanRepository
import com.dugcanlift.coach.data.TrainRepository
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.liftmap.MapsCard
import com.dugcanlift.liftmap.StreetStore
import java.io.File
import kotlinx.coroutines.launch
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.coach.ui.theme.dclTextFieldColors

private const val PREFS_NAME = "connect"
private const val PREF_COACH_NAME = "coachName"
private const val PREF_COACH_EMAIL = "coachEmail"
private const val BACKUP_FILENAME = "coach-backup.json"

/**
 * Coach iOS's own [inviteText] wording (coach-ios/Sources/App/ConnectView.swift). With no name set
 * it reads "I'm your coach on LIFT" -- substituting "your coach" as the name produced
 * "I'm your coach, your coach on LIFT". An empty email reads as "[enter your email above]".
 */
internal fun inviteText(coachName: String, coachEmail: String): String {
    val intro = if (coachName.isBlank()) str(R.string.invite_intro_unnamed)
    else str(R.string.invite_intro_named, coachName.trim())
    val email = coachEmail.ifEmpty { str(R.string.invite_email_placeholder) }
    return str(R.string.invite_text, intro, email)
}

/**
 * What a restore will replace, counted, so a mis-picked file is caught before it lands rather
 * than explained after.
 */
internal fun restoreWarning(clients: Int, recipes: Int, routines: Int): String {
    return str(
        R.string.restore_warning,
        plural(R.plurals.clients_count, clients),
        plural(R.plurals.recipes_count, recipes),
        plural(R.plurals.routines_count, routines)
    )
}

/** Where this device's own copy of the opaque library (recipes/meals/routines/sessions) from the
 * most recent restore is kept, so a later Save Backup can carry it back out untouched -- otherwise
 * the round trip promised by `BackupCodec` would only hold within a single restore-then-export
 * call, not across app runs. See `PreservedLibraryStore` for the load/update rules. */
private fun preservedLibraryFile(context: Context) = File(context.filesDir, "preserved-library.json")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(repo: ClientRepository, onBack: () -> Unit, showBack: Boolean = true) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val appearanceStore = remember { AppearanceStore.get(context) }
    val appearance by appearanceStore.appearance.collectAsState()
    val effortStore = remember { EffortStore.get(context) }
    val effort by effortStore.scale.collectAsState()

    var coachName by remember { mutableStateOf(prefs.getString(PREF_COACH_NAME, "") ?: "") }
    var coachEmail by remember { mutableStateOf(prefs.getString(PREF_COACH_EMAIL, "") ?: "") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var statusIsError by rememberSaveable { mutableStateOf(false) }

    fun updateCoachName(value: String) {
        coachName = value
        prefs.edit().putString(PREF_COACH_NAME, value).apply()
    }
    fun updateCoachEmail(value: String) {
        coachEmail = value
        prefs.edit().putString(PREF_COACH_EMAIL, value).apply()
    }

    // All the file work lives in BackupService, off the main thread -- these callbacks do nothing
    // but launch it and render the outcome. See BackupService for why.
    val scope = rememberCoroutineScope()
    val backups = remember(repo, context) {
        BackupService(repo, preservedLibraryFile(context),
                      CookRepository(context.filesDir), TrainRepository(context.filesDir),
                      RoadPickRepository(context.filesDir), SentPlanRepository(context.filesDir))
    }

    fun show(outcome: BackupOutcome) {
        statusMessage = outcome.message
        statusIsError = outcome.isError
    }

    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { show(backups.export { context.contentResolver.openOutputStream(uri) }) }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { show(backups.restore { context.contentResolver.openInputStream(uri) }) }
    }

    // Restore replaces the roster, recipes, plans and routines wholesale, so it asks first and
    // says what goes -- the counted confirmation Remove client already has.
    var confirmingRestore by rememberSaveable { mutableStateOf(false) }
    if (confirmingRestore) {
        val counts = remember {
            Triple(
                repo.all().size,
                runCatching { CookRepository(context.filesDir).load().recipes.size }.getOrDefault(0),
                runCatching { TrainRepository(context.filesDir).load().routines.size }.getOrDefault(0)
            )
        }
        AlertDialog(
            onDismissRequest = { confirmingRestore = false },
            title = { Text(stringResource(R.string.connect_replace_everything_on_this_device)) },
            text = { Text(restoreWarning(counts.first, counts.second, counts.third)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingRestore = false
                    restoreBackupLauncher.launch(arrayOf("application/json"))
                }, colors = dclTextButtonColors()) { Text(stringResource(R.string.connect_choose_backup)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        confirmingRestore = false
                        createBackupLauncher.launch(BACKUP_FILENAME)
                    }, colors = dclTextButtonColors()) { Text(stringResource(R.string.connect_save_backup_first)) }
                    TextButton(onClick = { confirmingRestore = false }, colors = dclTextButtonColors()) { Text(stringResource(R.string.connect_cancel)) }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            // Back as the other pushed screens (Cook, Train, a client) have it. Without it the
            // only way off Connect was the system back gesture.
            TopAppBar(
                title = { Text(stringResource(R.string.connect_connect)) },
                navigationIcon = { if (showBack) BackArrowButton(onClick = onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // A short form: on a wide window it stays form-width, centred.
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = AdaptiveLayout.MAX_FORM_DP.dp)
                .padding(16.dp)
        ) {
            Text(stringResource(R.string.connect_appearance), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                AppAppearance.entries.forEach { option ->
                    FilterChip(
                        selected = appearance == option,
                        onClick = { appearanceStore.set(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            Text(
                stringResource(R.string.connect_system_follows),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))

            // Coach's own language, apart from the phone's: Android 13's per-app language screen,
            // which lists the languages `generateLocaleConfig` found in res/. Below 13 there is no
            // such screen, and Coach follows the phone's language.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text(stringResource(R.string.connect_language), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }) { Text(stringResource(R.string.connect_language_open)) }
                Text(
                    stringResource(R.string.connect_language_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // How effort reads on every screen here: a client's logged sets, Booked, the workout
            // cards and the printout. Only the words change; what is stored and sent stays RPE.
            Text(stringResource(R.string.connect_training), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = effort == EffortScale.RIR,
                        role = Role.Switch,
                        onValueChange = { effortStore.set(if (it) EffortScale.RIR else EffortScale.RPE) }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.connect_show_effort_as_rir), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = effort == EffortScale.RIR, onCheckedChange = null)
            }
            Text(
                EffortStore.FOOTER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))

            Text(stringResource(R.string.connect_your_info), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = coachName,
                onValueChange = ::updateCoachName,
                label = { Text(stringResource(R.string.connect_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = dclTextFieldColors()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = coachEmail,
                onValueChange = ::updateCoachEmail,
                label = { Text(stringResource(R.string.connect_email)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = dclTextFieldColors()
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            Text(stringResource(R.string.connect_invite_a_client), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(inviteText(coachName, coachEmail), style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, inviteText(coachName, coachEmail))
                    }
                    context.startActivity(Intent.createChooser(send, str(R.string.connect_share_invite)))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.connect_share_invite))
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            Text(stringResource(R.string.connect_backup), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { createBackupLauncher.launch(BACKUP_FILENAME) },
                modifier = Modifier.fillMaxWidth(),
                colors = dclOutlinedButtonColors()
            ) {
                Text(stringResource(R.string.connect_save_backup))
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { confirmingRestore = true },
                modifier = Modifier.fillMaxWidth(),
                colors = dclOutlinedButtonColors()
            ) {
                Text(stringResource(R.string.connect_restore_from_backup))
            }
            statusMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Street maps: the areas downloaded, Update and Delete. Coach never asks where the
            // coach is (no "around here"), and the route download lives on the client's route card.
            val streetStore = remember(context) { runCatching { StreetStore.standard(context) }.getOrNull() }
            if (streetStore != null) {
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(24.dp))
                MapsCard(streetStore, aroundHere = null, lastRunStart = null)
            }
            MapLicencesSection()

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                stringResource(R.string.connect_everything_stays),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
