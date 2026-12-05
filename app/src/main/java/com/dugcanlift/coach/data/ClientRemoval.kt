package com.dugcanlift.coach.data

import com.dugcanlift.coach.R
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import java.io.File

/** What removing one client takes with it, counted before the coach confirms. */
data class RemovalImpact(
    val clientName: String,
    val loggedDays: Int,
    val plannedMeals: Int,
    val bookedSessions: Int
)

/** How a removal went. [problem] is set when the client went but something planned for them could not. */
data class RemovalOutcome(val removed: Boolean, val message: String, val problem: Boolean = false)

/**
 * "Remove client": the client's file, and the meals planned and sessions booked for them.
 *
 * Coach web's Remove this client and the privacy policy both promise that removing a client deletes
 * what they sent from this device. The meals and sessions go too, because each carries the client's
 * id and nothing else: with the client gone they appear in no week, can never be sent or edited,
 * and would still ride along in every backup -- data about a former client the coach can neither
 * see nor delete. Recipes and routines stay; they are the coach's own library.
 *
 * **The record of what was sent to them goes too, for the reason the meals do** ([SentPlan]): a
 * payload addressed to one person, readable on no screen once they are gone, and still in every
 * backup from now on. It is out of the confirmation sentence for the reason the picks are.
 *
 * **Road picks go too, for the reason the meals do**: a list made for one client, keyed by that
 * client's id, which with the client gone can be neither seen nor sent while still riding in every
 * backup. They are deliberately **not** in the confirmation sentence: that sentence is pinned word
 * for word by Coach iOS's and Coach web's tests as well as this repo's, and a clause added here
 * alone would break all three. Coach web's own road-picks branch left its copy alone for the same
 * reason.
 *
 * **Their shopping list goes too** -- items added to it, notes on it and its ticks
 * ([ShoppingState.removeClient]) -- and the sentence does not change either, for the same reason.
 *
 * Out of the Composable for the reason `BackupService` is: this repo has no way to test logic that
 * lives only in a screen. Blocking I/O: call it from `Dispatchers.IO`.
 */
class ClientRemoval(
    private val repo: ClientRepository,
    private val cook: CookRepository,
    private val train: TrainRepository,
    private val picks: RoadPickRepository,
    private val sentPlans: SentPlanRepository
) {
    constructor(repo: ClientRepository, filesDir: File) :
        this(repo, CookRepository(filesDir), TrainRepository(filesDir), RoadPickRepository(filesDir),
            SentPlanRepository(filesDir))

    /** Null when the client is not on this device (already removed, or never readable). */
    fun impact(clientId: String): RemovalImpact? {
        val client = repo.get(clientId) ?: return null
        val cookLibrary = cook.load()
        val trainLibrary = train.load()
        return RemovalImpact(
            clientName = client.name,
            loggedDays = client.days.size,
            plannedMeals = cookLibrary.meals.count { it.clientId == clientId },
            bookedSessions = trainLibrary.sessions.count { it.clientId == clientId }
        )
    }

    fun remove(clientId: String): RemovalOutcome {
        val name = repo.get(clientId)?.name ?: str(R.string.removal_this_client)
        // Under the import lock, so a link arriving mid-removal cannot write the client back
        // between the read above and the delete, or be deleted straight after it reported success.
        val deleted = ShareLinkImporter.withImportLock { repo.delete(clientId) }
        if (!deleted) {
            return RemovalOutcome(false, str(R.string.removal_failed, name), problem = true)
        }

        // An unreadable library is left alone rather than rewritten: saving over it is what would
        // destroy the recipes and routines it still holds. The client is still gone.
        val skipped = mutableListOf<String>()
        val cookLibrary = cook.load()
        if (cookLibrary.isUnreadable) {
            skipped += str(R.string.removal_part_planned_meals)
        } else if (cookLibrary.meals.any { it.clientId == clientId } || cookLibrary.shopping.hasClient(clientId)) {
            // Their shopping list goes in the same write: the items added to it, the notes on it,
            // and its ticks, `added:` ones included. Another client's list is untouched.
            cook.save(
                cookLibrary.recipes,
                cookLibrary.meals.filterNot { it.clientId == clientId },
                cookLibrary.shopping.removeClient(clientId)
            )
        }
        val trainLibrary = train.load()
        if (trainLibrary.isUnreadable) {
            skipped += str(R.string.removal_part_booked_sessions)
        } else if (trainLibrary.sessions.any { it.clientId == clientId }) {
            train.save(trainLibrary.routines, trainLibrary.sessions.filterNot { it.clientId == clientId })
        }
        // Same rule: an unreadable picks file is left alone rather than rewritten from an empty
        // read, which is what would destroy every other client's ticks.
        val storedPicks = picks.load()
        if (storedPicks.isUnreadable) {
            skipped += str(R.string.removal_part_road_picks)
        } else if (storedPicks.forClient(clientId).isNotEmpty()) {
            picks.removeClient(clientId)
        }
        // And the same rule again for what was sent to them.
        val storedSends = sentPlans.load()
        if (storedSends.isUnreadable) {
            skipped += str(R.string.removal_part_sent_plans)
        } else if (storedSends.forClient(clientId).isNotEmpty()) {
            sentPlans.removeClient(clientId)
        }

        return if (skipped.isEmpty()) {
            RemovalOutcome(true, str(R.string.removal_done, name))
        } else {
            RemovalOutcome(
                true,
                str(R.string.removal_done_partly, name, andList(skipped)),
                problem = true
            )
        }
    }

    companion object {
        /** "a", "a and b", "a, b and c" -- the two-item form is what this message always had. */
        private fun andList(parts: List<String>): String {
            val and = " " + str(R.string.list_and) + " "
            return if (parts.size < 3) parts.joinToString(and)
            else parts.dropLast(1).joinToString(", ") + and + parts.last()
        }

        /** The confirmation's body: what goes, in words, before anything does. */
        fun confirmationText(impact: RemovalImpact): String {
            val days = plural(R.plurals.removal_logged_days, impact.loggedDays)
            val planned = listOfNotNull(
                impact.plannedMeals.takeIf { it > 0 }?.let { plural(R.plurals.removal_planned_meals, it) },
                impact.bookedSessions.takeIf { it > 0 }?.let { plural(R.plurals.removal_booked_sessions, it) }
            )
            val also = if (planned.isEmpty()) ""
            else str(R.string.removal_confirm_also, planned.joinToString(" " + str(R.string.list_and) + " "))
            return str(R.string.removal_confirm, days, also)
        }
    }
}
