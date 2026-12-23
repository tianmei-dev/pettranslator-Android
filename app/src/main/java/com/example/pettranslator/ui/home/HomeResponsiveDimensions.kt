package com.example.pettranslator.ui.home

import com.example.pettranslator.domain.PetScene

/** Fractional centers in the cloud, with independent width and height in dp. */
internal data class HomeCloudIsland(
    val xFraction: Float,
    val yFraction: Float,
    val width: Float,
    val height: Float,
)

internal data class HomeResponsiveDimensions(
    val petButtonWidth: Float,
    val petButtonHeight: Float,
    val cloudWidth: Float,
    val cloudHeight: Float,
    val cloudTop: Float,
    val titleY: Float,
    val islands: Map<PetScene, HomeCloudIsland>,
    val centerPetYFraction: Float,
    val centerPetWidth: Float,
    val centerPetHeight: Float,
) {
    companion object {
        fun resolve(
            available: Float,
            fontScale: Float,
            contentWidth: Float,
            labelHeight: (PetScene, Float) -> Float,
        ): HomeResponsiveDimensions {
            val scale = fontScale.coerceAtLeast(1f)
            val buttonHeight = maxOf(48f, 22f * scale + 16f)
            val buttonWidth = minOf(70f + 44f * scale, (contentWidth - 44f) / 2f)
            val petSectionHeight = 22f * scale + 8f + 6f + buttonHeight
            val titleHeight = 26f * scale
            val width = contentWidth * .99f
            val expanded = scale > 1.15f || width < 310f
            val fittedHeight = (available - 4f - petSectionHeight - 6f - titleHeight / 2f) / .85f

            // Measure wrapped labels before allocating the icon and the two curved edges.
            val sideWidth = width * if (expanded) .30f else .272f
            val mealWidth = width * if (expanded) .30f else .26f
            val heldWidth = width * if (expanded) .30f else .28f
            val sideLabel = listOf(PetScene.Door, PetScene.Play, PetScene.Alone, PetScene.Unknown)
                .maxOf { labelHeight(it, sideWidth) }
            val sideHeight = maxOf(sideLabel + 42f, minOf(sideWidth * .64f, fittedHeight * .20f))
            val mealHeight = maxOf(labelHeight(PetScene.Meal, mealWidth) + 36f,
                minOf(mealWidth * .63f, fittedHeight * .17f))
            val heldHeight = maxOf(labelHeight(PetScene.Held, heldWidth) + 40f,
                minOf(heldWidth * .62f, fittedHeight * .19f))

            // Keep the meal cloud between the title and the ears, and the held cloud below
            // the paws. Short displays scroll the existing viewport instead of shrinking text.
            val height = maxOf(
                fittedHeight.coerceAtMost(width * 1.17f),
                (titleHeight / 2f + mealHeight + 10f) / (.54f - .145f - .15f),
                (heldHeight / 2f + 6f) / (.82f - .54f - .145f),
                (sideHeight + 8f) / (.704f - .397f),
            )
            val titleY = height * .15f
            val cloudTop = petSectionHeight + 6f - titleY + titleHeight / 2f
            val petHeight = minOf(height * .29f, width * .28f)
            val mealY = (titleY + titleHeight / 2f + 5f + mealHeight / 2f) / height

            // Allow the transparent corners of each cloud to surround the pet. Taller
            // multiline choices need extra clearance from both the ears and the paws.
            val sideX = when {
                expanded -> .185f
                sideHeight > height * .21f -> .192f
                else -> .204f
            }
            val clearance = if (expanded) (petHeight / 2f + sideHeight / 2f + 6f) / height else 0f
            val upperY = minOf(.397f, .54f - clearance)
            val lowerY = maxOf(.704f, .54f + clearance)
            val islands = mapOf(
                PetScene.Door to HomeCloudIsland(sideX, upperY, sideWidth, sideHeight),
                PetScene.Meal to HomeCloudIsland(.5f, mealY, mealWidth, mealHeight),
                PetScene.Play to HomeCloudIsland(1f - sideX, upperY, sideWidth, sideHeight),
                PetScene.Alone to HomeCloudIsland(sideX, lowerY, sideWidth, sideHeight),
                PetScene.Held to HomeCloudIsland(.5f, .82f, heldWidth, heldHeight),
                PetScene.Unknown to HomeCloudIsland(1f - sideX, lowerY, sideWidth, sideHeight),
            )
            return HomeResponsiveDimensions(buttonWidth, buttonHeight, width, height,
                maxOf(cloudTop, available - 4f - height), titleY, islands, .54f, width * .49f, petHeight)
        }
    }
}
