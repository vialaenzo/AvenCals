package app.chompass.data

import app.chompass.models.LabelReaderMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** « Lire une étiquette »: on the phone (default) or with the AI provider. */
val PreferencesStore.labelReaderMode: Flow<LabelReaderMode>
    get() = stringPref(Keys.LABEL_READER_MODE).map { LabelReaderMode.fromStorage(it) }

suspend fun PreferencesStore.setLabelReaderMode(mode: LabelReaderMode) =
    setStringPref(Keys.LABEL_READER_MODE, mode.storageKey)
