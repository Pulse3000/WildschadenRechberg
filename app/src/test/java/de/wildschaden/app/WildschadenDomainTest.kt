package de.wildschaden.app

import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.data.local.FollowUp
import de.wildschaden.app.data.local.FollowUpCodec
import de.wildschaden.app.data.remote.GeminiClient
import de.wildschaden.app.data.remote.WeatherService
import de.wildschaden.app.data.remote.WildlifeDamageAnalyzer
import de.wildschaden.app.domain.CsvExporter
import de.wildschaden.app.domain.DamageCalculator
import de.wildschaden.app.domain.PerimeterGeometry
import de.wildschaden.app.notification.DamageNotificationService
import de.wildschaden.app.ui.viewmodel.HubertusExpertKnowledge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WildschadenDomainTest {

    @Test
    fun `damage calculator applies Kammer BW rates for maize and grass severities`() {
        // 200 m² Mais bei 50 % Ausfall => 200 * 0.65 * 0.5 = 65.00 €
        val maizeLoss = DamageCalculator.calculateEstimatedLoss(
            cropType = "Mais",
            areaSqm = 200.0,
            intensityPercent = 50f
        )
        assertEquals(65.0, maizeLoss, 0.001)

        // 100 m² Wiese Schwer => 100 * 1.50 = 150.00 €
        val grassSevere = DamageCalculator.calculateEstimatedLoss(
            cropType = "Gras / Wiese",
            areaSqm = 100.0,
            grassSeverity = "Schwer"
        )
        assertEquals(150.0, grassSevere, 0.001)

        // 100 m² Kartoffeln bei 100 % Ausfall => 180.00 €
        val potatoFull = DamageCalculator.calculateEstimatedLoss(
            cropType = "Kartoffeln",
            areaSqm = 100.0,
            intensityPercent = 100f
        )
        assertEquals(180.0, potatoFull, 0.001)
    }

    @Test
    fun `perimeter geometry computes polygon area perimeter and radius for Rechberg demo walk`() {
        val demoPolygon = PerimeterGeometry.buildRechbergDemoPolygon(48.7981, 9.7231)
        assertEquals(8, demoPolygon.size)

        val result = PerimeterGeometry.calculateFromCoordinates(demoPolygon)
        assertTrue("Expected ~400-520 m², got ${result.areaM2}", result.areaM2 in 380.0..540.0)
        assertTrue(result.perimeterM > 60.0)
        assertTrue(result.radiusM > 10.0)
        assertTrue(result.maxRadiusM >= result.radiusM)
        assertEquals(8, result.waypointsCount)

        val incomplete = PerimeterGeometry.calculateFromCoordinates(demoPolygon.take(2))
        assertEquals(0.0, incomplete.areaM2, 0.001)
        assertTrue(incomplete.perimeterM > 0.0)
    }

    @Test
    fun `wildlife damage analyzer parses clean json markdown json and heuristic fallback`() {
        val validJson = """
            ```json
            {
              "animal": "Rehwild",
              "damageType": "Forstschaden (Verbiss / Schäle)",
              "severity": "schwer",
              "confidence": "Hoch",
              "explanation": "Deutlicher Knospenverbiss an Jungbuchen."
            }
            ```
        """.trimIndent()

        val parsed = WildlifeDamageAnalyzer.parseAiJson(validJson)
        assertEquals("Rehwild", parsed.animal)
        assertEquals("Forstschaden (Verbiss / Schäle)", parsed.damageType)
        assertEquals("Schwer", parsed.severity)
        assertEquals("Hoch", parsed.confidence)
        assertTrue(parsed.isFromCloudAi)

        val nonJsonText = "Sichtbarer Dachs Schaden mit geringem Umfang auf der Wiese"
        val heuristic = WildlifeDamageAnalyzer.parseAiJson(nonJsonText)
        assertEquals("Dachs", heuristic.animal)
        assertEquals("Gering", heuristic.severity)

        val offline = WildlifeDamageAnalyzer.fallbackOfflineAnalysis("Offline")
        assertFalse(offline.isFromCloudAi)
        assertEquals("Schwarzwild (Wildschwein)", offline.animal)
    }

    @Test
    fun `hubertus offline expert provides accurate German hunting law and track guidance`() {
        val deadline = HubertusExpertKnowledge.generateOfflineExpertAnswer("Welche Meldefrist gilt?")
        assertTrue(deadline.contains("7-Tage-Frist"))
        assertTrue(deadline.contains("§ 29 BJagdG"))

        val badger = HubertusExpertKnowledge.generateOfflineExpertAnswer("Schwarzwild vs Dachs unterscheiden")
        assertTrue(badger.contains("Afterklauen"))
        assertTrue(badger.contains("Dachs"))

        val seasons = HubertusExpertKnowledge.generateOfflineExpertAnswer("Jagdzeiten und Schonzeit BW")
        assertTrue(seasons.contains("Baden-Württemberg"))
    }

    @Test
    fun `follow-up codec serializes and parses descending timeline safely`() {
        val items = listOf(
            FollowUp(timestamp = 1_000L, note = "Erste Begehung", status = "Neu"),
            FollowUp(timestamp = 5_000L, note = "Elektrozaun geprüft", status = "In Bearbeitung")
        )
        val encoded = FollowUpCodec.serialize(items)
        val decoded = FollowUpCodec.parse(encoded)

        assertEquals(2, decoded.size)
        assertEquals(5_000L, decoded.first().timestamp)
        assertEquals("Elektrozaun geprüft", decoded.first().note)
        assertTrue(FollowUpCodec.parse(null).isEmpty())
        assertTrue(FollowUpCodec.parse("ungueltig").isEmpty())
    }

    @Test
    fun `hunter routing assigns forest, field, boar and fallback hunters`() {
        val forester = DamageNotificationService.assignHunterForLocation("Hochwald Nord", "Rehwild", "jagd-rechberg.de")
        assertTrue(forester.name.contains("Heiko Schmitt"))
        assertEquals("heiko.schmitt@jagd-rechberg.de", forester.email)

        val fieldHunter = DamageNotificationService.assignHunterForLocation("Maisacker Flur 12", "Dachs", "jagd-rechberg.de")
        assertTrue(fieldHunter.name.contains("Karl Hinterseer"))

        val boarSpecialist = DamageNotificationService.assignHunterForLocation("Talwiese", "Schwarzwild", "jagdrevier.de")
        assertTrue(boarSpecialist.name.contains("Martin Lanz"))
        assertEquals("martin.lanz@jagdrevier.de", boarSpecialist.email)

        val chiefHunter = DamageNotificationService.assignHunterForLocation("Talwiese", "Rehwild", "jagdrevier.de")
        assertTrue(chiefHunter.name.contains("Sebastian Müller"))
    }

    @Test
    fun `csv exporter escapes quotes and newlines cleanly`() {
        val sample = DamageReport(
            id = 7,
            timestamp = 1_750_000_000_000L,
            type = "Wiesenschaden",
            animal = "Schwarzwild",
            location = "Flur \"Steinkreuz\"",
            notes = "Tiefe Wühlstellen\nam Bachlauf",
            area = 120.0,
            cropType = "Wiese",
            estimatedDamage = 102.0,
            latitude = 48.80012,
            longitude = 9.70034
        )
        val csv = CsvExporter.buildCsv(listOf(sample))
        val lines = csv.trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("ID,Art,Tier,Ort,Datum,Status"))
        assertTrue(lines[1].contains("\"Flur \"\"Steinkreuz\"\"\""))
        assertTrue(lines[1].contains("\"Tiefe Wühlstellen am Bachlauf\""))
    }

    @Test
    fun `placeholder api keys are detected and weather codes mapped`() {
        assertFalse(GeminiClient.isApiKeyConfigured(""))
        assertFalse(GeminiClient.isApiKeyConfigured("YOUR_GEMINI_API_KEY"))
        assertFalse(GeminiClient.isApiKeyConfigured("MY_GEMINI_API_KEY"))
        assertTrue(GeminiClient.isApiKeyConfigured("configured-non-placeholder-token-123"))

        assertEquals("Sonnig / Klar", WeatherService.mapWmoWeatherCode(0))
        assertEquals("Gewitter", WeatherService.mapWmoWeatherCode(95))
    }

    @Test
    fun `gpx exporter generates valid GPX 1_1 polygon track and waypoints`() {
        val points = listOf(48.7981 to 9.7231, 48.7983 to 9.7233, 48.7980 to 9.7235)
        val gpx = de.wildschaden.app.domain.GpxExporter.buildGpx(
            points = points,
            areaM2 = 480.5,
            perimeterM = 85.2,
            radiusM = 12.4
        )
        assertTrue(gpx.contains("<gpx version=\"1.1\""))
        assertTrue(gpx.contains("<wpt lat=\"48.798100\" lon=\"9.723100\">"))
        assertTrue(gpx.contains("<trkseg>"))
        assertTrue(gpx.contains("Eckpunkt 3"))
    }

    @Test
    fun `deadline helper computes § 29 BJagdG 7-day countdown accurately`() {
        val now = 1_750_000_000_000L
        val twoDaysAgo = now - 2L * 86_400_000L
        val statusOk = de.wildschaden.app.domain.DeadlineHelper.calculateBJagdGDeadline(twoDaysAgo, now)
        assertEquals(5L, statusOk.daysRemaining)
        assertFalse(statusOk.isUrgent)
        assertFalse(statusOk.isExpired)

        val nineDaysAgo = now - 9L * 86_400_000L
        val statusExpired = de.wildschaden.app.domain.DeadlineHelper.calculateBJagdGDeadline(nineDaysAgo, now)
        assertTrue(statusExpired.isUrgent)
        assertTrue(statusExpired.isExpired)
    }

    @Test
    fun `backup exporter serializes reports sightings and harvests to json`() {
        val json = de.wildschaden.app.domain.BackupExporter.buildBackupJson(
            reports = listOf(DamageReport(id = 1, type = "Wiesenumbruch", animal = "Schwarzwild", location = "Rechberg", notes = "Test")),
            sightings = emptyList(),
            harvests = emptyList()
        )
        assertTrue(json.contains("\"revier\": \"Rechberg\""))
        assertTrue(json.contains("\"Wiesenumbruch\""))
    }

    @Test
    fun `date formats utility formats deterministically without errors`() {
        val ts = 1_750_000_000_000L // 2025-06-15T15:06:40Z
        val iso = de.wildschaden.app.domain.DateFormats.formatIsoUtc(ts)
        assertEquals("2025-06-15T15:06:40Z", iso)

        val dateDe = de.wildschaden.app.domain.DateFormats.formatDateDe(ts)
        assertTrue(dateDe.matches(Regex("\\d{2}\\.\\d{2}\\.\\d{4}")))

        val dateTimeDe = de.wildschaden.app.domain.DateFormats.formatDateTimeDe(ts)
        assertTrue(dateTimeDe.matches(Regex("\\d{2}\\.\\d{2}\\.\\d{4} \\d{2}:\\d{2}")))

        val timeDe = de.wildschaden.app.domain.DateFormats.formatTimeHmsDe(ts)
        assertTrue(timeDe.matches(Regex("\\d{2}:\\d{2}:\\d{2}")))

        val stamp = de.wildschaden.app.domain.DateFormats.formatFileStamp(ts)
        assertTrue(stamp.matches(Regex("\\d{8}_\\d{6}")))
    }
}
