package com.example.pettranslator

import com.example.pettranslator.audio.PetSoundCatalog
import com.example.pettranslator.domain.PetType
import com.example.pettranslator.ui.play.PetFunPreviewCatalog
import com.example.pettranslator.ui.play.PetFunSoundCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetFunPreviewCatalogTest {
    @Test fun allEntriesHaveDistinctPackagedSoundsForTheirPet() {
        val items = PetType.entries.flatMap(PetFunSoundCatalog::items)
        val assignments = PetFunPreviewCatalog.audioIdsBySoundId
        assertEquals(12, PetFunSoundCatalog.items(PetType.Cat).size)
        assertEquals(12, PetFunSoundCatalog.items(PetType.Dog).size)
        assertEquals(24, items.size)
        assertEquals(items.map { it.id }.toSet(), assignments.keys)
        assertEquals(24, assignments.values.toSet().size)

        for (item in items) {
            val audio = PetSoundCatalog.byId.getValue(assignments.getValue(item.id))
            assertEquals(item.petType, audio.petType)
            assertTrue(audio.available)
            assertTrue(audio.durationMs in 1_000L..20_000L)
            assertTrue(audio.overlaps.none { it in assignments.values })
        }
    }
}
