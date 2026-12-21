package de.wildschaden.app.domain

import java.util.Locale

object RegionalMarketConstants {
    const val MAIZE = 0.65      // Silomais / Körnermais (€/m²)
    const val GRASS = 0.85      // Dauergrünland / Wiese Mittel (€/m²)
    const val GRASS_LOW = 0.40  // Wiese Gering (€/m²)
    const val GRASS_HIGH = 1.50 // Wiese Schwer (€/m²)
    const val WHEAT = 0.45      // Weizen (€/m²)
    const val POTATO = 1.80     // Kartoffeln (€/m²)
    const val RAPE = 0.55       // Raps (€/m²)
    const val BARLEY = 0.40     // Gerste (€/m²)
    const val BEET = 0.90       // Zuckerrüben (€/m²)
    const val DEFAULT = 0.50

    val FIELD_CROPS = listOf("Mais", "Weizen", "Kartoffeln", "Raps", "Gerste", "Zuckerrüben")
    val ALL_CALCULATOR_CROPS = listOf("Mais", "Gras / Wiese", "Weizen", "Kartoffeln", "Raps", "Gerste", "Zuckerrüben")
    val GRASS_SEVERITIES = listOf("Gering", "Mittel", "Schwer")
}

object DamageCalculator {
    private val grassAliases = setOf("gras", "grass", "wiese", "grünland", "gras / wiese")

    fun isGrassCrop(cropType: String): Boolean {
        return cropType.trim().lowercase(Locale.GERMAN) in grassAliases
    }

    fun calculateEstimatedLoss(
        cropType: String,
        areaSqm: Double,
        intensityPercent: Float = 100f,
        grassSeverity: String = "Mittel"
    ): Double {
        if (areaSqm <= 0.0) return 0.0
        val normalized = cropType.trim().lowercase(Locale.GERMAN)

        if (normalized in grassAliases) {
            val rate = when (grassSeverity) {
                "Gering" -> RegionalMarketConstants.GRASS_LOW
                "Mittel" -> RegionalMarketConstants.GRASS
                "Schwer" -> RegionalMarketConstants.GRASS_HIGH
                else -> RegionalMarketConstants.GRASS
            }
            return areaSqm * rate
        }

        val basePrice = when (normalized) {
            "mais", "maize" -> RegionalMarketConstants.MAIZE
            "weizen", "wheat" -> RegionalMarketConstants.WHEAT
            "kartoffeln", "potato", "potatoes" -> RegionalMarketConstants.POTATO
            "raps", "rape", "rapeseed" -> RegionalMarketConstants.RAPE
            "gerste", "barley" -> RegionalMarketConstants.BARLEY
            "rüben", "beet", "zuckerrüben" -> RegionalMarketConstants.BEET
            else -> RegionalMarketConstants.DEFAULT
        }
        val clampedIntensity = intensityPercent.coerceIn(0f, 100f) / 100.0
        return areaSqm * basePrice * clampedIntensity
    }
}
