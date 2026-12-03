package com.dugcanlift.coach.ui

/**
 * "Import from a photo" in the recipe editor, as a value with no Android in it (this repo has no
 * Compose harness): up to four pictures from the system Photo Picker, read on the device by the
 * kit's `TesseractRecipeReader`, their text put in the paste box exactly as a paste is. Nothing is
 * saved from a photo -- the coach taps Read it, checks the split and saves -- and the picture is
 * never stored, backed up or sent.
 *
 * Each change returns a new value, so the screen holds it in one `mutableStateOf`.
 */
data class PhotoImport(val phase: Phase = Phase.Idle) {

    sealed interface Phase {
        data object Idle : Phase
        data object Reading : Phase
        data class Done(val text: String) : Phase
        data object NothingRead : Phase
    }

    /** The picker returned [count] pictures. None is a cancel, and changes nothing. */
    fun picked(count: Int): PhotoImport = if (count <= 0) this else PhotoImport(Phase.Reading)

    /** The reader came back. Nothing at all, from every picture, is the one failure. */
    fun finished(text: String): PhotoImport =
        PhotoImport(if (text.isBlank()) Phase.NothingRead else Phase.Done(text))

    /** The picker was closed without a choice: the box stays as it was. */
    fun cancelled(): PhotoImport = this

    /** What replaces the box's text, or null to leave it alone. */
    val boxText: String? get() = (phase as? Phase.Done)?.text

    /** The line under the box. */
    val note: String?
        get() = when (phase) {
            Phase.Reading -> READING
            Phase.NothingRead -> NOTHING_READ
            is Phase.Done -> CHECK_NUMBERS
            Phase.Idle -> null
        }

    /** A second pick is not offered while a read runs. */
    val canPick: Boolean get() = phase != Phase.Reading

    companion object {
        const val ACTION = "Import from a photo"
        const val READING = "Reading the photo…"
        const val NOTHING_READ = "Couldn't read any text in that photo. Try a clearer or closer one."
        const val CHECK_NUMBERS = "Check the numbers. A photo can misread them."
    }
}
