package com.fitlifeai.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val PREFS = "fitlife_local"

data class ActivitySummary(
    val steps: Long = 0,
    val distanceKm: Double = 0.0,
    val activeKcal: Double = 0.0,
    val totalBurnKcal: Double = 0.0,
    val weightKg: Double? = null,
    val message: String = "Connect Health Connect to read today's records."
)

private const val MEALS_KEY = "meals"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                FitLifeScreen(
                    onOpenHealthConnect = {
                        try {
                            startActivity(Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"))
                        } catch (_: Exception) {
                            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FitLifeScreen(onOpenHealthConnect: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() }

    val requiredPermissions = remember {
        setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(WeightRecord::class)
        )
    }

    val dailyMealsKey = remember { "meals_${LocalDate.now()}" }
    var activity by remember { mutableStateOf(ActivitySummary()) }
    var status by remember { mutableStateOf("Not connected yet") }
    var mealName by remember { mutableStateOf("") }
    var mealCalories by remember { mutableStateOf("") }
    var mealProtein by remember { mutableStateOf("") }
    var mealCarbs by remember { mutableStateOf("") }
    var mealFat by remember { mutableStateOf("") }
    var mealFibre by remember { mutableStateOf("") }
    var meals by remember {
        mutableStateOf(
            context.getSharedPreferences(PREFS, 0).getString(dailyMealsKey, "")
                .orEmpty().lines().filter { it.contains("|") }
        )
    }
    var todayWeight by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        status = if (granted.containsAll(requiredPermissions)) {
            "Health Connect permissions granted"
        } else {
            "Some permissions were not granted. You can change them in Health Connect."
        }
        if (granted.containsAll(requiredPermissions)) {
            scope.launch { activity = readToday(client) }
        }
    }

    fun saveMeals(updated: List<String>) {
        meals = updated
        context.getSharedPreferences(PREFS, 0).edit()
            .putString(MEALS_KEY, updated.joinToString("\n"))
            .apply()
    }

    val intake = meals.sumOf { it.split("|").getOrNull(1)?.toIntOrNull() ?: 0 }
    val proteinTotal = meals.sumOf { it.split("|").getOrNull(2)?.toIntOrNull() ?: 0 }
    val carbsTotal = meals.sumOf { it.split("|").getOrNull(3)?.toIntOrNull() ?: 0 }
    val fatTotal = meals.sumOf { it.split("|").getOrNull(4)?.toIntOrNull() ?: 0 }
    val fibreTotal = meals.sumOf { it.split("|").getOrNull(5)?.toIntOrNull() ?: 0 }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("FitLife AI") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Your recovery-focused weight tracker", style = MaterialTheme.typography.titleMedium)
                Text("Profile: 104 kg → 80 kg  •  174 cm  •  37 years")
                Text("Starting food target: 2,100 kcal/day  •  Protein target: 110 g/day")
                Text("These are provisional estimates; review with your clinician during fracture recovery.")
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Today's activity", style = MaterialTheme.typography.titleLarge)
                        Text("Steps: ${activity.steps}")
                        Text("Distance: ${"%.2f".format(activity.distanceKm)} km")
                        Text("Active calories: ${activity.activeKcal.toInt()} kcal")
                        Text("Total calories burned: ${activity.totalBurnKcal.toInt()} kcal")
                        Text("Latest recorded weight: ${activity.weightKg?.let { "%.1f kg".format(it) } ?: "Not available"}")
                        Text(activity.message, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = {
                                if (client == null) {
                                    status = "Health Connect is unavailable. Install or update it, then retry."
                                } else {
                                    scope.launch {
                                        try {
                                            val granted = client.permissionController.getGrantedPermissions()
                                            if (granted.containsAll(requiredPermissions)) {
                                                status = "Reading today's records…"
                                                activity = readToday(client)
                                            } else {
                                                permissionLauncher.launch(requiredPermissions)
                                            }
                                        } catch (e: Exception) {
                                            status = "Health Connect error: ${e.message ?: "unknown error"}"
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Connect / Refresh Health Connect") }
                        OutlinedButton(onClick = onOpenHealthConnect, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Health Connect settings")
                        }
                        Text(status, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Food diary", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = mealName, onValueChange = { mealName = it },
                            label = { Text("Food / meal description") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = mealCalories, onValueChange = { mealCalories = it.filter(Char::isDigit) },
                            label = { Text("Calories (kcal)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(value = mealProtein, onValueChange = { mealProtein = it.filter(Char::isDigit) }, label = { Text("Protein (g)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mealCarbs, onValueChange = { mealCarbs = it.filter(Char::isDigit) }, label = { Text("Carbohydrates (g)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mealFat, onValueChange = { mealFat = it.filter(Char::isDigit) }, label = { Text("Fat (g)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mealFibre, onValueChange = { mealFibre = it.filter(Char::isDigit) }, label = { Text("Fibre (g)") }, modifier = Modifier.fillMaxWidth())
        Button(
                            onClick = {
                                val kcal = mealCalories.toIntOrNull()
                                if (mealName.isNotBlank() && kcal != null && kcal > 0) {
                                    saveMeals(meals + "${mealName.trim()}|$kcal|${mealProtein.toIntOrNull() ?: 0}|${mealCarbs.toIntOrNull() ?: 0}|${mealFat.toIntOrNull() ?: 0}|${mealFibre.toIntOrNull() ?: 0}")
                                    mealName = ""
                                    mealCalories = ""
                    mealProtein = ""
                    mealCarbs = ""
                    mealFat = ""
                    mealFibre = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Add food entry") }
                        Text("Today's food intake: $intake / 2,100 kcal")
                        LinearProgressIndicator(
                            progress = { (intake / 2100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            items(meals) { item ->
                val name = item.substringBefore("|")
                val kcal = item.substringAfter("|").toIntOrNull() ?: 0
                ListItem(
                    headlineContent = { Text(name) },
                    supportingContent = { Text("$kcal kcal") },
                    trailingContent = {
                        TextButton(onClick = { saveMeals(meals - item) }) { Text("Remove") }
                    }
                )
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Daily report", style = MaterialTheme.typography.titleLarge)
                        Text("Food intake: $intake kcal")
            Text("Protein: $proteinTotal / 110 g")
            Text("Carbohydrates: $carbsTotal g")
            Text("Fat: $fatTotal g")
            Text("Fibre: $fibreTotal g")
                        Text("Total energy expenditure: ${activity.totalBurnKcal.toInt()} kcal")
                        Text("Estimated balance: ${
                            if (activity.totalBurnKcal > 0) {
                                val balance = intake - activity.totalBurnKcal.toInt()
                                if (balance >= 0) "+$balance kcal" else "$balance kcal"
                            } else "Unavailable – connect Health Connect"
                        }")
                        Text("Do not subtract active calories again: total calories burned already includes your full-day expenditure.")
                        Text("Protein goal: 110 g/day (log protein separately in a future version).")
                    }
                }
            }
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Shoulder recovery reminder", style = MaterialTheme.typography.titleMedium)
                        Text("Right humerus ORIF; mild pain reported. Walk only within your surgeon's clearance. Do not start resistance training or shoulder exercises unless your orthopaedic team approves.")
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = todayWeight, onValueChange = { todayWeight = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Weight today (kg) – manual note") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Weight entry is a local note in this starter build; Health Connect weight import is shown above when available.")
            }
            item {
                Text("Privacy: this starter stores meal entries on this phone. Health records are read from Health Connect only after you grant permission. No data is sent to a server.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private suspend fun readToday(client: HealthConnectClient?): ActivitySummary {
    if (client == null) return ActivitySummary(message = "Health Connect is unavailable on this device.")
    return try {
        val end = Instant.now()
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val result = client.aggregate(
            AggregateRequest(
                metrics = setOf(
                    StepsRecord.COUNT_TOTAL,
                    DistanceRecord.DISTANCE_TOTAL,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                    TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    WeightRecord.WEIGHT_AVG
                ),
                timeRangeFilter = TimeRangeFilter.between(start, end)
            )
        )
        ActivitySummary(
            steps = result[StepsRecord.COUNT_TOTAL] ?: 0L,
            distanceKm = (result[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0) / 1000.0,
            activeKcal = result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0,
            totalBurnKcal = result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0,
            weightKg = result[WeightRecord.WEIGHT_AVG]?.inKilograms,
            message = "Data read from Health Connect for today. Missing records may mean the source app has not synced."
        )
    } catch (e: Exception) {
        ActivitySummary(message = "Could not read records: ${e.message ?: "check permissions and sync"}")
    }
}
