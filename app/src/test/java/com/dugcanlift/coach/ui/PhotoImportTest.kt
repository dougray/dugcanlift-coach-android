package com.dugcanlift.coach.ui

import com.dugcanlift.coach.NoAppConnection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Import from a photo" (ReciMe plan 1 Task 8): the state, and how the reader is linked. */
class PhotoImportTest {

    @Test fun cancellingThePickerChangesNothing() {
        val idle = PhotoImport()
        assertEquals(idle, idle.picked(0))
        assertEquals(idle, idle.cancelled())
        assertNull(idle.picked(0).boxText)
        assertNull(idle.picked(0).note)
        // A cancel after an earlier read leaves that read's box and note alone too.
        val done = idle.picked(1).finished("2 eggs")
        assertEquals(done, done.picked(0))
    }

    @Test fun onlyAllEmptyIsAFailure() {
        val nothing = PhotoImport().picked(2).finished("   \n")
        assertEquals(PhotoImport.Phase.NothingRead, nothing.phase)
        assertEquals("Couldn't read any text in that photo. Try a clearer or closer one.", nothing.note)
        assertNull(nothing.boxText)
        // One picture with text among pictures without is a read, not a failure (the join drops
        // the empty ones before this sees the text).
        assertEquals("Lemons", PhotoImport().picked(2).finished("Lemons").boxText)
    }

    @Test fun textReplacesTheBox() {
        val read = PhotoImport().picked(1).finished("2 eggs")
        assertEquals("2 eggs", read.boxText)
        assertEquals("Check the numbers. A photo can misread them.", read.note)
    }

    @Test fun noSecondPickWhileReading() {
        val reading = PhotoImport().picked(4)
        assertFalse(reading.canPick)
        assertEquals("Reading the photo…", reading.note)
        assertTrue(reading.finished("x").canPick)
        assertTrue(PhotoImport().canPick)
    }

    private val app = NoAppConnection.mainSources().parentFile.parentFile
    private val gradle get() = File(app, "build.gradle.kts").readText()

    @Test fun everyCpuTypeShipsPhotoImport() {
        assertTrue(gradle.contains("""include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")"""))
        assertTrue(gradle.contains("isUniversalApk = true"))
        // An abiFilters beside the splits strips x86 from the universal APK the website links to.
        assertFalse(gradle.contains("abiFilters +="))
    }

    @Test fun theReaderIsTheKitsLiftocrPinnedWithLiftcore() {
        val liftcore = Regex("dugcanlift-kit-android:liftcore:([^\"]+)\"").find(gradle)!!.groupValues[1]
        assertTrue(gradle.contains("com.github.dougray.dugcanlift-kit-android:liftocr:$liftcore\""))
        // No other reader: no ML Kit, no Play services.
        assertFalse(gradle.contains("mlkit"))
        assertFalse(gradle.contains("play-services"))
    }
}
