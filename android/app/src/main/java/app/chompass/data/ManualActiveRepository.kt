package app.chompass.data

import app.chompass.export.SyncDocument
import app.chompass.models.ManualActiveEntry
import app.chompass.sync.SyncRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Manual active burns. Each add/edit/delete stamps a sync revision so the rows
 * ride the WebDAV / local-backup document (sync 1.6) like the other logs.
 */
class ManualActiveRepository(
    private val prefs: PreferencesStore,
    private val sync: SyncRepository? = null,
) {
    val entries: Flow<List<ManualActiveEntry>> = prefs.manualActiveEntries.map { list ->
        list.sortedByDescending { it.date }
    }

    suspend fun caloriesForDate(date: LocalDate): Int =
        prefs.manualActiveEntries.first()
            .filter { it.date == date.toString() }
            .sumOf { it.calories }

    suspend fun add(entry: ManualActiveEntry) {
        val normalized = normalize(entry)
        prefs.editListPref(Keys.MANUAL_ACTIVE_ENTRIES, ManualActiveEntry.serializer()) { it + normalized }
        sync?.touch(normalized.id, SyncDocument.KIND_MANUAL_ACTIVE)
    }

    /**
     * Puts a deleted [entry] back (the sheet's « Défaire »): same id, at
     * [index] in the stored list when known (so it returns to its row), at the
     * end otherwise. A no-op when an entry with that id is already there.
     */
    suspend fun restore(entry: ManualActiveEntry, index: Int? = null) {
        val normalized = normalize(entry)
        prefs.editListPref(Keys.MANUAL_ACTIVE_ENTRIES, ManualActiveEntry.serializer()) { current ->
            if (current.any { it.id == entry.id }) {
                current
            } else {
                val at = (index ?: current.size).coerceIn(0, current.size)
                current.toMutableList().apply { add(at, normalized) }
            }
        }
        sync?.touch(normalized.id, SyncDocument.KIND_MANUAL_ACTIVE)
    }

    suspend fun update(id: String, name: String, calories: Int, defaultName: String = ManualActiveEntry.FALLBACK_NAME) {
        prefs.editListPref(Keys.MANUAL_ACTIVE_ENTRIES, ManualActiveEntry.serializer()) { current ->
            current.map { entry ->
                if (entry.id != id) entry
                else entry.copy(
                    name = ManualActiveEntry.normalizedName(name, defaultName),
                    calories = calories.coerceAtLeast(0),
                )
            }
        }
        sync?.touch(id, SyncDocument.KIND_MANUAL_ACTIVE)
    }

    /**
     * Sets an OpenGym entry's total (typed by hand when [manualTotal], else the
     * calculation). Name, date and the workout link are kept. No-op for other entries.
     */
    suspend fun setOpenGymTotal(id: String, calories: Int, manualTotal: Boolean) {
        var changed = false
        prefs.editListPref(Keys.MANUAL_ACTIVE_ENTRIES, ManualActiveEntry.serializer()) { current ->
            current.map { entry ->
                val link = entry.openGym
                if (entry.id != id || link == null) return@map entry
                val next = entry.copy(calories = calories.coerceAtLeast(0), openGym = link.copy(manualTotal = manualTotal))
                if (next != entry) changed = true
                next
            }
        }
        if (changed) sync?.touch(id, SyncDocument.KIND_MANUAL_ACTIVE)
    }

    /** Removes the entry [id]; returns its index in the stored list (for [restore]), or -1. */
    suspend fun delete(id: String): Int {
        var removedAt = -1
        prefs.editListPref(Keys.MANUAL_ACTIVE_ENTRIES, ManualActiveEntry.serializer()) { current ->
            removedAt = current.indexOfFirst { it.id == id }
            current.filterNot { it.id == id }
        }
        if (removedAt >= 0) sync?.tombstone(id, SyncDocument.KIND_MANUAL_ACTIVE)
        return removedAt
    }

    private fun normalize(entry: ManualActiveEntry): ManualActiveEntry = entry.copy(
        name = ManualActiveEntry.normalizedName(entry.name),
        calories = entry.calories.coerceAtLeast(0),
    )
}
