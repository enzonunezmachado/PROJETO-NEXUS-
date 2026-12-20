package com.nexus.app

import com.nexus.app.data.ai.NexusAiTabMode
import com.nexus.app.data.ai.appfunctions.NexusShareTargetParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotyrShareAndMultimodalUnitTests {

    @Test
    fun `parses shared plain text with subject into smart input launch request`() {
        val req = NexusShareTargetParser.parse(
            action = "android.intent.action.SEND",
            mimeType = "text/plain",
            sharedText = "https://www.sympla.com.br/evento/show-notyr",
            sharedSubject = "Show NOTYR SP"
        )

        assertNotNull(req)
        assertEquals(NexusAiTabMode.SMART_INPUT, req?.mode)
        assertEquals("Show NOTYR SP — https://www.sympla.com.br/evento/show-notyr", req?.initialPrompt)
        assertNull(req?.sharedImageUri)
    }

    @Test
    fun `parses shared screenshot image uri even without text`() {
        val req = NexusShareTargetParser.parse(
            action = "android.intent.action.SEND",
            mimeType = "image/png",
            sharedText = null,
            sharedImageUri = "content://media/external/images/media/42"
        )

        assertNotNull(req)
        assertEquals("", req?.initialPrompt)
        assertEquals("content://media/external/images/media/42", req?.sharedImageUri)
    }

    @Test
    fun `ignores non-send actions or empty payloads`() {
        assertNull(
            NexusShareTargetParser.parse(
                action = "android.intent.action.VIEW",
                mimeType = "text/plain",
                sharedText = "hello"
            )
        )
        assertNull(
            NexusShareTargetParser.parse(
                action = "android.intent.action.SEND",
                mimeType = "text/plain",
                sharedText = "   "
            )
        )
    }

    @Test
    fun `detects closed social links that require screenshot fallback`() {
        assertTrue(NexusShareTargetParser.isClosedSocialLink("Olha esse evento https://www.instagram.com/p/C8xyz123/"))
        assertTrue(NexusShareTargetParser.isClosedSocialLink("https://vm.tiktok.com/ZM6abc/"))
        assertTrue(NexusShareTargetParser.isClosedSocialLink("https://m.facebook.com/events/12345"))
        assertFalse(NexusShareTargetParser.isClosedSocialLink("https://www.sympla.com.br/evento/festival"))
        assertFalse(NexusShareTargetParser.isClosedSocialLink("Gastei R$ 45 no almoço hoje"))
    }
}
