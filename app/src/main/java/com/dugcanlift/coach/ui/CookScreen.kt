package com.dugcanlift.coach.ui

import androidx.compose.ui.res.pluralStringResource
import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import com.dugcanlift.coach.ui.adaptive.BackArrowButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.adaptive.GridRow
import com.dugcanlift.coach.ui.adaptive.columnMajor
import com.dugcanlift.coach.ui.adaptive.rowMajor
import com.dugcanlift.coach.ui.theme.DclAccentText
import com.dugcanlift.coach.ui.theme.dclCardBorder
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.coach.ui.theme.dclTextFieldColors
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.data.CoachShoppingList
import com.dugcanlift.coach.data.CoachShopping
import com.dugcanlift.coach.data.ShoppingState
import com.dugcanlift.coach.data.ShownShoppingLine
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import com.dugcanlift.coach.data.CookDayTotals
import com.dugcanlift.coach.data.FillWeekInput
import com.dugcanlift.coach.data.CookPlanEncoder
import com.dugcanlift.coach.data.CookPlanWeek
import com.dugcanlift.coach.data.PlanWeek
import com.dugcanlift.coach.data.CookRepository
import com.dugcanlift.coach.data.PlanEnvelope
import com.dugcanlift.coach.data.PlannedMeal
import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.coach.data.RecipeCatalog
import com.dugcanlift.coach.data.RecipeLinkImport
import com.dugcanlift.coach.data.RecipeLinkReview
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import com.dugcanlift.coach.data.RoadFoodChain
import com.dugcanlift.coach.data.RoadFoodData
import com.dugcanlift.coach.data.RoadFoodItem
import com.dugcanlift.coach.data.RoadFoodStore
import com.dugcanlift.coach.data.RoadPickRepository
import com.dugcanlift.coach.data.RoadPicks
import com.dugcanlift.coach.data.SentPlan
import com.dugcanlift.coach.data.SentPlanRepository
import com.dugcanlift.coach.data.SentPlans
import com.dugcanlift.coach.data.forClient
import com.dugcanlift.coach.data.hasMacros
import com.dugcanlift.kit.CaptionRecipe
import com.dugcanlift.kit.Split
import com.dugcanlift.coach.data.RecipeWeightUnit
import com.dugcanlift.coach.data.DoughForm
import com.dugcanlift.coach.data.DoughSave
import com.dugcanlift.coach.data.RecipeSearch
import com.dugcanlift.coach.data.doughUnit
import com.dugcanlift.coach.data.editorLines
import com.dugcanlift.kit.RecipeText
import com.dugcanlift.kit.PhotoRecipeText
import com.dugcanlift.liftocr.TesseractRecipeReader
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.DisposableEffect
import com.dugcanlift.kit.RecipeTags
import androidx.compose.material3.InputChip
import androidx.compose.material3.SuggestionChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.ui.text.input.ImeAction
import com.dugcanlift.kit.PlanDayTotals
import com.dugcanlift.kit.RecipeNutrition
import com.dugcanlift.kit.trimZeros
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * COOK for Coach: the recipes a coach writes, the week they build for one
 * client, the shopping list that falls out of it, the Road Food items the
 * coach is happy with for that client, and the Dough calculator.
 *
 * Five sections behind one tab row rather than five routes, matching Coach
 * iOS's `CookView` and Coach web's own chip row. The week and the shopping
 * list are two views of the same planned meals, and a coach moves between them
 * constantly while planning; Road sits beside them on the same client picker
 * because a pick is addressed to one person and rides in the same plan link.
 * Train was the other candidate and is the wrong half of the app: this is food.
 */
private enum class CookSection(private val labelId: Int) {
    RECIPES(R.string.cook_section_recipes), PLAN(R.string.cook_section_plan),
    SHOPPING(R.string.cook_section_shopping), ROAD(R.string.cook_section_road),

    /** Last, after the sections every Coach build already had, as Coach web and iPhone place it. */
    DOUGH(R.string.cook_section_dough);

    val label: String get() = str(labelId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookScreen(
    repo: ClientRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBack: Boolean = true,
    pendingRecipeLink: String? = null,
    onRecipeLinkHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val cook = remember { CookRepository(context.filesDir) }
    val pickStore = remember { RoadPickRepository(context.filesDir) }
    val clients = remember { repo.all() }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // Bumped after every write so the whole screen re-reads. The library is one
    // small file and every section shows a different slice of it; a
    // finer-grained store would be more machinery than the data justifies.
    var revision by remember { mutableStateOf(0) }
    val library = remember(revision) { cook.load() }

    var section by rememberSaveable { mutableStateOf(CookSection.RECIPES) }
    // The recipe search is a filter for the moment, not a setting: nothing is
    // stored, and moving to another section clears it (Coach web's setCookSection).
    var recipeQuery by rememberSaveable { mutableStateOf("") }
    val showSection: (CookSection) -> Unit = { next ->
        if (next != section) recipeQuery = ""
        section = next
    }

    // Dough: in memory only, Neapolitan's defaults to start, held here so a trip to
    // Recipes and back keeps the coach's numbers. The unit is the recipe editor's own
    // preference, read and written under the same key.
    val cookPrefs = remember { context.getSharedPreferences("cook", android.content.Context.MODE_PRIVATE) }
    var weightUnit by remember { mutableStateOf(RecipeWeightUnit.fromKey(cookPrefs.getString("recipeWeightUnit", null))) }
    var doughForm by rememberSaveable(stateSaver = DoughFormSaver) { mutableStateOf(DoughForm.start(weightUnit.doughUnit)) }
    // "Group by aisle": this device's choice, on until the coach turns it off. Not in a backup.
    var groupByAisle by remember { mutableStateOf(cookPrefs.getBoolean(CoachShopping.GROUP_BY_AISLE_KEY, true)) }

    // Held here rather than inside the Plan section: each section is its own
    // subtree, so state living below would be torn down and rebuilt on every
    // section switch and the picked client would be lost on the way to
    // Shopping -- which reads the same client's week. Coach iOS's CookView
    // owns it at this level for exactly the same reason.
    var planClientId by rememberSaveable { mutableStateOf(clients.firstOrNull()?.id) }
    // The week on screen, held here for the same reason as the client: Plan and
    // Shopping read the same week. Saved as its first day, as Train holds it.
    var weekStart by rememberSaveable { mutableStateOf(com.dugcanlift.kit.DayKey.today()) }
    // The recipe open in the editor, saved as its id so an activity recreation (a theme or
    // density change) reopens it. An id the library does not hold is a new, unsaved recipe.
    // Its own revision, not the library's: a tick should not re-read the whole
    // recipe book, and the recipe book's writes should not re-read the picks.
    var pickRevision by remember { mutableStateOf(0) }
    val storedPicks = remember(pickRevision) { pickStore.load() }

    // The Road Food file, read the first time the Road section is opened rather
    // than at launch -- a coach who never marks a pick never pays for it.
    var roadData by remember { mutableStateOf<RoadFoodData?>(null) }
    var roadError by remember { mutableStateOf<String?>(null) }
    // Which place cards are open, held here rather than inside the section:
    // each section is its own subtree, so state below would be torn down on
    // every switch. The same reason planClientId lives at this level.
    val roadOpen = remember { mutableStateMapOf<String, Boolean>() }
    var confirmingClearPicks by remember { mutableStateOf(false) }

    LaunchedEffect(section) {
        if (section == CookSection.ROAD && roadData == null && roadError == null) {
            roadData = RoadFoodStore.load(context)
            if (roadData == null) roadError = RoadFoodStore.lastError ?: "unknown error"
        }
    }

    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    // The tag chip selected over the recipe list: one at a time, null is All. Not a setting --
    // nothing is stored -- and a section change leaves it alone (only the search is cleared).
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    // The recipe open in Cook mode, by id, so a recreation reopens it.
    var cookingId by rememberSaveable { mutableStateOf<String?>(null) }
    // The recipe whose "Add ingredients to the list" is open, by id.
    var addingIngredientsId by rememberSaveable { mutableStateOf<String?>(null) }
    // "Add all to the list" open over the recipes the chip and search leave shown.
    var addingAll by rememberSaveable { mutableStateOf(false) }
    // Fill this week open for the plan's client.
    var filling by rememberSaveable { mutableStateOf(false) }

    // One edit to the shopping list, written at once like every other Cook write.
    val editShopping: ((ShoppingState) -> ShoppingState) -> Unit = { edit ->
        runCatching { cook.updateShopping(edit) }
            .onSuccess { revision++ }
            .onFailure { scope.launch { snackbar.showSnackbar(str(R.string.cook_couldnt_save_shopping)) } }
    }
    val editing = editingId?.let { id -> library.recipes.firstOrNull { it.id == id } ?: Recipe(id = id, name = "") }
    var confirmingDelete by remember { mutableStateOf<Recipe?>(null) }

    // "Send to Coach" links waiting for review, oldest first, each with the id its recipe will
    // be saved under. Saved with the screen, so a recreation keeps the review open. One at a
    // time: a link arriving mid-review waits behind it rather than replacing the coach's edits.
    val reviewQueue = rememberSaveable(saver = PendingReviewSaver) { mutableStateListOf<PendingReview>() }
    LaunchedEffect(pendingRecipeLink) {
        val link = pendingRecipeLink ?: return@LaunchedEffect
        if (reviewQueue.none { it.link == link }) {
            reviewQueue.add(PendingReview(java.util.UUID.randomUUID().toString(), link))
        }
        showSection(CookSection.RECIPES)
        onRecipeLinkHandled()
    }
    val reviewing = reviewQueue.firstOrNull()
    val review = remember(reviewing) { reviewing?.let { RecipeLinkImport.read(it.link, it.id) } }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cook_cook)) },
                navigationIcon = { if (showBack) BackArrowButton(onClick = onBack) }
            )
        }
    ) { padding ->
      BoxWithConstraints(Modifier.padding(padding)) {
        // Below 600 dp every grid here is one column: the phone layout, unchanged.
        val available = maxWidth.value - 32f
        Column(Modifier.padding(horizontal = 16.dp)) {

            if (library.isUnreadable) {
                // The same distinction StoredCookLibrary exists to make: this is
                // not an empty library, and offering "write your first recipe"
                // here would invite the coach to save over what is still there.
                Text(
                    stringResource(R.string.cook_unreadable),
                    style = MaterialTheme.typography.bodyMedium
                )
                return@Column
            }

            // Tabs, not filter chips: these switch between views rather than filter one list,
            // and a tab announces itself as selected to TalkBack. Five do not fit a phone's
            // width at a readable size, so there the row scrolls rather than squeezing a label.
            val tabs: @Composable () -> Unit = {
                CookSection.entries.forEach { entry ->
                    Tab(
                        selected = section == entry,
                        onClick = { showSection(entry) },
                        text = { Text(entry.label, maxLines = 1) }
                    )
                }
            }
            if (AdaptiveLayout.sectionTabsScroll(available, CookSection.entries.size)) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = section.ordinal,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = DclAccentText,
                    edgePadding = 0.dp,
                    tabs = tabs
                )
            } else {
                PrimaryTabRow(
                    selectedTabIndex = section.ordinal,
                    containerColor = MaterialTheme.colorScheme.background,
                    // The labels are text: the readable rust. The indicator keeps the brand fill.
                    contentColor = DclAccentText,
                    tabs = tabs
                )
            }
            Spacer(Modifier.height(12.dp))

            val recipesById = library.recipes.associateBy { it.id }
            // All, then every tag in use, most-used first. A chip whose last recipe went falls
            // back to All rather than leaving an empty list with no chip to leave it by.
            val tagChips = RecipeTags.chips(library.recipes.map { it.tags })
            val tagFilter = RecipeTags.selection(selectedTag, tagChips)
            val clientId = planClientId
            val clientName = clients.firstOrNull { it.id == clientId }?.name
            val week = PlanWeek(weekStart)
            // Only the shown week: what the Send carries and what the shopping
            // list adds up, as Coach iOS scopes both.
            val weekMeals = clientId?.let { CookPlanWeek.inWeek(library.meals.forClient(it), week) } ?: emptyList()
            val clientPicks = storedPicks.forClient(clientId)

            when (section) {
                CookSection.RECIPES -> RecipeList(
                    recipes = library.recipes,
                    query = recipeQuery,
                    onQuery = { recipeQuery = it },
                    tagChips = tagChips,
                    selectedTag = tagFilter,
                    onSelectTag = { selectedTag = it },
                    columns = AdaptiveLayout.cardColumns(available),
                    onAdd = { editingId = Recipe(name = "").id },
                    onEdit = { editingId = it.id },
                    onCook = { cookingId = it.id },
                    onDelete = { confirmingDelete = it },
                    // The recipe as plain text, the kit's RecipeText: the share sheet, or
                    // paper. Neither is a send and neither records anything.
                    onShare = { shareText(context, recipeText(it), str(R.string.share_name, it.name.ifBlank { str(R.string.cook_this_recipe) })) },
                    onPrint = { TextPrintDocument.printText(context, it.name.ifBlank { str(R.string.plan_log_recipe_fallback) }, recipeText(it)) },
                    // To the plan's client; with no clients at all the action is off.
                    canAddIngredients = clients.isNotEmpty(),
                    onAddIngredients = { addingIngredientsId = it.id },
                    // A copy saved at once under the kit's copy name, then its editor: Cancel keeps it.
                    onDuplicate = { recipe ->
                        runCatching { cook.duplicate(recipe.id) }
                            .onSuccess { copy -> revision++; copy?.let { editingId = it.id } }
                            .onFailure { scope.launch { snackbar.showSnackbar(str(R.string.couldnt_save_copy)) } }
                    },
                    onAddAll = { addingAll = true }
                )

                CookSection.PLAN -> PlanList(
                    clients = clients,
                    selectedClientId = clientId,
                    onPickClient = { planClientId = it },
                    clientName = clientName,
                    meals = weekMeals,
                    recipesById = recipesById,
                    // The day totals read against this client's own goal, from their link.
                    goal = CookDayTotals.goal(clients, clientId),
                    canPlan = clientId != null && library.recipes.isNotEmpty(),
                    roadPickCount = clientPicks.size,
                    dayColumns = AdaptiveLayout.planDayColumns(available),
                    week = week,
                    onWeek = { weekStart = it.startDayKey },
                    onBook = { recipe, day, slot ->
                        cook.upsertMeal(CookPlanWeek.book(recipe, clientId ?: return@PlanList, day, slot))
                        revision++
                    },
                    onServings = { meal, servings ->
                        cook.upsertMeal(meal.copy(servings = servings))
                        revision++
                    },
                    recipes = library.recipes,
                    onRemove = { cook.deleteMeal(it.id); revision++ },
                    // A move by the Move dialog or a drop: only its day and meal change.
                    onMove = { mealId, day, slot ->
                        val moved = runCatching { cook.moveMeal(mealId, day, slot) }.getOrNull()
                        if (moved != null) revision++
                        moved
                    },
                    fillLine = FillWeekInput.disabledLine(clients, clientId, library.recipes),
                    onFill = { filling = true },
                    onSend = {
                        // The client's own id is the plan's `l`: the decoder
                        // refuses a fragment addressed to anyone else, which is
                        // what stops one client opening another's week.
                        val coachName = context
                            .getSharedPreferences("connect", android.content.Context.MODE_PRIVATE)
                            .getString("coachName", "") ?: ""
                        // Road picks ride in the same link; nothing is filtered
                        // against this app's copy of road-food.json on the way
                        // out. See RoadPicks.
                        val payload = CookPlanEncoder.payload(
                            weekMeals, recipesById, clientId.orEmpty(),
                            coachName.ifBlank { str(R.string.your_coach) }, clientPicks
                        )
                        val fragment = PlanEnvelope.fragment(payload)
                        // What was sent, kept. Train's Send has filed one since the Booked card
                        // shipped and Cook's did not, because nothing then read a payload's meals;
                        // a food plan that books nobody's day still has to be a record now that
                        // the card puts a booked dinner beside the log. Filed when the chooser
                        // opens, which is the last moment this app can see, and off the main
                        // thread because it is a read-modify-write of a file.
                        if (!clientId.isNullOrEmpty()) {
                            val row = SentPlan(
                                id = java.util.UUID.randomUUID().toString(),
                                clientId = clientId,
                                sentAt = System.currentTimeMillis() / 1000,
                                payloadHash = SentPlans.hash(payload),
                                payloadJson = payload.toString()
                            )
                            scope.launch(Dispatchers.IO) {
                                // A record that cannot be written must never stop a plan being
                                // sent, and must never be written over an unreadable file.
                                runCatching { SentPlanRepository(context.filesDir).record(row) }
                            }
                        }
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                android.content.Intent.EXTRA_TEXT,
                                str(R.string.cook_send_message) + "\n\nhttps://www.dugcanlift.com/lift/#$fragment"
                            )
                        }
                        context.startActivity(
                            android.content.Intent.createChooser(send, str(R.string.send_this_week))
                        )
                    }
                )

                CookSection.SHOPPING -> {
                    // The week's derived lines and this client's added items, one list. Notes and
                    // added items never reach the plan link: the Send above reads meals and picks.
                    val shown = clientId?.let {
                        CoachShopping.lines(CoachShoppingList.build(weekMeals, recipesById), library.shopping, it)
                    }.orEmpty()
                    ShoppingList(
                        clients = clients,
                        selectedClientId = clientId,
                        onPickClient = { planClientId = it },
                        clientName = clientName,
                        // The planned lines are the week's; an added item is not week-scoped (spec 1.1).
                        caption = clientName?.let { str(R.string.cook_shopping_caption, it, week.label().replaceFirstChar { c -> c.lowercase() }) },
                        lines = shown,
                        hasTicks = clientId != null && library.shopping.ticksFor(clientId).isNotEmpty(),
                        columns = AdaptiveLayout.shoppingColumns(available),
                        onAdd = { text ->
                            clientId?.let { id -> editShopping { it.add(id, listOf(text), System.currentTimeMillis()) } }
                        },
                        onToggle = { line -> clientId?.let { id -> editShopping { it.toggle(id, line.key) } } },
                        onNote = { line, text ->
                            clientId?.let { id -> editShopping { it.setNote(id, line.key, line.addedItemId, text) } }
                        },
                        onRemove = { line -> line.addedItemId?.let { item -> editShopping { it.remove(item) } } },
                        onClearTicks = { clientId?.let { id -> editShopping { it.clearTicks(id) } } },
                        grouped = groupByAisle,
                        onGrouped = {
                            groupByAisle = it
                            cookPrefs.edit().putBoolean(CoachShopping.GROUP_BY_AISLE_KEY, it).apply()
                        },
                        onShare = { shareText(context, CoachShopping.text(shown, groupByAisle), str(R.string.cook_share_this_list)) },
                        onPrint = {
                            TextPrintDocument.printText(
                                context, str(R.string.cook_shopping_list_title, clientName.orEmpty()), CoachShopping.text(shown, groupByAisle)
                            )
                        }
                    )
                }

                CookSection.ROAD -> RoadList(
                    clients = clients,
                    selectedClientId = clientId,
                    onPickClient = { planClientId = it },
                    clientName = clientName,
                    data = roadData,
                    loadError = roadError,
                    unreadable = storedPicks.isUnreadable,
                    picks = clientPicks,
                    open = roadOpen,
                    onSetPicks = { ids ->
                        pickStore.setForClient(clientId.orEmpty(), ids)
                        pickRevision++
                    },
                    onClearAll = { confirmingClearPicks = true }
                )

                CookSection.DOUGH -> DoughSection(
                    form = doughForm,
                    onForm = { doughForm = it },
                    weightUnit = weightUnit,
                    onWeightUnit = {
                        weightUnit = it
                        cookPrefs.edit().putString("recipeWeightUnit", it.name).apply()
                    },
                    availableWidthDp = available,
                    onShare = { shareText(context, it, str(R.string.dough_share_this)) },
                    onPrint = { title, text -> TextPrintDocument.printText(context, title, text) },
                    onSave = {
                        // An ordinary recipe, written as the editor's Save writes one, and then
                        // opened in the editor so the coach can cost it.
                        val saved = runCatching { DoughSave.save(doughForm.input, weightUnit.doughUnit, cook) }
                        saved.onSuccess { recipe ->
                            revision++
                            showSection(CookSection.RECIPES)
                            editingId = recipe.id
                        }.onFailure {
                            scope.launch { snackbar.showSnackbar(str(R.string.cook_couldnt_save_recipe)) }
                        }
                    }
                )
            }
        }
      }
    }

    cookingId?.let { id -> library.recipes.firstOrNull { it.id == id } }?.let { recipe ->
        CookModeScreen(
            recipe = recipe,
            onClose = { cookingId = null },
            // A recipe with no steps yet: close Cook mode and open the editor on it.
            onEdit = { cookingId = null; editingId = recipe.id }
        )
    }

    editing?.let { recipe ->
        RecipeEditor(
            recipe = recipe,
            tagChips = RecipeTags.chips(library.recipes.map { it.tags }),
            onCancel = { editingId = null },
            onSave = {
                cook.upsertRecipe(it)
                editingId = null
                revision++
                scope.launch { snackbar.showSnackbar(str(R.string.saved_name, it.name)) }
            }
        )
    }

    // A recipe sent from the browser, opened in the same editor and saved by its Save only.
    // It waits while another recipe is open, and while the library cannot be read (the screen
    // says so, and a save would refuse).
    if (editing == null && !library.isUnreadable) {
        when (review) {
            is RecipeLinkReview.Ready -> RecipeEditor(
                recipe = review.recipe,
                tagChips = RecipeTags.chips(library.recipes.map { it.tags }),
                fromLink = true,
                servingsStated = review.servingsStated,
                onCancel = { reviewQueue.removeAt(0) },
                onSave = {
                    cook.upsertRecipe(it)
                    reviewQueue.removeAt(0)
                    revision++
                    scope.launch { snackbar.showSnackbar(str(R.string.saved_name, it.name)) }
                }
            )
            is RecipeLinkReview.Refused -> AlertDialog(
                onDismissRequest = { reviewQueue.removeAt(0) },
                title = { Text(stringResource(R.string.cook_couldn_t_read_that_recipe)) },
                text = { Text(review.message) },
                confirmButton = {
                    TextButton(onClick = { reviewQueue.removeAt(0) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_ok)) }
                }
            )
            null -> Unit
        }
    }

    addingIngredientsId?.let { id -> library.recipes.firstOrNull { it.id == id } }?.let { recipe ->
        AddIngredientsDialog(
            recipe = recipe,
            clients = clients,
            selectedClientId = planClientId,
            onPickClient = { planClientId = it },
            onDismiss = { addingIngredientsId = null },
            onAdd = { id, texts ->
                addingIngredientsId = null
                editShopping { it.add(id, texts, System.currentTimeMillis()) }
                scope.launch { snackbar.showSnackbar(CoachShopping.addedMessage(texts.size)) }
            }
        )
    }

    if (addingAll) {
        val tag = RecipeTags.selection(selectedTag, RecipeTags.chips(library.recipes.map { it.tags }))
        val shownForAll = recipesShown(library.recipes, recipeQuery, tag)
        if (tag == null || shownForAll.isEmpty()) {
            addingAll = false
        } else {
            AddAllDialog(
                tag = tag,
                recipes = shownForAll,
                clients = clients,
                selectedClientId = planClientId,
                onPickClient = { planClientId = it },
                onDismiss = { addingAll = false },
                onAdd = { id, texts ->
                    addingAll = false
                    editShopping { it.add(id, texts, System.currentTimeMillis()) }
                    scope.launch { snackbar.showSnackbar(CoachShopping.addedMessage(texts.size)) }
                }
            )
        }
    }

    if (filling) {
        val fillClient = clients.firstOrNull { it.id == planClientId }
        if (fillClient == null) {
            filling = false
        } else {
            FillWeekDialog(
                client = fillClient,
                clients = clients,
                week = PlanWeek(weekStart),
                recipes = library.recipes,
                meals = library.meals,
                onCancel = { filling = false },
                onAdd = { booked ->
                    // One write, every meal or none.
                    runCatching { cook.addMeals(booked) }
                        .onSuccess { filling = false; revision++ }
                        .onFailure { scope.launch { snackbar.showSnackbar(str(R.string.cook_couldnt_save_plan)) } }
                }
            )
        }
    }

    if (confirmingClearPicks) {
        val name = clients.firstOrNull { it.id == planClientId }?.name ?: stringResource(R.string.cook_this_client)
        AlertDialog(
            onDismissRequest = { confirmingClearPicks = false },
            title = { Text(stringResource(R.string.cook_clear_picks_title, name)) },
            text = {
                Text(
                    stringResource(R.string.cook_clear_picks_body)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    planClientId?.let { pickStore.setForClient(it, emptyList()) }
                    confirmingClearPicks = false
                    pickRevision++
                }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmingClearPicks = false }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_keep)) } }
        )
    }

    confirmingDelete?.let { recipe ->
        val planned = library.meals.count { it.recipeId == recipe.id }
        AlertDialog(
            onDismissRequest = { confirmingDelete = null },
            title = { Text(stringResource(R.string.delete_name_title, recipe.name)) },
            text = {
                Text(
                    if (planned > 0)
                        pluralStringResource(R.plurals.cook_delete_removes_meals, planned, planned)
                    else stringResource(R.string.cannot_be_undone)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    cook.deleteRecipe(recipe.id)
                    confirmingDelete = null
                    revision++
                }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = null }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_keep)) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeList(
    recipes: List<Recipe>,
    query: String,
    onQuery: (String) -> Unit,
    tagChips: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    columns: Int,
    onAdd: () -> Unit,
    onEdit: (Recipe) -> Unit,
    onCook: (Recipe) -> Unit,
    onDelete: (Recipe) -> Unit,
    onShare: (Recipe) -> Unit,
    onPrint: (Recipe) -> Unit,
    canAddIngredients: Boolean,
    onAddIngredients: (Recipe) -> Unit,
    onDuplicate: (Recipe) -> Unit,
    onAddAll: () -> Unit
) {
    Button(onClick = onAdd, modifier = Modifier.wideButton(columns)) { Text(stringResource(R.string.cook_write_a_recipe)) }
    Spacer(Modifier.height(12.dp))

    if (recipes.isEmpty()) {
        Text(
            stringResource(R.string.cook_no_recipes),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    // Title or any ingredient line, ignoring case: RecipeSearch. Nothing is stored.
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        label = { Text(stringResource(R.string.cook_search_by_name_or_ingredient)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        trailingIcon = if (query.isNotEmpty()) {
            {
                TextButton(onClick = { onQuery("") }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_clear)) }
            }
        } else null,
        modifier = Modifier.wideButton(columns),
        colors = dclTextFieldColors()
    )
    Spacer(Modifier.height(8.dp))

    // The tags in use, as one-at-a-time chips. A recipe shows when it matches the search text AND
    // the chip; the search does not read tags.
    if (tagChips.isNotEmpty()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).semantics { contentDescription = str(R.string.cook_tags) }
        ) {
            FilterChip(selected = selectedTag == null, onClick = { onSelectTag(null) }, label = { Text(stringResource(R.string.cook_all)) })
            tagChips.forEach { tag ->
                FilterChip(
                    selected = selectedTag == tag,
                    onClick = { onSelectTag(if (selectedTag == tag) null else tag) },
                    label = { Text(tag) }
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    val shown = recipesShown(recipes, query, selectedTag)
    // A collection is a tag (spec 30): under a selected chip, every recipe shown goes to one list.
    if (selectedTag != null) {
        TextButton(
            onClick = onAddAll,
            enabled = canAddIngredients && shown.isNotEmpty(),
            colors = dclTextButtonColors()
        ) { Text(CoachShopping.ADD_ALL) }
        if (!canAddIngredients) {
            Text(
                CoachShopping.NO_CLIENTS_LINE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (shown.isEmpty()) {
        Text(stringResource(R.string.cook_no_match, query.trim()), style = MaterialTheme.typography.bodyMedium)
        return
    }

    val card: @Composable (Recipe, Modifier) -> Unit = { recipe, modifier ->
        val name = recipe.name.ifBlank { stringResource(R.string.untitled) }
        Card(modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(recipeCardLine(recipe), style = MaterialTheme.typography.bodySmall)
                if (recipe.tags.isNotEmpty()) {
                    Text(
                        recipe.tags.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                // Flows onto a second line on a phone rather than squeezing four buttons into one.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Cook mode, one step at a time with the screen held on.
                    Button(
                        onClick = { onCook(recipe) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.cook_cook_name, name) }
                    ) { Text(stringResource(R.string.cook_cook_button)) }
                    OutlinedButton(onClick = { onEdit(recipe) }, colors = dclOutlinedButtonColors()) { Text(stringResource(R.string.cook_edit)) }
                    TextButton(
                        onClick = { onShare(recipe) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.share_name, name) },
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.cook_share)) }
                    TextButton(
                        onClick = { onDuplicate(recipe) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.duplicate_name, name) },
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.cook_duplicate)) }
                    TextButton(
                        onClick = { onPrint(recipe) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.print_name, name) },
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.cook_print)) }
                    TextButton(onClick = { onDelete(recipe) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_delete)) }
                }
                TextButton(
                    onClick = { onAddIngredients(recipe) },
                    enabled = canAddIngredients,
                    modifier = Modifier.semantics { contentDescription = str(R.string.cook_add_ingredients_of, name) },
                    colors = dclTextButtonColors()
                ) { Text(stringResource(R.string.cook_add_ingredients_to_the_list)) }
                if (!canAddIngredients) {
                    Text(
                        CoachShopping.NO_CLIENTS_LINE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (columns == 1) {
            items(shown, key = { it.id }) { recipe -> card(recipe, Modifier) }
        } else {
            items(rowMajor(shown, columns), key = { row -> row.first().id }) { row ->
                GridRow(row, columns) { recipe -> card(recipe, Modifier.fillMaxHeight()) }
            }
        }
    }
}

/**
 * The recipe list as shown: the search text (title or ingredient line, [RecipeSearch]) AND the
 * selected tag chip ([RecipeTags.matches]; null is All). The two narrow the same list.
 */
internal fun recipesShown(recipes: List<Recipe>, query: String, tag: String?): List<Recipe> =
    RecipeSearch.filter(recipes, query).filter { RecipeTags.matches(it.tags, tag) }

/**
 * A recipe as plain text, by the kit's `RecipeText`: the title, its servings, the ingredient lines
 * as written, numbered steps, and a per-serving line only when macros were entered. Coach web's
 * `storedRecipeText`.
 */
internal fun recipeText(recipe: Recipe): String = RecipeText.text(
    title = recipe.name.ifBlank { str(R.string.untitled) },
    servings = recipe.servings,
    ingredients = recipe.rawIngredients,
    steps = recipe.steps,
    perServing = recipe.nutritionPerServing?.takeIf { it.hasMacros },
    words = KitWords.recipeText
)

/** Plain text out through the system share sheet, as Cook's Send already hands a link over. */
internal fun shareText(context: android.content.Context, text: String, chooserTitle: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    context.startActivity(android.content.Intent.createChooser(send, chooserTitle))
}

/** [DoughForm] through an activity recreation, as one string. */
private val DoughFormSaver = androidx.compose.runtime.saveable.Saver<DoughForm, String>(
    save = { DoughForm.save(it) },
    restore = { DoughForm.restore(it) }
)

/**
 * A library card's second line: "Serves 4 · 6 ingredient(s) · 225 kcal/serving".
 *
 * Calories go through [RecipeCatalog.whole], rounded half away from zero, the
 * rule the catalogue and every Coach build share (2026-10-28). It truncated
 * before, so a Beef Pot Pie copied at 4 servings read 225 in the catalogue
 * and 224 here. Display only: the stored figure is untouched.
 */
internal fun recipeCardLine(recipe: Recipe): String =
    str(R.string.cook_card_serves, recipe.servings.trimZeros()) + " \u00B7 " +
        plural(R.plurals.cook_card_ingredients, recipe.rawIngredients.size) +
        (recipe.nutritionPerServing?.takeIf { it.hasMacros }
            ?.let {
                " \u00B7 " + str(R.string.cook_card_kcal, RecipeCatalog.whole(it.calories)) +
                    if (it.estimated) ESTIMATED_SUFFIX else ""
            } ?: "")

/** Coach iOS's `CookView.macroLine` suffix, after the macros of a recipe whose
 *  macros are an estimate ([RecipeNutrition.estimated]). Only beside macros:
 *  an estimate of nothing says nothing. */
internal val ESTIMATED_SUFFIX: String get() = " \u00B7 " + str(R.string.cook_estimated)

/**
 * The note over a recipe sent from the browser, in the wording every build
 * shares: where it came from, by site, and -- when the page gave no yield --
 * that the coach sets one. The address is the page's own, kept as the recipe's
 * `sourceUrl`; it is never fetched.
 */
internal fun linkReviewNote(recipe: Recipe, servingsStated: Boolean): String {
    val url = recipe.unknownKeys?.optString("sourceUrl").orEmpty()
    val site = runCatching { java.net.URI(url).host }.getOrNull()?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() } ?: url
    val note = str(R.string.cook_link_from_site, site)
    return if (servingsStated) note else "$note $NO_YIELD_NOTE"
}

/** Added to [linkReviewNote] when the page published no yield. Shared wording. */
internal val NO_YIELD_NOTE: String get() = str(R.string.cook_link_no_yield)

/** Under the Paste a recipe box, in the shared wording: a website goes through the bookmark. */
internal val PASTE_WEBSITE_NOTE: String get() = str(R.string.cook_paste_website_note)


/** Coach iOS's `RecipeEditorView` line under the macros, word for word. */
internal val ESTIMATED_NOTE: String get() = str(R.string.cook_estimated_note)

/** The editor's estimated line, and the source's own note under it -- the
 *  catalogue's attribution, licence and costing caveat, which ride in
 *  [Recipe.unknownKeys] as BACKUP-FORMAT's `sourceTranscript`. */
internal data class EstimatedNote(val note: String, val source: String?)

/** Null for a recipe whose macros are not an estimate, so its editor shows
 *  nothing new. Display only: nothing here is written back. */
internal fun estimatedNote(recipe: Recipe): EstimatedNote? {
    if (recipe.nutritionPerServing?.estimated != true) return null
    val source = (recipe.unknownKeys?.opt("sourceTranscript") as? String)?.takeIf { it.isNotBlank() }
    return EstimatedNote(ESTIMATED_NOTE, source)
}

/** Full width on a phone; in a wide layout a primary button stops being a banner. */
internal fun Modifier.wideButton(columns: Int): Modifier =
    if (columns == 1) fillMaxWidth()
    else widthIn(max = AdaptiveLayout.MAX_WIDE_BUTTON_DP.dp).fillMaxWidth()

@Composable
private fun PlanList(
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    clientName: String?,
    /** This client's meals in [week], and only those. */
    meals: List<PlannedMeal>,
    recipesById: Map<String, Recipe>,
    /** The client's own goal, or null: each day's totals read against it ([CookDayTotals]). */
    goal: PlanDayTotals.Figures?,
    recipes: List<Recipe>,
    canPlan: Boolean,
    /** How many road picks this client has. They travel in the same link. */
    roadPickCount: Int,
    dayColumns: Int,
    week: PlanWeek,
    onWeek: (PlanWeek) -> Unit,
    onBook: (Recipe, String, String) -> Unit,
    onServings: (PlannedMeal, Double) -> Unit,
    onRemove: (PlannedMeal) -> Unit,
    /** Moves a meal; the moved meal, or null when nothing changed. */
    onMove: (mealId: String, day: String, slot: String) -> PlannedMeal?,
    /** Why Fill this week is off, or null when it can run. */
    fillLine: String?,
    onFill: () -> Unit,
    onSend: () -> Unit
) {
    val view = androidx.compose.ui.platform.LocalView.current
    var moving by remember { mutableStateOf<PlannedMeal?>(null) }
    // Every move, by the dialog or a drop, ends here, and TalkBack hears where the meal went.
    val move: (String, String, String) -> Unit = { mealId, day, slot ->
        onMove(mealId, day, slot)?.let { moved ->
            val name = moved.recipeName.ifBlank { recipesById[moved.recipeId]?.name ?: str(R.string.deleted_recipe) }
            @Suppress("DEPRECATION")
            view.announceForAccessibility(CookPlanWeek.movedLine(name, formatShortDay(day), slot))
        }
    }
    if (clients.isEmpty()) {
        Text(
            stringResource(R.string.cook_plan_no_clients),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    // Which client this week is for. A meal carries its own clientId, so
    // switching here shows a different week rather than re-assigning this one.
    Text(stringResource(R.string.cook_planning_for), style = MaterialTheme.typography.labelMedium)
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
        Text(stringResource(R.string.cook_pick_a_client_to_plan), style = MaterialTheme.typography.bodyMedium)
        return
    }

    // ‹ This week ›, Train's control, so a coach learns it once.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        TextButton(onClick = { onWeek(week.advanced(-1)) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_earlier)) }
        Text(
            week.label(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
        TextButton(onClick = { onWeek(week.advanced(1)) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_later)) }
    }
    Spacer(Modifier.height(8.dp))

    // Road picks travel in the same link, so a coach whose only answer this
    // week is "these are fine on the road" still has something to send.
    if (meals.isNotEmpty() || roadPickCount > 0) {
        Button(onClick = onSend, modifier = Modifier.wideButton(dayColumns)) {
            Text(
                if (meals.isEmpty())
                    pluralStringResource(R.plurals.cook_send_road_picks, roadPickCount, roadPickCount, clientName)
                else stringResource(R.string.send_this_week_to, clientName)
            )
        }
        if (meals.isNotEmpty() && roadPickCount > 0) {
            Text(
                pluralStringResource(R.plurals.cook_road_picks_same_link, roadPickCount, roadPickCount, clientName),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    // Fill this week: off, with one line, when the client sent no goal or no recipe has macros.
    OutlinedButton(
        onClick = onFill,
        enabled = fillLine == null && canPlan,
        modifier = Modifier.wideButton(dayColumns),
        colors = dclOutlinedButtonColors()
    ) { Text(FillWeekInput.BUTTON) }
    fillLine?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(12.dp))

    if (recipes.isEmpty()) {
        Text(
            if (roadPickCount > 0)
                stringResource(R.string.cook_plan_no_recipes_picks)
            else stringResource(R.string.cook_plan_write_first),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
    }

    // One card a day, each with the four meal slots: Coach iOS's day x slot
    // grid, laid out a day at a time on a phone and side by side where there is room.
    val dayCard: @Composable (String, Modifier) -> Unit = { day, modifier ->
        Card(modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Text(formatShortDay(day), style = MaterialTheme.typography.titleSmall)
                Text(day, style = MaterialTheme.typography.bodySmall)
                // The day's calories and macros, or nothing: no meals, or none with nutrition.
                // Secondary text, wrapped, never cut short -- no colour, no bar, no verdict.
                CookDayTotals.lines(meals, day, recipesById, goal).forEach { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = true
                    )
                }
                CookPlanWeek.SLOTS.forEach { slot ->
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    // A meal dragged here moves to this day and meal, beside what is there.
                    androidx.compose.runtime.key(slot) {
                    MealSlotDropTarget(day, slot, onDropMeal = move) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            CookPlanWeek.slotLabel(slot),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (canPlan) {
                            AddMealMenu(
                                recipes = recipes,
                                description = stringResource(R.string.cook_add_slot_on_day, CookPlanWeek.slotLabel(slot).lowercase(), formatShortDay(day)),
                                onBook = { onBook(it, day, slot) }
                            )
                        }
                    }
                    CookPlanWeek.at(meals, day, slot).forEach { meal ->
                        val name = meal.recipeName.ifBlank { recipesById[meal.recipeId]?.name ?: stringResource(R.string.deleted_recipe) }
                        // A long press on the name drags the meal; Move below does it without one.
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().mealDragSource(meal, name)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ServingsMenu(meal = meal, recipeName = name, onServings = { onServings(meal, it) })
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { moving = meal },
                                modifier = Modifier.semantics { contentDescription = CookPlanWeek.moveTitle(name) },
                                colors = dclTextButtonColors()
                            ) { Text(stringResource(R.string.cook_move)) }
                            TextButton(
                                onClick = { onRemove(meal) },
                                modifier = Modifier.semantics { contentDescription = str(R.string.remove_name, name) },
                                colors = dclTextButtonColors()
                            ) { Text(stringResource(R.string.cook_remove)) }
                        }
                    }
                    }
                    }
                }
            }
        }
    }

    val days = week.days
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dayColumns == 1) {
            items(days, key = { it }) { day -> dayCard(day, Modifier) }
        } else {
            items(rowMajor(days, dayColumns), key = { row -> "days-${row.first()}" }) { row ->
                GridRow(row, dayColumns) { day -> dayCard(day, Modifier.fillMaxHeight()) }
            }
        }
    }

    moving?.let { meal ->
        val name = meal.recipeName.ifBlank { recipesById[meal.recipeId]?.name ?: stringResource(R.string.deleted_recipe) }
        MoveMealDialog(
            meal = meal,
            name = name,
            days = days,
            onDismiss = { moving = null },
            onMove = { day, slot -> moving = null; move(meal.id, day, slot) }
        )
    }
}

/** "Add" on one meal slot, and the recipes it can add, as one menu -- Train's Book. */
@Composable
internal fun AddMealMenu(recipes: List<Recipe>, description: String, onBook: (Recipe) -> Unit, label: String = stringResource(R.string.cook_add)) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = description },
            colors = dclTextButtonColors()
        ) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            recipes.forEach { recipe ->
                DropdownMenuItem(
                    text = { Text(recipe.name.ifBlank { stringResource(R.string.untitled) }) },
                    onClick = { open = false; onBook(recipe) }
                )
            }
        }
    }
}

/** A planned meal's servings, as Coach iOS's servings menu. */
@Composable
private fun ServingsMenu(meal: PlannedMeal, recipeName: String, onServings: (Double) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.semantics {
                contentDescription = str(R.string.cook_change_servings_description, recipeName, CookPlanWeek.servingsLabel(meal.servings))
            },
            colors = dclOutlinedButtonColors()
        ) { Text(CookPlanWeek.servingsLabel(meal.servings)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CookPlanWeek.SERVING_OPTIONS.forEach { count ->
                DropdownMenuItem(
                    text = { Text(CookPlanWeek.servingsLabel(count)) },
                    onClick = { open = false; onServings(count) }
                )
            }
        }
    }
}

/* ---------------- road picks ----------------
 *
 * The items a coach is happy with at the places a client stops on the road.
 *
 * In Cook, beside the week and the shopping list, rather than on the client's
 * page: that page is a record of what a client did, and this is something the
 * coach makes for them -- addressed to one person and sent in the same plan
 * link as the rest of Cook. Coach web puts it in the same place for the same
 * reason.
 *
 * A pick says "this fits how I want you eating on the road" and nothing about
 * calories or macros: LIFT already ranks Road Food against what is left of the
 * client's day, and a pick floats to the top of that list, labelled, without
 * re-ranking the numbers underneath or hiding anything that fits. Nothing here
 * or there judges what a client ate against what was picked.
 */
@Composable
private fun RoadList(
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    clientName: String?,
    data: RoadFoodData?,
    loadError: String?,
    unreadable: Boolean,
    picks: List<String>,
    open: MutableMap<String, Boolean>,
    onSetPicks: (List<String>) -> Unit,
    onClearAll: () -> Unit
) {
    if (clients.isEmpty()) {
        Text(
            stringResource(R.string.cook_road_no_clients),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }
    if (unreadable) {
        // The same distinction StoredRoadPicks exists to make: this is not "no
        // picks", and offering a tick box here would invite saving over what is
        // still on disk for every other client.
        Text(
            stringResource(R.string.cook_road_unreadable),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    Text(stringResource(R.string.cook_picking_for), style = MaterialTheme.typography.labelMedium)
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
        Text(stringResource(R.string.cook_pick_a_client_to_mark), style = MaterialTheme.typography.bodyMedium)
        return
    }

    Text(
        stringResource(R.string.cook_road_explainer),
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(12.dp))

    if (data == null) {
        Text(
            if (loadError != null)
                stringResource(R.string.cook_road_load_failed, loadError.toString())
            else stringResource(R.string.cook_road_loading),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    val summary = RoadPicks.summary(picks, data)
    val missing = RoadPicks.missing(picks, data)
    // The reader's locale, as every LIFT build formats these dates.
    val locale = LocalLocale.current.platformLocale
    val monthYearPattern = remember(locale) {
        android.text.format.DateFormat.getBestDateTimePattern(locale, RoadFoodDates.MONTH_YEAR_SKELETON)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "road-summary") {
            Card(Modifier.fillMaxWidth(), border = dclCardBorder()) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        if (summary.isEmpty()) stringResource(R.string.cook_road_nothing_picked, clientName)
                        else stringResource(R.string.cook_road_picked_for, summary, clientName),
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (missing.isNotEmpty()) {
                        // A pick for an item this copy of the file no longer
                        // lists. It still travels: the client's app knows what
                        // its own menus hold, and skips what it cannot find
                        // rather than drawing a broken row.
                        Text(
                            pluralStringResource(R.plurals.cook_road_missing, missing.size, missing.size),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (picks.isNotEmpty()) {
                        TextButton(onClick = onClearAll, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_clear_these_picks)) }
                    }
                }
            }
        }

        data.chains.forEach { chain ->
            roadPlace(
                chain.id, chain.name, chain.items, picks, open, onSetPicks, showCategory = false,
                dates = RoadFoodDates.line(chain.publishedOn, chain.checkedOn, locale, monthYearPattern)
            )
        }
        if (data.snacks.isNotEmpty()) {
            val snacks = data.snacks.sortedWith(
                compareBy({ it.category.orEmpty() }, { it.name })
            )
            roadPlace(
                RoadPicks.SNACKS_PLACE_ID, RoadPicks.SNACKS_PLACE_NAME, snacks,
                picks, open, onSetPicks, showCategory = true
            )
        }
    }
}

/**
 * One place: a card that folds open to its items, each a tick. Folded by
 * default -- eight chains and twenty-two snacks is a scroll nobody asked for.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.roadPlace(
    placeId: String,
    name: String,
    items: List<RoadFoodItem>,
    picks: List<String>,
    open: MutableMap<String, Boolean>,
    onSetPicks: (List<String>) -> Unit,
    showCategory: Boolean,
    /** "Published Nov 2022 · checked Sep 23, 2026" ([RoadFoodDates]); null for none. */
    dates: String? = null
) {
    item(key = "road-place-$placeId") {
        val isOpen = open[placeId] == true
        val picked = RoadPicks.countIn(picks, items)
        Card(Modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = stringResource(if (isOpen) R.string.collapse else R.string.expand)) {
                            open[placeId] = !isOpen
                        }
                        .semantics(mergeDescendants = true) {
                            stateDescription = str(if (isOpen) R.string.expanded else R.string.collapsed)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (picked > 0) stringResource(R.string.cook_road_picked_of, picked, items.size) else pluralStringResource(R.plurals.items_count, items.size, items.size),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                // What the chain published and when a person read it, said and never judged:
                // no Coach build warns about an old chart.
                dates?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isOpen) return@Column

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSetPicks(RoadPicks.toggleAll(picks, items, true)) }, colors = dclOutlinedButtonColors()) {
                        Text(stringResource(R.string.cook_pick_all))
                    }
                    TextButton(
                        enabled = picked > 0,
                        onClick = { onSetPicks(RoadPicks.toggleAll(picks, items, false)) },
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.cook_clear)) }
                }
                items.forEach { item ->
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    RoadPickRow(
                        item = item,
                        checked = item.id in picks,
                        showCategory = showCategory,
                        onToggle = { on -> onSetPicks(RoadPicks.toggle(picks, item.id, on)) }
                    )
                }
            }
        }
    }
}

/**
 * One item: the tick, the name, and the figures plainly. No colour, no
 * threshold, nothing ranked -- the ranking is the client's app's job, against
 * a day this screen knows nothing about.
 */
@Composable
private fun RoadPickRow(
    item: RoadFoodItem,
    checked: Boolean,
    showCategory: Boolean,
    onToggle: (Boolean) -> Unit
) {
    // One TalkBack stop for the row, read as a checkbox, rather than the row and its box apart.
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(item.name, style = MaterialTheme.typography.bodyMedium)
            // Blank stays blank: an item with no figure says so rather than showing 0.
            val bits = buildList {
                if (showCategory) item.category?.let { add(it) }
                add(item.kcal?.let { "${Math.round(it)} kcal" } ?: str(R.string.cook_road_kcal_not_listed))
                add(item.proteinG?.let { "P ${Math.round(it)} g" } ?: str(R.string.cook_road_protein_not_listed))
                item.serving?.let { add(it) }
            }
            Text(bits.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            item.modification?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/**
 * One client's shopping list, the one you can write on (spec section 1): the week's derived lines
 * and the coach's added items in one list ([CoachShopping.lines]), each with a tick and a note, an
 * added one with Remove (and a swipe). Clear ticks is this client's only. Share and Print write the
 * kit's `ShoppingListText`, ungrouped, in the order shown; neither is a send and nothing travels in
 * the plan link.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingList(
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    clientName: String?,
    /** Whose week this adds up, so a list read from Shopping is never a mystery week. */
    caption: String?,
    lines: List<ShownShoppingLine>,
    hasTicks: Boolean,
    columns: Int,
    grouped: Boolean,
    onGrouped: (Boolean) -> Unit,
    onAdd: (String) -> Unit,
    onToggle: (ShownShoppingLine) -> Unit,
    onNote: (ShownShoppingLine, String) -> Unit,
    onRemove: (ShownShoppingLine) -> Unit,
    onClearTicks: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit
) {
    if (clients.isEmpty()) {
        Text(
            stringResource(R.string.cook_shopping_no_clients),
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }
    var draft by rememberSaveable(selectedClientId) { mutableStateOf("") }
    var notingKey by rememberSaveable(selectedClientId) { mutableStateOf<String?>(null) }
    val submit = {
        if (draft.isNotBlank()) {
            onAdd(draft)
            draft = ""
        }
    }

    val lineRow: @Composable (ShownShoppingLine, Modifier) -> Unit = { line, modifier ->
        val row: @Composable () -> Unit = {
            ShoppingLineRow(
                line = line,
                onToggle = { onToggle(line) },
                onNote = { notingKey = line.key },
                onRemove = { onRemove(line) },
                modifier = modifier
            )
        }
        if (line.addedItemId == null) row() else {
            // Swipe either way to remove an added line; Remove beside it does the same for
            // anyone who cannot swipe. A derived line has neither: the plan makes it.
            val state = rememberSwipeToDismissBoxState()
            SwipeToDismissBox(
                state = state,
                onDismiss = { onRemove(line) },
                backgroundContent = {
                    Box(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(stringResource(R.string.cook_remove), style = MaterialTheme.typography.labelLarge, color = DclAccentText)
                    }
                }
            ) {
                Box(Modifier.background(MaterialTheme.colorScheme.background)) { row() }
            }
        }
    }

    val listModifier = if (columns == 1) Modifier else Modifier.widthIn(max = AdaptiveLayout.MAX_FORM_DP.dp * 1.25f)
    LazyColumn(listModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item(key = "shop-header") {
            Column {
                Text(stringResource(R.string.cook_shopping_for), style = MaterialTheme.typography.labelMedium)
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
                Spacer(Modifier.height(8.dp))
                if (clientName == null) {
                    Text(stringResource(R.string.cook_pick_a_client_to_see), style = MaterialTheme.typography.bodyMedium)
                    return@Column
                }
                caption?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.wideButton(columns)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text(stringResource(R.string.cook_add_an_item)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.weight(1f).semantics { contentDescription = str(R.string.cook_add_an_item) },
                        colors = dclTextFieldColors()
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = submit, enabled = draft.isNotBlank()) { Text(stringResource(R.string.cook_add)) }
                }
                Spacer(Modifier.height(8.dp))
                if (lines.isEmpty()) {
                    Text(stringResource(R.string.cook_nothing_planned_for_this_week),
                         style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onShare, colors = dclOutlinedButtonColors(),
                            modifier = Modifier.semantics { contentDescription = str(R.string.cook_share_this_list) }) { Text(stringResource(R.string.cook_share)) }
                        OutlinedButton(onClick = onPrint, colors = dclOutlinedButtonColors(),
                            modifier = Modifier.semantics { contentDescription = str(R.string.cook_print_this_list) }) { Text(stringResource(R.string.cook_print)) }
                    }
                    // Per device, on by default; Share and Print follow it.
                    Row(
                        Modifier.wideButton(columns)
                            .toggleable(value = grouped, role = Role.Switch, onValueChange = onGrouped)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(CoachShopping.GROUP_BY_AISLE, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = grouped, onCheckedChange = null)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        if (clientName != null && lines.isNotEmpty()) {
            // One section per non-empty aisle, in the kit's order, each keeping the list's own
            // order; or one untitled section when the switch is off. A line is the same row either
            // way -- its tick, note, swipe and Remove do not know they were grouped.
            CoachShopping.sections(lines, grouped).forEach { (aisle, shown) ->
                if (aisle != null) {
                    item(key = "aisle-${aisle.id}") {
                        Text(
                            KitWords.aisle(aisle),
                            style = MaterialTheme.typography.titleSmall,
                            color = DclAccentText,
                            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() }
                        )
                    }
                }
                if (columns == 1) {
                    items(shown, key = { it.key }) { lineRow(it, Modifier) }
                } else {
                    // Read down each column, as a list is, rather than across.
                    items(columnMajor(shown, columns), key = { row -> "shop-${row.first().key}" }) { row ->
                        GridRow(row, columns, gap = 24f) { lineRow(it, Modifier) }
                    }
                }
            }
            item(key = "shop-footer") {
                Column(Modifier.padding(top = 8.dp, bottom = 16.dp)) {
                    OutlinedButton(onClick = onClearTicks, enabled = hasTicks, colors = dclOutlinedButtonColors()) {
                        Text(stringResource(R.string.cook_clear_ticks))
                    }
                    Text(
                        CoachShopping.CLEAR_TICKS_FOOTNOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val noting = notingKey?.let { key -> lines.firstOrNull { it.key == key } }
    if (noting != null) {
        NoteDialog(
            line = noting,
            onDismiss = { notingKey = null },
            onSave = { onNote(noting, it); notingKey = null }
        )
    }
}

/** One line: the tick, the text with its note under it, Note, and Remove for an added line. */
@Composable
private fun ShoppingLineRow(
    line: ShownShoppingLine,
    onToggle: () -> Unit,
    onNote: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).toggleable(value = line.checked, role = Role.Checkbox, onValueChange = { onToggle() }),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = line.checked, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(
                    line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    textDecoration = if (line.checked) TextDecoration.LineThrough else null,
                    color = if (line.checked) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified
                )
                line.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        TextButton(
            onClick = onNote,
            modifier = Modifier.semantics { contentDescription = str(R.string.cook_note_on, line.name) },
            colors = dclTextButtonColors()
        ) { Text(stringResource(R.string.cook_note)) }
        if (line.addedItemId != null) {
            TextButton(
                onClick = onRemove,
                modifier = Modifier.semantics { contentDescription = str(R.string.remove_name, line.name) },
                colors = dclTextButtonColors()
            ) { Text(stringResource(R.string.cook_remove)) }
        }
    }
}

/** A one-line note. Saving it empty removes the note. */
@Composable
private fun NoteDialog(line: ShownShoppingLine, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable(line.key) { mutableStateOf(line.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cook_note)) },
        text = {
            Column {
                Text(line.text, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.cook_add_a_note)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                    colors = dclTextFieldColors()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_save)) } },
        dismissButton = { TextButton(onClick = onDismiss, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_cancel)) } }
    )
}

/**
 * "Add ingredients to the list" for one recipe: a servings stepper from the recipe's own servings,
 * by 0.5 and never below 0.5, then Add. The lines are [CoachShoppingList.build] at those servings
 * -- the plan's own aggregation -- each stored as [CoachShoppingList.addedItemText]. They go to the
 * plan's client; with none picked, the client chips show here first.
 */
@Composable
private fun AddIngredientsDialog(
    recipe: Recipe,
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    onDismiss: () -> Unit,
    onAdd: (clientId: String, texts: List<String>) -> Unit
) {
    var servings by rememberSaveable(recipe.id) { mutableDoubleStateOf(CoachShopping.startingServings(recipe)) }
    val client = clients.firstOrNull { it.id == selectedClientId }
    val texts = CoachShoppingList.build(recipe, servings).map(CoachShoppingList::addedItemText)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cook_add_ingredients_to_the_list)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(recipe.name.ifBlank { stringResource(R.string.untitled) }, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                if (client == null) {
                    Text(stringResource(R.string.cook_whose_list), style = MaterialTheme.typography.labelMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        clients.forEach { c ->
                            FilterChip(selected = false, onClick = { onPickClient(c.id) }, label = { Text(c.name) })
                        }
                    }
                } else {
                    Text(stringResource(R.string.to_clients_list, client.name), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { servings = CoachShopping.stepServings(servings, up = false) },
                        enabled = servings > CoachShopping.SERVINGS_STEP,
                        modifier = Modifier.semantics { contentDescription = str(R.string.fewer_servings) },
                        colors = dclOutlinedButtonColors()
                    ) { Text("−") }
                    Text(
                        CookPlanWeek.servingsLabel(servings),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    OutlinedButton(
                        onClick = { servings = CoachShopping.stepServings(servings, up = true) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.more_servings) },
                        colors = dclOutlinedButtonColors()
                    ) { Text("+") }
                }
                Spacer(Modifier.height(8.dp))
                if (texts.isEmpty()) {
                    Text(stringResource(R.string.cook_this_recipe_has_no_ingredients), style = MaterialTheme.typography.bodyMedium)
                } else {
                    texts.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { client?.let { onAdd(it.id, texts) } },
                enabled = client != null && texts.isNotEmpty(),
                colors = dclTextButtonColors()
            ) { Text(stringResource(R.string.cook_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_cancel)) } }
    )
}

/** A "Send to Coach" link waiting in [CookScreen]'s review queue. */
private data class PendingReview(val id: String, val link: String)

private val PendingReviewSaver = listSaver<SnapshotStateList<PendingReview>, String>(
    save = { queue -> queue.flatMap { listOf(it.id, it.link) } },
    restore = { flat -> flat.chunked(2).map { PendingReview(it[0], it[1]) }.toMutableStateList() }
)

/**
 * [fromLink] opens [recipe] as a review of a page sent from the browser: titled
 * so, closed only by Save or by a Cancel that asks first, since nothing of it
 * is stored yet. With [servingsStated] false the page published no yield, so
 * Serves starts blank and Save waits for the coach's count -- never a guessed
 * one, which every macro would be divided by.
 */
@Composable
private fun RecipeEditor(
    recipe: Recipe,
    /** The tags in use across the library, for the Tags field's suggestions. */
    tagChips: List<String>,
    onCancel: () -> Unit,
    onSave: (Recipe) -> Unit,
    fromLink: Boolean = false,
    servingsStated: Boolean = true
) {
    val context = LocalContext.current
    var name by rememberSaveable(recipe.id) { mutableStateOf(recipe.name) }
    val startingServings = if (fromLink && !servingsStated) "" else recipe.servings.trimZeros()
    var servings by rememberSaveable(recipe.id) { mutableStateOf(startingServings) }
    // One line per ingredient, exactly as typed. The parser reads these for the
    // shopping list, but what the coach wrote is what is stored -- a re-save
    // must never launder "a pinch" into nothing.
    var ingredients by rememberSaveable(recipe.id) { mutableStateOf(recipe.rawIngredients.joinToString("\n")) }
    var steps by rememberSaveable(recipe.id) { mutableStateOf(recipe.steps.joinToString("\n")) }
    var tags by rememberSaveable(recipe.id, saver = StringListStateSaver) { mutableStateOf(recipe.tags) }

    // Macros. Blank rather than "0" when the recipe carries none, because the
    // whole point below is that an untouched field must not become a measured
    // zero on a client's phone.
    val macros = recipe.nutritionPerServing
    var calories by rememberSaveable(recipe.id) { mutableStateOf(macroFieldText(macros) { it.calories }) }
    var protein by rememberSaveable(recipe.id) { mutableStateOf(macroFieldText(macros) { it.proteinG }) }
    var carbs by rememberSaveable(recipe.id) { mutableStateOf(macroFieldText(macros) { it.carbsG }) }
    var fat by rememberSaveable(recipe.id) { mutableStateOf(macroFieldText(macros) { it.fatG }) }
    var fiber by rememberSaveable(recipe.id) { mutableStateOf(macroFieldText(macros) { it.fiberG }) }
    // Saturated fat, sugar, sodium: each optional on its own, blank when unknown.
    var saturatedFat by rememberSaveable(recipe.id) { mutableStateOf(macros?.saturatedFatG?.trimZeros() ?: "") }
    var sugar by rememberSaveable(recipe.id) { mutableStateOf(macros?.sugarG?.trimZeros() ?: "") }
    var sodium by rememberSaveable(recipe.id) { mutableStateOf(macros?.sodiumMg?.trimZeros() ?: "") }

    // Weight. The unit is the coach's own display preference, remembered
    // across recipes; the model is always grams.
    val weightPrefs = remember { context.getSharedPreferences("cook", android.content.Context.MODE_PRIVATE) }
    var weightUnit by remember { mutableStateOf(RecipeWeightUnit.fromKey(weightPrefs.getString("recipeWeightUnit", null))) }
    var totalWeight by remember(recipe.id) {
        mutableStateOf(recipe.totalWeightGrams?.let { roundOne(weightUnit.fromGrams(it)).trimZeros() } ?: "")
    }

    // Paste a recipe written out as text -- a video caption, an email, a card
    // off the fridge. Offered only on a new recipe: pasting over one that
    // exists would replace the coach's work rather than start from it.
    val isNew = recipe.name.isBlank()
    var pasting by rememberSaveable(recipe.id) { mutableStateOf(false) }
    var pasteText by rememberSaveable(recipe.id) { mutableStateOf("") }
    var splitAdvice by remember(recipe.id) { mutableStateOf<String?>(null) }

    // Import from a photo: up to four pictures from the system Photo Picker (no permission), read
    // on the device, their text put in the paste box as a paste is. The pictures are content URIs
    // held only while read; nothing of them is stored.
    var photo by remember(recipe.id) { mutableStateOf(PhotoImport()) }
    val photoScope = rememberCoroutineScope()
    val reader = remember { TesseractRecipeReader(context) }
    DisposableEffect(reader) { onDispose { reader.close() } }
    val pickPhotos = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PhotoRecipeText.MAX_PICTURES)
    ) { uris ->
        if (uris.isEmpty()) {
            photo = photo.cancelled()
            return@rememberLauncherForActivityResult
        }
        photo = photo.picked(uris.size)
        pasting = true
        photoScope.launch {
            // A picture that will not decode reads as no text, which says so; it never crashes the editor.
            val text = runCatching { reader.text(uris) }.getOrDefault("")
            photo = photo.finished(text)
            photo.boxText?.let { pasteText = it }
        }
    }

    // Compared with what the recipe itself says rather than with a snapshot
    // taken on first composition, so an edit survives a rotation still counted
    // as an edit.
    // A recipe from a link is all unsaved, typed or not.
    val changed = fromLink ||
        name != recipe.name ||
        servings != startingServings ||
        ingredients != recipe.rawIngredients.joinToString("\n") ||
        steps != recipe.steps.joinToString("\n") ||
        tags != recipe.tags ||
        calories != macroFieldText(macros) { it.calories } ||
        protein != macroFieldText(macros) { it.proteinG } ||
        carbs != macroFieldText(macros) { it.carbsG } ||
        fat != macroFieldText(macros) { it.fatG } ||
        fiber != macroFieldText(macros) { it.fiberG } ||
        saturatedFat != (macros?.saturatedFatG?.trimZeros() ?: "") ||
        sugar != (macros?.sugarG?.trimZeros() ?: "") ||
        sodium != (macros?.sodiumMg?.trimZeros() ?: "") ||
        enteredWeightGrams(totalWeight, weightUnit) != recipe.totalWeightGrams?.let { g ->
            enteredWeightGrams(roundOne(weightUnit.fromGrams(g)).trimZeros(), weightUnit)
        } ||
        pasteText.isNotBlank()
    var confirmingDiscard by rememberSaveable(recipe.id) { mutableStateOf(false) }
    val requestCancel = { if (changed) confirmingDiscard = true else onCancel() }
    // The bundled catalogue, Coach iOS's "From the catalogue". It takes the
    // editor's place rather than stacking over it, and Done brings the empty
    // form back. Its Add is this editor's own Save, under this new recipe's id,
    // so a copied recipe reaches the library by exactly the path a written one
    // does.
    var browsingCatalogue by rememberSaveable(recipe.id) { mutableStateOf(false) }
    // The "Send to Coach" bookmarklet: stacked over the editor, which it does not touch.
    var showingBookmarklet by rememberSaveable(recipe.id) { mutableStateOf(false) }
    if (browsingCatalogue) {
        RecipeCatalogDialog(
            onDone = { browsingCatalogue = false },
            onAdd = { copied ->
                browsingCatalogue = false
                onSave(copied.copy(id = recipe.id))
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = requestCancel,
        properties = EditorDialogProperties,
        title = { Text(stringResource(if (fromLink || recipe.name.isBlank()) R.string.cook_new_recipe else R.string.cook_edit_recipe)) },
        text = {
            // Scrolls. It did not, which was harmless with four fields and
            // unusable with the macro section: on a phone the lower fields sat
            // below the dialog's edge with no way to reach them. LIFT Android's
            // recipe dialog scrolls the same way.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // `CaptionRecipe` only PROPOSES a split. It fills the fields
                // below and the coach checks them before saving -- so a wrong
                // split costs an edit, never a number. The parser still reads
                // the quantities on save and still refuses to weigh a volume.
                if (isNew) {
                    if (!pasting) {
                        // Stacked, not side by side: in a phone's dialog the pair
                        // does not fit on one line and the second label wrapped.
                        Column {
                            TextButton(onClick = { pasting = true }, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_paste_a_recipe)) }
                            TextButton(
                                onClick = {
                                    pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = photo.canPick,
                                colors = dclTextButtonColors()
                            ) { Text(PhotoImport.ACTION) }
                            // Only while the form is untouched: the catalogue's Add
                            // saves the recipe it shows, and would otherwise drop
                            // whatever the coach had typed here.
                            if (!changed) {
                                TextButton(onClick = { browsingCatalogue = true }, colors = dclTextButtonColors()) {
                                    Text(stringResource(R.string.cook_from_the_catalog))
                                }
                            }
                            TextButton(onClick = { showingBookmarklet = true }, colors = dclTextButtonColors()) {
                                Text(BookmarkletText.OFFER)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = pasteText,
                            onValueChange = { pasteText = it },
                            label = { Text(stringResource(R.string.cook_paste_the_recipe_s_text)) },
                            colors = dclTextFieldColors()
                        )
                        // After a photo: reading, the numbers to check, or that nothing was read.
                        photo.note?.let { line ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!photo.canPick) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(line, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(PASTE_WEBSITE_NOTE, style = MaterialTheme.typography.bodySmall)
                        Row {
                            TextButton(
                                enabled = pasteText.isNotBlank() && photo.canPick,
                                onClick = {
                                    val parsed = CaptionRecipe.parse(pasteText)
                                    if (parsed.isEmpty) {
                                        splitAdvice = str(R.string.cook_split_nothing)
                                    } else {
                                        name = parsed.name.orEmpty()
                                        ingredients = parsed.ingredientLines.joinToString("\n")
                                        steps = parsed.steps.joinToString("\n")
                                        // Only ever from an explicit "serves 4".
                                        // A guessed yield silently divides every
                                        // macro by a number nobody chose.
                                        parsed.servings?.let { servings = it.trimZeros() }
                                        splitAdvice = when (parsed.split) {
                                            Split.LABELLED ->
                                                str(R.string.cook_split_labelled)
                                            Split.INFERRED ->
                                                str(R.string.cook_split_inferred)
                                            Split.UNSORTED ->
                                                str(R.string.cook_split_unsorted)
                                        } + if (parsed.servings == null) {
                                            " " + str(R.string.cook_split_no_servings)
                                        } else ""
                                        pasting = false
                                        pasteText = ""
                                        photo = PhotoImport()
                                    }
                                },
                                colors = dclTextButtonColors()
                            ) { Text(stringResource(R.string.cook_read_it)) }
                            TextButton(
                                onClick = { pasting = false; pasteText = ""; photo = PhotoImport() },
                                enabled = photo.canPick,
                                colors = dclTextButtonColors()
                            ) { Text(stringResource(R.string.cook_cancel)) }
                        }
                    }
                    splitAdvice?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (fromLink) {
                    Text(linkReviewNote(recipe, servingsStated), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(value = name, onValueChange = { name = it },
                                  label = { Text(stringResource(R.string.cook_name)) }, singleLine = true, colors = dclTextFieldColors())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = servings, onValueChange = { servings = it },
                                  label = { Text(stringResource(R.string.cook_serves)) }, singleLine = true, colors = dclTextFieldColors())

                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.cook_total_weight_of_the_finished), style = MaterialTheme.typography.labelLarge)
                Row {
                    RecipeWeightUnit.entries.forEach { unit ->
                        TextButton(
                            onClick = {
                                if (unit == weightUnit) return@TextButton
                                // Convert through grams, never relabel. Switching
                                // units must keep the mass the coach entered --
                                // relabelling turned 1200 g into 1200 oz on iOS
                                // before this rule existed there.
                                totalWeight = reweigh(totalWeight, weightUnit, unit)
                                weightUnit = unit
                                weightPrefs.edit().putString("recipeWeightUnit", unit.name).apply()
                            },
                            colors = dclTextButtonColors()
                        ) {
                            Text(if (unit == weightUnit) "\u2713 ${unit.label}" else unit.label)
                        }
                    }
                }
                OutlinedTextField(
                    value = totalWeight,
                    onValueChange = { totalWeight = it },
                    label = { Text(stringResource(R.string.cook_total_weight_unit, weightUnit.abbreviation)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    colors = dclTextFieldColors()
                )
                perServingWeight(totalWeight, servings, weightUnit)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(R.string.cook_weight_note),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = ingredients, onValueChange = { ingredients = it },
                                  label = { Text(stringResource(R.string.cook_ingredients_one_per_line)) }, colors = dclTextFieldColors())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = steps, onValueChange = { steps = it },
                                  label = { Text(stringResource(R.string.cook_steps_one_per_line)) }, colors = dclTextFieldColors())

                Spacer(Modifier.height(12.dp))
                TagsField(tags = tags, tagChips = tagChips, onTags = { tags = it })

                // Macros were missing here entirely. `Recipe.nutritionPerServing`
                // has always existed, the JSON codec round-trips all five values
                // and `CookPlanEncoder` already sends them as `u` -- so a recipe
                // that arrived with macros displayed and forwarded them
                // correctly, and a coach simply had no way to enter or correct
                // any of it on this device.
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.cook_macros_per_serving), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.cook_macros_note),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                MacroField(stringResource(R.string.macro_calories), "kcal", calories) { calories = it }
                MacroField(stringResource(R.string.macro_protein), "g", protein) { protein = it }
                MacroField(stringResource(R.string.macro_carbs), "g", carbs) { carbs = it }
                MacroField(stringResource(R.string.macro_fat), "g", fat) { fat = it }
                MacroField(stringResource(R.string.macro_fiber), "g", fiber) { fiber = it }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.cook_also_per_serving), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.cook_also_per_serving_note),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                MacroField(stringResource(R.string.nutrient_saturated_fat), "g", saturatedFat) { saturatedFat = it }
                MacroField(stringResource(R.string.nutrient_sugar), "g", sugar) { sugar = it }
                MacroField(stringResource(R.string.nutrient_sodium), "mg", sodium) { sodium = it }

                // Coach iOS's line under the macros of an imported estimate,
                // with the source's own note. Save carries the flag, so this
                // describes the recipe as it was opened.
                estimatedNote(recipe)?.let { shown ->
                    Spacer(Modifier.height(8.dp))
                    Text(shown.note, style = MaterialTheme.typography.bodySmall)
                    shown.source?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() &&
                    (!fromLink || servings.trim().toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true),
                onClick = {
                    onSave(
                        recipe.copy(
                            name = name.trim(),
                            servings = servings.toDoubleOrNull() ?: recipe.servings,
                            rawIngredients = editorLines(ingredients),
                            steps = editorLines(steps),
                            tags = RecipeTags.normalize(tags),
                            nutritionPerServing = enteredMacros(
                                calories, protein, carbs, fat, fiber, recipe.nutritionPerServing,
                                saturatedFat = saturatedFat, sugar = sugar, sodium = sodium
                            ),
                            totalWeightGrams = enteredWeightGrams(totalWeight, weightUnit)
                        )
                    )
                },
                colors = dclTextButtonColors()
            ) { Text(stringResource(R.string.cook_save)) }
        },
        dismissButton = { TextButton(onClick = requestCancel, colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_cancel)) } }
    )
    // After the editor's dialog, so it is stacked on top of it even when both are composed
    // at once, as after a rotation or a dark-mode change. Before it, it came back underneath,
    // where nobody could see it, and Cancel and Back did nothing.
    if (confirmingDiscard) {
        DiscardChangesDialog(
            what = recipe.name.ifBlank { stringResource(R.string.cook_this_recipe) },
            onKeepEditing = { confirmingDiscard = false },
            onDiscard = { confirmingDiscard = false; onCancel() }
        )
    }
    if (showingBookmarklet) {
        BookmarkletDialog(onDone = { showingBookmarklet = false })
    }
}


/** One labelled macro row. The unit is shown because kcal and grams are not
 *  the same thing and a column of bare numbers does not say which is which. */
@Composable
private fun MacroField(
    label: String,
    unit: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("$label ($unit)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        colors = dclTextFieldColors()
    )
    Spacer(Modifier.height(8.dp))
}

/**
 * The macro rule, kept out of the composable so it can be tested.
 *
 * Null unless something was actually typed: an untouched form must never write
 * zeros, because a zero here becomes a zero-calorie dinner in a client's day
 * total. This is the rule `MacroFields.entered` holds on iOS and the web app's
 * recipe form holds in `app.js`.
 *
 * **Blank fiber stays unknown** (kit-android 1.10.0): [RecipeNutrition.fiberG]
 * is nullable, as Coach iOS's `NutritionFacts.fiberG` is, so a blank fiber
 * field with real calories saves null and reopens blank. The plan link still
 * ships `u[4] = 0` for it -- PLAN-FORMAT's `u` is five plain numbers -- but the
 * recipe, the backup and every screen here keep the difference.
 *
 * `estimated` is carried from the existing figure rather than reset: a coach
 * correcting one number on an imported recipe has not turned it into a
 * measurement.
 */
internal fun enteredMacros(
    calories: String,
    protein: String,
    carbs: String,
    fat: String,
    fiber: String,
    existing: RecipeNutrition?,
    saturatedFat: String = "",
    sugar: String = "",
    sodium: String = ""
): RecipeNutrition? {
    val values = listOf(calories, protein, carbs, fat, fiber).map { it.trim().toDoubleOrNull() }
    // Saturated fat, sugar and sodium are each nullable and blank stays
    // unknown. Negative or non-finite is not a reading.
    val details = listOf(saturatedFat, sugar, sodium)
        .map { it.trim().toDoubleOrNull()?.takeIf { v -> v.isFinite() && v >= 0 } }
    if (values.all { it == null } && details.all { it == null }) return null
    // Only details typed: the five macros hold placeholder zeros that
    // `hasMacros` reads as "not entered", so `u` is not sent and the fields
    // reopen blank. The shape Coach iOS's NutritionFacts has for the same case.
    return RecipeNutrition(
        calories = values[0] ?: 0.0,
        proteinG = values[1] ?: 0.0,
        carbsG = values[2] ?: 0.0,
        fatG = values[3] ?: 0.0,
        fiberG = values[4],
        estimated = existing?.estimated ?: false,
        saturatedFatG = details[0],
        sugarG = details[1],
        sodiumMg = details[2]
    )
}

/**
 * The text a macro field opens with: blank when the recipe has no macros at all
 * -- no nutrition, or nutrition holding only saturated fat, sugar or sodium,
 * whose five macros are placeholders (see `hasMacros`) -- or unknown fiber. Showing those as "0"
 * would put a zero in front of the coach that the next Save turns into fact.
 */
internal fun macroFieldText(nutrition: RecipeNutrition?, pick: (RecipeNutrition) -> Double?): String =
    nutrition?.takeIf { it.hasMacros }?.let { pick(it)?.trimZeros() } ?: ""


private fun roundOne(value: Double): Double = Math.round(value * 10) / 10.0

/**
 * The typed weight in grams, or null when blank or not a positive number. A
 * recipe without a weight keeps planning by servings, so blank is a real
 * answer, not a zero.
 */
internal fun enteredWeightGrams(text: String, unit: RecipeWeightUnit): Double? =
    text.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let { unit.toGrams(it) }

/** Rewrites a displayed weight from one unit into another, through grams. */
internal fun reweigh(text: String, from: RecipeWeightUnit, to: RecipeWeightUnit): String {
    val grams = enteredWeightGrams(text, from) ?: return text
    return roundOne(to.fromGrams(grams)).trimZeros()
}

/** "4 servings · 300 g each", when both numbers are known. */
internal fun perServingWeight(totalText: String, servingsText: String, unit: RecipeWeightUnit): String? {
    val total = totalText.trim().toDoubleOrNull()?.takeIf { it > 0 } ?: return null
    val count = servingsText.trim().toDoubleOrNull()?.takeIf { it > 0 } ?: return null
    val each = roundOne(total / count).trimZeros()
    return plural(R.plurals.servings_count, if (count == 1.0) 1 else 2, count.trimZeros()) +
        " \u00B7 " + str(R.string.cook_weight_each, each, unit.abbreviation)
}


private val StringListStateSaver = androidx.compose.runtime.saveable.listSaver<
    androidx.compose.runtime.MutableState<List<String>>, String>(
    save = { it.value },
    restore = { mutableStateOf(it) }
)

/**
 * The editor's **Tags**: the recipe's tags as chips (tap one to take it off), an **Add tag** field
 * that stops at [RecipeTags.EDITOR_MAX_LENGTH] characters, and suggestions from the tags already in
 * use. Every change goes through [RecipeTags.normalize], so "Dinner" after "dinner" adds nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsField(tags: List<String>, tagChips: List<String>, onTags: (List<String>) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    val add = { text: String ->
        onTags(RecipeTags.normalize(tags + text))
        draft = ""
    }
    Text(stringResource(R.string.cook_tags), style = MaterialTheme.typography.labelLarge)
    if (tags.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { tag ->
                InputChip(
                    selected = false,
                    onClick = { onTags(tags.filterNot { it == tag }) },
                    label = { Text(tag) },
                    trailingIcon = { Text("\u00D7") },
                    modifier = Modifier.semantics { contentDescription = str(R.string.remove_name, tag) }
                )
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it.take(RecipeTags.EDITOR_MAX_LENGTH) },
            placeholder = { Text(stringResource(R.string.cook_add_tag)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) add(draft) }),
            modifier = Modifier.weight(1f).semantics { contentDescription = str(R.string.cook_add_tag) },
            colors = dclTextFieldColors()
        )
        TextButton(onClick = { add(draft) }, enabled = draft.isNotBlank(), colors = dclTextButtonColors()) { Text(stringResource(R.string.cook_add_tag)) }
    }
    val suggestions = RecipeTags.suggestions(draft, tags, tagChips)
    if (suggestions.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.take(12).forEach { tag ->
                SuggestionChip(onClick = { add(tag) }, label = { Text(tag) })
            }
        }
    }
}
