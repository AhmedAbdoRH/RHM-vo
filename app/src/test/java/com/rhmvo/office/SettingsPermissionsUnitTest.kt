package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsPermissionsUnitTest {

    @After
    fun tearDown() {
        ProfileCache.clear()
    }

    @Test
    fun `only ahmed sees and can edit the assistant picture section`() {
        assertTrue(OfficeDirectory.canEditAssistantPhoto("ahmed"))

        assertFalse(OfficeDirectory.canEditAssistantPhoto("abol3zm"))
        assertFalse(OfficeDirectory.canEditAssistantPhoto("assistant"))
        assertFalse(OfficeDirectory.canEditAssistantPhoto("shawkat"))
        assertFalse(OfficeDirectory.canEditAssistantPhoto("Ahmed"))
        assertFalse(OfficeDirectory.canEditAssistantPhoto(""))
        assertFalse(OfficeDirectory.canEditAssistantPhoto(null))
        assertFalse(OfficeDirectory.canEditAssistantPhoto("unknown"))

        val allowedEditors = OfficeDirectory.members
            .map { it.username }
            .filter { OfficeDirectory.canEditAssistantPhoto(it) }
        assertEquals(listOf("ahmed"), allowedEditors)
    }

    @Test
    fun `assistant photo save and reset use existing profile schema and update cache cleanly`() {
        val updatedJson = FirebaseRestClient.buildSaveUserProfileJson(
            username = OfficeDirectory.ASSISTANT_USERNAME,
            displayName = "Bo7sen Ai",
            photoBase64 = "sampleBase64Photo"
        )
        val parsedUpdatedDoc = JSONObject(updatedJson)
            .getJSONArray("writes")
            .getJSONObject(0)
            .getJSONObject("update")
        val updatedProfile = FirebaseRestClient.parseUserProfileDocument(parsedUpdatedDoc)!!
        assertEquals("assistant", updatedProfile.username)
        assertEquals("Bo7sen Ai", updatedProfile.displayName)
        assertEquals("sampleBase64Photo", updatedProfile.photoBase64)

        ProfileCache.putProfile(updatedProfile)
        assertEquals("sampleBase64Photo", ProfileCache.resolvePhotoBase64("assistant"))

        val resetJson = FirebaseRestClient.buildSaveUserProfileJson(
            username = OfficeDirectory.ASSISTANT_USERNAME,
            displayName = "Bo7sen Ai",
            photoBase64 = null
        )
        val parsedResetDoc = JSONObject(resetJson)
            .getJSONArray("writes")
            .getJSONObject(0)
            .getJSONObject("update")
        val resetProfile = FirebaseRestClient.parseUserProfileDocument(parsedResetDoc)!!
        assertEquals("assistant", resetProfile.username)
        assertEquals("Bo7sen Ai", resetProfile.displayName)
        assertNull(resetProfile.photoBase64)

        ProfileCache.putProfile(resetProfile)
        assertNull(ProfileCache.resolvePhotoBase64("assistant"))
    }
}
