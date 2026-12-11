package fr.pilmil.core.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PilmilStudioRegistryTest {

    @Test
    fun appIdsAreUniqueAndNonBlank() {
        val entries = PilmilStudioApps.entries
        assertTrue(entries.isNotEmpty())
        val ids = entries.map { it.id }
        assertTrue(ids.all { it.isNotBlank() && it == it.lowercase() })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun legalNoticeAndUrlsAreConsistent() {
        assertEquals("Pilmil Studio · France", PilmilStudioApps.LEGAL_NOTICE)
        assertEquals("https://pilmil.fr", PilmilStudioApps.STUDIO_URL)
        assertEquals("https://github.com/Pilmil-Studio", PilmilStudioApps.GITHUB_ORG_URL)

        PilmilStudioApps.entries.forEach { app ->
            assertTrue(app.name.isNotBlank())
            assertTrue(app.shortDescription.isNotBlank())
            assertTrue(app.publicUrl.startsWith(PilmilStudioApps.STUDIO_URL))
            assertTrue(app.repositoryUrl.startsWith(PilmilStudioApps.GITHUB_ORG_URL))
        }
    }

    @Test
    fun registryContainsNoForbiddenGeographicMentionOrEmoji() {
        val forbiddenTerms = listOf(
            "alfortville",
            "94140",
            "paris",
            "creteil",
            "créteil",
            "val-de-marne",
            "ile-de-france",
            "île-de-france",
        )
        val allTexts = buildList {
            add(PilmilStudioApps.STUDIO_NAME)
            add(PilmilStudioApps.LEGAL_NOTICE)
            PilmilStudioApps.entries.forEach { app ->
                add(app.id)
                add(app.name)
                add(app.shortDescription)
                add(app.publicUrl)
                add(app.repositoryUrl)
            }
        }

        allTexts.forEach { text ->
            val lower = text.lowercase()
            forbiddenTerms.forEach { term ->
                assertFalse(
                    lower.contains(term),
                    "Mention géographique interdite '$term' détectée dans: $text",
                )
            }
            assertFalse(
                text.any { it.isSurrogate() },
                "Emoji ou caractère hors BMP détecté dans: $text",
            )
        }
    }

    @Test
    fun findByIdReturnsMatchingEntryOrNull() {
        assertNotNull(PilmilStudioApps.findById("sauve"))
        assertEquals("Fredonne", PilmilStudioApps.findById("fredonne")?.name)
        assertNull(PilmilStudioApps.findById("inconnu"))
    }
}
