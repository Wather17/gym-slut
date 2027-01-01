package com.gymslut.app.core.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SamsungHealthCsvParserTest {

    private val bom = "\uFEFF"

    @Test
    fun parseZip_handlesAllRealQuirksAndIgnoresJsonsAndFiles() {
        val waterCsv = bom + """
            com.samsung.health.water_intake,7014003,1
            start_time,update_time,create_time,amount,unit_amount,comment,custom,time_offset,deviceuuid,pkg_name,datauuid,client_data_id,client_data_ver
            2026-12-20 02:30:00.000,2026-12-20 02:30:00.000,2026-12-20 02:30:00.000,400.0,400.0,,,UTC-0500,dev,pkg,uuid-w1,cid,1,
            2026-12-20 02:30:00.000,2026-12-20 02:30:00.000,2026-12-20 02:30:00.000,500.0,500.0,,,UTC-0500,dev,pkg,uuid-w2,cid,1,
            2026-12-20 15:00:00.000,2026-12-20 15:00:00.000,2026-12-20 15:00:00.000,99999.0,99999.0,,,UTC-0500,dev,pkg,uuid-invalid,cid,1,
        """.trimIndent()

        val sleepCsv = bom + """
            com.samsung.shealth.sleep,7014003,1
            com.samsung.health.sleep.start_time,com.samsung.health.sleep.end_time,com.samsung.health.sleep.time_offset,com.samsung.health.sleep.datauuid,sleep_duration
            2026-12-20 04:00:00.000,2026-12-20 11:00:00.000,UTC-0500,sleep-1,420,
        """.trimIndent()

        val sleepStageCsv = bom + """
            com.samsung.shealth.sleep_stage,7014003,1
            sleep_id,start_time,end_time,time_offset,stage
            sleep-1,2026-12-20 04:00:00.000,2026-12-20 04:30:00.000,UTC-0500,40001,
            sleep-1,2026-12-20 04:30:00.000,2026-12-20 08:00:00.000,UTC-0500,40002,
            sleep-1,2026-12-20 08:00:00.000,2026-12-20 09:30:00.000,UTC-0500,40003,
            sleep-1,2026-12-20 09:30:00.000,2026-12-20 11:00:00.000,UTC-0500,40004,
            sleep-1,2026-12-20 10:50:00.000,2026-12-20 10:55:00.000,UTC-0500,99999,
        """.trimIndent()

        val stepsCsv = bom + """
            com.samsung.shealth.step_daily_trend,7014003,1
            day_time,count,source_type,update_time
            2026-12-19 00:00:00.000,4200,0,2026-12-19 10:00:00.000,
            2026-12-19 00:00:00.000,6100,25,2026-12-19 10:00:00.000,
            2026-12-19 00:00:00.000,8450,-2,2026-12-19 12:00:00.000,
            2026-12-19 00:00:00.000,8200,-2,2026-12-19 09:00:00.000,
        """.trimIndent()

        val zipBytes = buildZip(
            "samsunghealth_demo/com.samsung.health.water_intake.20261222.csv" to waterCsv,
            "samsunghealth_demo/com.samsung.shealth.sleep.20261222.csv" to sleepCsv,
            "samsunghealth_demo/com.samsung.shealth.sleep_stage.20261222.csv" to sleepStageCsv,
            "samsunghealth_demo/com.samsung.shealth.step_daily_trend.20261222.csv" to stepsCsv,
            "jsons/com.samsung.shealth.sleep/ignored.json" to "{not parsed}",
            "files/avatar.jpg" to "binary-ignored"
        )

        val parsed = SamsungHealthCsvParser.parseZip(ByteArrayInputStream(zipBytes), ZoneOffset.UTC)
        assertEquals(4, parsed.recognizedFilesCount)
        assertEquals(1, parsed.skippedRows) // amount 99999

        // 2026-12-20 02:30 UTC em UTC-05:00 -> 2026-12-19 21:30 local
        assertEquals(2, parsed.hydrationEntries.size)
        val dec19 = LocalDate.of(2026, 12, 19).toEpochDay()
        assertTrue(parsed.hydrationEntries.all { it.dateEpochDay == dec19 })
        assertEquals(setOf("uuid-w1", "uuid-w2"), parsed.hydrationEntries.map { it.externalId }.toSet())
        assertEquals(900, parsed.hydrationEntries.sumOf { it.volumeMl })

        // Sono: 2026-12-20 11:00 UTC em UTC-05:00 -> 2026-12-20 06:00 local
        val dec20 = LocalDate.of(2026, 12, 20).toEpochDay()
        val sleep = parsed.sleepDays.getValue(dec20)
        assertEquals(390, sleep.sleepDurationMinutes) // 7h - 30min AWAKE
        assertEquals(30, sleep.sleepAwakeMinutes)
        assertEquals(210, sleep.sleepLightMinutes)
        assertEquals(90, sleep.sleepDeepMinutes)
        assertEquals(90, sleep.sleepRemMinutes)

        // Passos: filtra estritamente source_type == -2 e mantém update_time mais recente
        assertEquals(8450, parsed.stepsByDay[dec19])
        assertEquals(1, parsed.stepsDaysCount)
    }

    @Test
    fun securityChecks_rejectZipSlipAndMissingRequiredColumns() {
        val traversalZip = buildZip("../evil.csv" to "a,b\n1,2")
        assertTrue(
            runCatching { SamsungHealthCsvParser.parseZip(ByteArrayInputStream(traversalZip)) }
                .exceptionOrNull() is SamsungHealthParseException
        )

        val missingCol = bom + "com.samsung.health.water_intake,7014003,1\nstart_time,amount\n2026-12-20 00:00:00.000,250"
        assertTrue(
            runCatching {
                SamsungHealthCsvParser.parseNamedCsvStreams(
                    sequenceOf("com.samsung.health.water_intake.csv" to ByteArrayInputStream(missingCol.toByteArray()))
                )
            }.exceptionOrNull() is SamsungHealthParseException
        )

        assertFalse(SamsungHealthCsvParser.shouldReadCsvEntry("jsons/foo.csv"))
        assertFalse(SamsungHealthCsvParser.shouldReadCsvEntry("files/com.samsung.health.water_intake.csv"))
        assertTrue(SamsungHealthCsvParser.shouldReadCsvEntry("export/com.samsung.health.water_intake.2026.csv"))
        assertEquals(HealthSleepStageType.AWAKE, SamsungHealthCsvParser.mapSamsungSleepStage("40001"))
        assertEquals(HealthSleepStageType.LIGHT, SamsungHealthCsvParser.mapSamsungSleepStage("40002"))
        assertEquals(HealthSleepStageType.DEEP, SamsungHealthCsvParser.mapSamsungSleepStage("40003"))
        assertEquals(HealthSleepStageType.REM, SamsungHealthCsvParser.mapSamsungSleepStage("40004"))
        assertEquals(HealthSleepStageType.UNKNOWN, SamsungHealthCsvParser.mapSamsungSleepStage("40099"))
    }

    @Test
    fun parseExtras_deduplicatesCaloriesMergesActivityAggregatesHeartRateAndExtractsSleepQuality() {
        val sleepCsv = bom + """
            com.samsung.shealth.sleep,7014003,1
            com.samsung.health.sleep.start_time,com.samsung.health.sleep.end_time,com.samsung.health.sleep.time_offset,com.samsung.health.sleep.datauuid,sleep_score,efficiency
            2026-12-20 04:00:00.000,2026-12-20 11:00:00.000,UTC-0500,sleep-main,85,92.5,
            2026-12-20 17:00:00.000,2026-12-20 17:45:00.000,UTC-0500,sleep-nap,40,60.0,
        """.trimIndent()

        val caloriesCsv = bom + """
            com.samsung.shealth.calories_burned.details,7014003,1
            com.samsung.shealth.calories_burned.day_time,com.samsung.shealth.calories_burned.update_time,com.samsung.shealth.calories_burned.active_calorie,com.samsung.shealth.calories_burned.rest_calorie,com.samsung.shealth.calories_burned.total_exercise_calories,com.samsung.shealth.calories_burned.active_time
            2026-12-19 00:00:00.000,2026-12-19 10:00:00.000,400.0,1600.0,150.0,1800000,
            2026-12-19 00:00:00.000,2026-12-19 22:00:00.000,620.0,1650.0,280.0,3600000,
        """.trimIndent()

        val activityCsv = bom + """
            com.samsung.shealth.activity.day_summary,7014003,1
            day_time,update_time,calorie,active_time,exercise_time,dynamic_active_time,floor_count
            2026-12-19 00:00:00.000,2026-12-19 22:00:00.000,599.0,3500000,2700000,2400000,7.8,
            2026-12-18 00:00:00.000,2026-12-18 22:00:00.000,450.0,1800000,1200000,900000,3.2,
        """.trimIndent()

        val hrCsv = bom + """
            com.samsung.shealth.tracker.heart_rate,7014003,1
            com.samsung.health.heart_rate.start_time,com.samsung.health.heart_rate.time_offset,com.samsung.health.heart_rate.heart_rate
            2026-12-20 02:00:00.000,UTC-0500,50.0,
            2026-12-20 03:00:00.000,UTC-0500,70.0,
            2026-12-20 04:00:00.000,UTC-0500,10.0,
            2026-12-20 04:30:00.000,UTC-0500,300.0,
        """.trimIndent()

        val parsed = SamsungHealthCsvParser.parseNamedCsvStreams(
            sequenceOf(
                "com.samsung.shealth.sleep.2026.csv" to ByteArrayInputStream(sleepCsv.toByteArray()),
                "com.samsung.shealth.calories_burned.details.2026.csv" to ByteArrayInputStream(caloriesCsv.toByteArray()),
                "com.samsung.shealth.activity.day_summary.2026.csv" to ByteArrayInputStream(activityCsv.toByteArray()),
                "com.samsung.shealth.tracker.heart_rate.2026.csv" to ByteArrayInputStream(hrCsv.toByteArray())
            ),
            ZoneOffset.UTC
        )

        val dec18 = LocalDate.of(2026, 12, 18).toEpochDay()
        val dec19 = LocalDate.of(2026, 12, 19).toEpochDay()
        val dec20 = LocalDate.of(2026, 12, 20).toEpochDay()

        // Noite principal (7h) prevalece sobre soneca (45min)
        assertEquals(85, parsed.sleepQualityByDay[dec20]?.sleepScore)
        assertEquals(92.5, parsed.sleepQualityByDay[dec20]?.sleepEfficiencyPercent!!, 0.001)

        // Calorias deduplicadas por update_time; dec19 prioriza active_calorie (620), dec18 usa fallback calorie (450)
        val act19 = parsed.activityByDay.getValue(dec19)
        assertEquals(620.0, act19.activeCaloriesKcal!!, 0.001)
        assertEquals(1650.0, act19.restCaloriesKcal!!, 0.001)
        assertEquals(60, act19.activeTimeMinutes)
        assertEquals(45, act19.exerciseTimeMinutes)
        assertEquals(40, act19.dynamicActiveTimeMinutes)
        assertEquals(8, act19.floorsClimbed)
        assertEquals(450.0, parsed.activityByDay.getValue(dec18).activeCaloriesKcal!!, 0.001)

        // FC agregada no dia civil local (dec19 devido UTC-0500), descartando 10 e 300 bpm
        val hr19 = parsed.heartRateByDay.getValue(dec19)
        assertEquals(50, hr19.minHeartRateBpm)
        assertEquals(60, hr19.avgHeartRateBpm)
        assertEquals(2, hr19.sampleCount)
        assertEquals(2, parsed.skippedRows)
    }

    private fun buildZip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun parsesMultiOffsetSleepOnSameDayAndSkipsNaNInfinityCells() {
        val sleepCsv = """
            com.samsung.shealth.sleep,7014003,1
            com.samsung.health.sleep.start_time,com.samsung.health.sleep.end_time,com.samsung.health.sleep.time_offset,com.samsung.health.sleep.datauuid,sleep_score
            2026-12-20 03:00:00.000,2026-12-20 09:00:00.000,UTC-0300,s-main,NaN
            2026-12-20 18:00:00.000,2026-12-20 19:00:00.000,UTC-0500,s-nap,Infinity
        """.trimIndent()
        val waterCsv = """
            com.samsung.shealth.tracker.water_intake,7014003,1
            com.samsung.health.water_intake.start_time,com.samsung.health.water_intake.time_offset,com.samsung.health.water_intake.amount,com.samsung.health.water_intake.datauuid
            2026-12-20 12:00:00.000,UTC-0300,NaN,w-nan
            2026-12-20 13:00:00.000,UTC-0300,Infinity,w-inf
            2026-12-20 14:00:00.000,UTC-0300,300.0,w-ok
        """.trimIndent()
        val hrCsv = """
            com.samsung.shealth.tracker.heart_rate,7014003,1
            com.samsung.health.heart_rate.start_time,com.samsung.health.heart_rate.time_offset,com.samsung.health.heart_rate.heart_rate
            2026-12-20 12:00:00.000,UTC-0300,NaN
            2026-12-20 13:00:00.000,UTC-0300,64.0
        """.trimIndent()

        val parsed = SamsungHealthCsvParser.parseNamedCsvStreams(
            sequenceOf(
                "com.samsung.shealth.sleep.2026.csv" to ByteArrayInputStream(sleepCsv.toByteArray()),
                "com.samsung.shealth.water_intake.2026.csv" to ByteArrayInputStream(waterCsv.toByteArray()),
                "com.samsung.shealth.tracker.heart_rate.2026.csv" to ByteArrayInputStream(hrCsv.toByteArray())
            ),
            ZoneOffset.UTC
        )

        val dec20 = LocalDate.of(2026, 12, 20).toEpochDay()
        assertEquals(420, parsed.sleepDays.getValue(dec20).sleepDurationMinutes)
        assertEquals(1, parsed.hydrationEntries.size)
        assertEquals(300, parsed.hydrationEntries.single().volumeMl)
        assertEquals(64, parsed.heartRateByDay.getValue(dec20).avgHeartRateBpm)
    }
}
