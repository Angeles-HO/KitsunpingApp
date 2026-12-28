package app.kitsunping

import app.kitsunping.update.AppUpdate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    @Test
    fun versionsAreComparedNumberByNumber() {
        assertTrue(AppUpdate.isNewer("v2.3.0", "2.2.0"))
        assertTrue(AppUpdate.isNewer("2.10", "2.9.5"))
        assertTrue(AppUpdate.isNewer("2.2.1", "2.2"))
        assertFalse(AppUpdate.isNewer("2.2.0", "2.2.0"))
        assertFalse(AppUpdate.isNewer("2.2", "2.2.0"))
        assertFalse(AppUpdate.isNewer("2.1.9", "2.2.0"))
    }

    @Test
    fun onlyThisRepositoryIsTrusted() {
        assertTrue(AppUpdate.isTrusted("https://github.com/Angeles-HO/KitsunpingApp/releases/download/v2.2.0/app-2.2.0.apk"))
        assertFalse(AppUpdate.isTrusted("http://github.com/Angeles-HO/KitsunpingApp/releases"))
        assertFalse(AppUpdate.isTrusted("https://github.com.example.com/Angeles-HO/KitsunpingApp/x.apk"))
        assertFalse(AppUpdate.isTrusted("https://github.com/Angeles-HO/KitsunpingApp/../../other/x.apk"))
    }
}
