package dev.alsatianconsulting.tattletale

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.runBlocking
import java.time.Duration
import java.time.Instant
import kotlin.reflect.KClass

/**
 * Health Connect: what an app granted read access to each type sees, for
 * the last 30 days (the default window; older data is a further grant).
 */
object HealthProbe {

    private class Type<T : Record>(val title: String, val cls: KClass<T>, val latest: (T) -> String)

    private val types: List<Type<out Record>> = listOf(
        Type("Steps", StepsRecord::class) { "${it.count} steps, ${stamp(it.endTime.toEpochMilli())}" },
        Type("Distance", DistanceRecord::class) { "%.2f km, %s".format(it.distance.inKilometers, stamp(it.endTime.toEpochMilli())) },
        Type("Floors climbed", FloorsClimbedRecord::class) { "%.0f floors".format(it.floors) },
        Type("Active calories", ActiveCaloriesBurnedRecord::class) { "%.0f kcal".format(it.energy.inKilocalories) },
        Type("Total calories", TotalCaloriesBurnedRecord::class) { "%.0f kcal".format(it.energy.inKilocalories) },
        Type("Exercise", ExerciseSessionRecord::class) { "${it.title ?: "type ${it.exerciseType}"}, ${Duration.between(it.startTime, it.endTime).toMinutes()} min, ${stamp(it.startTime.toEpochMilli())}" },
        Type("Heart rate", HeartRateRecord::class) { r -> r.samples.lastOrNull()?.let { "${it.beatsPerMinute} bpm, ${stamp(it.time.toEpochMilli())}" } ?: "no samples" },
        Type("Resting heart rate", RestingHeartRateRecord::class) { "${it.beatsPerMinute} bpm" },
        Type("Sleep", SleepSessionRecord::class) { "%.1f h, from %s".format(Duration.between(it.startTime, it.endTime).toMinutes() / 60.0, stamp(it.startTime.toEpochMilli())) },
        Type("Weight", WeightRecord::class) { "%.1f kg".format(it.weight.inKilograms) },
        Type("Height", HeightRecord::class) { "%.2f m".format(it.height.inMeters) },
        Type("Body fat", BodyFatRecord::class) { "%.1f %%".format(it.percentage.value) },
        Type("Blood pressure", BloodPressureRecord::class) { "%.0f/%.0f mmHg".format(it.systolic.inMillimetersOfMercury, it.diastolic.inMillimetersOfMercury) },
        Type("Blood glucose", BloodGlucoseRecord::class) { "%.1f mmol/L".format(it.level.inMillimolesPerLiter) },
        Type("Oxygen saturation", OxygenSaturationRecord::class) { "%.0f %%".format(it.percentage.value) },
        Type("Respiratory rate", RespiratoryRateRecord::class) { "%.1f /min".format(it.rate) },
        Type("Body temperature", BodyTemperatureRecord::class) { "%.1f °C".format(it.temperature.inCelsius) },
        Type("Hydration", HydrationRecord::class) { "%.2f L".format(it.volume.inLiters) },
        Type("Nutrition", NutritionRecord::class) { "${it.name ?: "meal"}, ${it.energy?.inKilocalories?.let { e -> "%.0f kcal".format(e) } ?: "—"}" },
        Type("Menstruation flow", MenstruationFlowRecord::class) { "flow ${it.flow}, ${stamp(it.time.toEpochMilli())}" },
    )

    val permissions: Set<String> = types.map { HealthPermission.getReadPermission(it.cls) }.toSet()

    fun available(c: Context) = HealthConnectClient.getSdkStatus(c) == HealthConnectClient.SDK_AVAILABLE

    private fun granted(c: Context): Set<String> =
        if (!available(c)) emptySet() else runCatching { runBlocking { HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions() } }.getOrDefault(emptySet())

    fun allGranted(c: Context) = granted(c).isNotEmpty()

    private val info = Info(
        what = "Health records of this type in Health Connect, as an app with read access gets them.",
        correlates = "Your body and habits, and which apps and devices recorded them (the data's origin).",
        resets = "Settings › Apps › (app) › Permissions › Health Connect, or Health Connect › App permissions.",
        uses = "Fitness and health apps; insurers' and employers' wellness programmes ask for the same access.",
        tracking = Tracking.Personal,
        why = "Health data is among the most sensitive there is.",
    )

    suspend fun report(c: Context): Report {
        if (!available(c)) return Report(emptyList(), "Health Connect is not available on this phone.")
        val client = HealthConnectClient.getOrCreate(c)
        val have = client.permissionController.getGrantedPermissions()
        val since = Instant.now().minus(Duration.ofDays(30))
        val rows = types.map { t ->
            val perm = HealthPermission.getReadPermission(t.cls)
            if (perm !in have) return@map item(t.title, "not allowed for Tattletale", info)
            @Suppress("UNCHECKED_CAST")
            val tt = t as Type<Record>
            runCatching {
                val records = client.readRecords(ReadRecordsRequest(tt.cls, TimeRangeFilter.after(since), pageSize = 1000)).records
                if (records.isEmpty()) "none in 30 days"
                else {
                    val origins = records.map { it.metadata.dataOrigin.packageName }.distinct()
                        .joinToString { p -> runCatching { c.packageManager.getApplicationInfo(p, 0).loadLabel(c.packageManager).toString() }.getOrDefault(p) }
                    "${records.size} records · latest ${tt.latest(records.last())}\nfrom $origins"
                }
            }.fold({ item(t.title, it, info).copy(mono = false) }, { item(t.title, "could not read: ${it.javaClass.simpleName}", info) })
        }
        return Report(listOf(
            Group("The last 30 days, by type", rows),
            Group("With read access, an app can", listOf(
                item("Read each type you allow", "Steps, heart rate, sleep, weight, cycles and more, each a separate switch."),
                item("See who recorded it", "Each record names the app or device that wrote it."),
                item("Go further back, and in the background", "Two more grants: history beyond 30 days, and reading while closed."),
            )),
        ), if (have.isEmpty()) "Tattletale has no Health Connect access. Tap Allow to choose types; nothing leaves the phone." else null)
    }
}
