package com.example.pettranslator.audio

import android.content.Context
import com.example.pettranslator.domain.PetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class PetClipType { SINGLE, CONTINUOUS }

data class PetSoundAsset(
    val audioId: String,
    val petType: PetType,
    val clipType: PetClipType,
    val durationMs: Long,
    val sourceGroup: String,
    val overlaps: Set<String> = emptySet(),
    val defaultForShortInput: Boolean = true,
    val available: Boolean = true,
    val assetPath: String = "pet_audio/$audioId.m4a",
)

/**
 * Durations and overlap pairs come from the reviewed B3.2.3 optimization metadata.
 * Availability here permits inclusion in the Debug library; actual playback also
 * requires the matching packaged asset. Release has no pet audio assets.
 */
object PetSoundCatalog {
    val assets: List<PetSoundAsset> = listOf(
        PetSoundAsset("cat_continuous_01", PetType.Cat, PetClipType.CONTINUOUS, 6810, "video01_track01"),
        PetSoundAsset("cat_continuous_02", PetType.Cat, PetClipType.CONTINUOUS, 6008, "video02_track01",
            overlaps = setOf("cat_continuous_03", "cat_single_01", "cat_single_02")),
        PetSoundAsset("cat_continuous_03", PetType.Cat, PetClipType.CONTINUOUS, 1910, "video02_track01",
            overlaps = setOf("cat_continuous_02")),
        PetSoundAsset("cat_continuous_04", PetType.Cat, PetClipType.CONTINUOUS, 8055, "video07_track01",
            overlaps = setOf("cat_single_03", "cat_single_04", "cat_single_05")),
        PetSoundAsset("cat_continuous_05", PetType.Cat, PetClipType.CONTINUOUS, 15310, "video08_track01",
            defaultForShortInput = false),
        PetSoundAsset("cat_continuous_06", PetType.Cat, PetClipType.CONTINUOUS, 1850, "video10_track01",
            overlaps = setOf("cat_continuous_08")),
        PetSoundAsset("cat_continuous_07", PetType.Cat, PetClipType.CONTINUOUS, 5190, "video09_track01"),
        PetSoundAsset("cat_continuous_08", PetType.Cat, PetClipType.CONTINUOUS, 6553, "video10_track01",
            overlaps = setOf("cat_continuous_06", "cat_continuous_09")),
        PetSoundAsset("cat_continuous_09", PetType.Cat, PetClipType.CONTINUOUS, 1893, "video10_track01",
            overlaps = setOf("cat_continuous_08")),
        PetSoundAsset("cat_continuous_10", PetType.Cat, PetClipType.CONTINUOUS, 6884, "manual_cat_10"),
        PetSoundAsset("cat_continuous_11", PetType.Cat, PetClipType.CONTINUOUS, 4011, "manual_cat_11"),
        PetSoundAsset("cat_continuous_12", PetType.Cat, PetClipType.CONTINUOUS, 5378, "manual_cat_12"),
        PetSoundAsset("cat_continuous_13", PetType.Cat, PetClipType.CONTINUOUS, 2626, "manual_cat_13"),
        PetSoundAsset("cat_continuous_14", PetType.Cat, PetClipType.CONTINUOUS, 1740, "manual_cat_14"),
        PetSoundAsset("cat_continuous_15", PetType.Cat, PetClipType.CONTINUOUS, 16732, "manual_cat_15",
            defaultForShortInput = false),
        PetSoundAsset("cat_continuous_16", PetType.Cat, PetClipType.CONTINUOUS, 10332, "manual_cat_16",
            defaultForShortInput = false),
        PetSoundAsset("cat_single_01", PetType.Cat, PetClipType.SINGLE, 790, "video02_track01",
            overlaps = setOf("cat_continuous_02")),
        PetSoundAsset("cat_single_02", PetType.Cat, PetClipType.SINGLE, 910, "video02_track01",
            overlaps = setOf("cat_continuous_02")),
        PetSoundAsset("cat_single_03", PetType.Cat, PetClipType.SINGLE, 1550, "video07_track01",
            overlaps = setOf("cat_continuous_04")),
        PetSoundAsset("cat_single_04", PetType.Cat, PetClipType.SINGLE, 1450, "video07_track01",
            overlaps = setOf("cat_continuous_04")),
        PetSoundAsset("cat_single_05", PetType.Cat, PetClipType.SINGLE, 2135, "video07_track01",
            overlaps = setOf("cat_continuous_04")),
        PetSoundAsset("cat_single_06", PetType.Cat, PetClipType.SINGLE, 1396, "manual_cat_single_06"),
        PetSoundAsset("cat_single_07", PetType.Cat, PetClipType.SINGLE, 1463, "manual_cat_single_07"),
        PetSoundAsset("cat_single_08", PetType.Cat, PetClipType.SINGLE, 1224, "manual_cat_single_08"),
        PetSoundAsset("cat_single_09", PetType.Cat, PetClipType.SINGLE, 2248, "manual_cat_single_09"),
        PetSoundAsset("cat_single_10", PetType.Cat, PetClipType.SINGLE, 1556, "manual_cat_single_10"),
        PetSoundAsset("cat_single_11", PetType.Cat, PetClipType.SINGLE, 1332, "manual_cat_single_11"),
        PetSoundAsset("cat_single_12", PetType.Cat, PetClipType.SINGLE, 955, "manual_cat_single_12"),
        PetSoundAsset("cat_single_13", PetType.Cat, PetClipType.SINGLE, 2040, "manual_cat_single_13"),
        PetSoundAsset("cat_single_14", PetType.Cat, PetClipType.SINGLE, 1567, "manual_cat_single_14"),
        PetSoundAsset("dog_continuous_01", PetType.Dog, PetClipType.CONTINUOUS, 4560, "manual_dog_01"),
        PetSoundAsset("dog_continuous_02", PetType.Dog, PetClipType.CONTINUOUS, 1593, "manual_dog_02"),
        PetSoundAsset("dog_continuous_03", PetType.Dog, PetClipType.CONTINUOUS, 5276, "manual_dog_03"),
        PetSoundAsset("dog_continuous_04", PetType.Dog, PetClipType.CONTINUOUS, 3410, "manual_dog_04"),
        PetSoundAsset("dog_continuous_05", PetType.Dog, PetClipType.CONTINUOUS, 4650, "manual_dog_05"),
        PetSoundAsset("dog_continuous_06", PetType.Dog, PetClipType.CONTINUOUS, 4290, "manual_dog_06"),
        PetSoundAsset("dog_continuous_07", PetType.Dog, PetClipType.CONTINUOUS, 8698, "manual_dog_07",
            defaultForShortInput = false),
        PetSoundAsset("dog_continuous_08", PetType.Dog, PetClipType.CONTINUOUS, 6510, "manual_dog_08",
            defaultForShortInput = false),
        PetSoundAsset("dog_continuous_09", PetType.Dog, PetClipType.CONTINUOUS, 8805, "manual_dog_09",
            defaultForShortInput = false),
        PetSoundAsset("dog_continuous_10", PetType.Dog, PetClipType.CONTINUOUS, 7450, "manual_dog_10",
            defaultForShortInput = false),
        PetSoundAsset("dog_continuous_11", PetType.Dog, PetClipType.CONTINUOUS, 6034, "manual_dog_11",
            defaultForShortInput = false),
        PetSoundAsset("dog_continuous_12", PetType.Dog, PetClipType.CONTINUOUS, 8751, "manual_dog_12",
            defaultForShortInput = false),
        PetSoundAsset("dog_single_01", PetType.Dog, PetClipType.SINGLE, 1410, "manual_dog_single_01"),
        PetSoundAsset("dog_single_02", PetType.Dog, PetClipType.SINGLE, 1830, "manual_dog_single_02"),
        PetSoundAsset("dog_single_03", PetType.Dog, PetClipType.SINGLE, 1210, "manual_dog_single_03"),
        PetSoundAsset("dog_single_04", PetType.Dog, PetClipType.SINGLE, 1610, "manual_dog_single_04"),
        PetSoundAsset("dog_single_05", PetType.Dog, PetClipType.SINGLE, 2370, "manual_dog_single_05"),
        PetSoundAsset("dog_single_06", PetType.Dog, PetClipType.SINGLE, 1162, "manual_dog_single_06"),
        PetSoundAsset("dog_single_07", PetType.Dog, PetClipType.SINGLE, 1512, "manual_dog_single_07"),
        PetSoundAsset("dog_single_08", PetType.Dog, PetClipType.SINGLE, 2304, "manual_dog_single_08"),
        PetSoundAsset("dog_single_09", PetType.Dog, PetClipType.SINGLE, 937, "manual_dog_single_09"),
        PetSoundAsset("dog_single_10", PetType.Dog, PetClipType.SINGLE, 1645, "manual_dog_single_10"),
        PetSoundAsset("dog_single_11", PetType.Dog, PetClipType.SINGLE, 2821, "manual_dog_single_11",
            defaultForShortInput = false),
        PetSoundAsset("dog_single_12", PetType.Dog, PetClipType.SINGLE, 2142, "manual_dog_single_12"),
        PetSoundAsset("dog_single_13", PetType.Dog, PetClipType.SINGLE, 1032, "manual_dog_single_13"),
        PetSoundAsset("dog_single_14", PetType.Dog, PetClipType.SINGLE, 1593, "manual_dog_single_14"),
    )
    val byId: Map<String, PetSoundAsset> = assets.associateBy { it.audioId }
}

class AssetPetSoundLibrary(context: Context) {
    private val assets = context.applicationContext.assets

    suspend fun available(): List<PetSoundAsset> = withContext(Dispatchers.IO) {
        PetSoundCatalog.assets.filter { asset ->
            currentCoroutineContext().ensureActive()
            isReadable(asset)
        }
    }

    suspend fun findAvailable(audioId: String): PetSoundAsset? = withContext(Dispatchers.IO) {
        PetSoundCatalog.byId[audioId]?.takeIf(::isReadable)
    }

    private fun isReadable(asset: PetSoundAsset): Boolean =
        asset.available && runCatching { assets.openFd(asset.assetPath).use { it.length > 0 } }
            .getOrDefault(false)
}
