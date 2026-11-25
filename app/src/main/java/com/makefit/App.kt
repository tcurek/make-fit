@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.makefit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable fun MakeFitApp(vm: FitViewModel = viewModel(), reminderDestination: String? = null, onReminderOpened: () -> Unit = {}) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF80D5C6), onPrimary = Color(0xFF00382F), primaryContainer = Color(0xFF164E44), onPrimaryContainer = Color(0xFFB8F2E4),
        secondary = Color(0xFFA8C8F0), secondaryContainer = Color(0xFF253F5B), onSecondaryContainer = Color(0xFFD2E4FF),
        tertiary = Color(0xFFE5C18D), onTertiary = Color(0xFF422D08),
        background = Color(0xFF101816), surface = Color(0xFF101816), onBackground = Color(0xFFE0EAE5), onSurface = Color(0xFFE0EAE5),
        surfaceVariant = Color(0xFF30413B), onSurfaceVariant = Color(0xFFB9CBC2), outline = Color(0xFF84988D), outlineVariant = Color(0xFF3C5046),
        surfaceContainerLow = Color(0xFF19231E), surfaceContainer = Color(0xFF202D26), surfaceContainerHigh = Color(0xFF28382F), surfaceContainerHighest = Color(0xFF304139)
    ) else lightColorScheme(
        primary = Color(0xFF006B60), onPrimary = Color.White, primaryContainer = Color(0xFFD0EDE3), onPrimaryContainer = Color(0xFF154D40),
        secondary = Color(0xFF405F80), secondaryContainer = Color(0xFFE2ECF8), onSecondaryContainer = Color(0xFF233F5D),
        tertiary = Color(0xFF805610), onTertiary = Color.White,
        background = Color(0xFFF7F9F5), surface = Color(0xFFF7F9F5), onBackground = Color(0xFF192C24), onSurface = Color(0xFF192C24),
        surfaceVariant = Color(0xFFE6EEE7), onSurfaceVariant = Color(0xFF4B6054), outline = Color(0xFF708579), outlineVariant = Color(0xFFD1DDD3),
        surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEEF3ED), surfaceContainerHigh = Color(0xFFE7EFE7), surfaceContainerHighest = Color(0xFFE0EAE1)
    )
    MaterialTheme(colorScheme = colors, typography = Typography(
        headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    ), shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp))) {
        val state by vm.state.collectAsStateWithLifecycle()
        val data = state
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val current = entry?.destination?.route ?: "Day"
        LaunchedEffect(reminderDestination, data != null) {
            if (data != null && reminderDestination in listOf("Profile", "Meals")) {
                nav.navigate(requireNotNull(reminderDestination)) { launchSingleTop = true }
                onReminderOpened()
            }
        }
        var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        val date = LocalDate.parse(dateText)
        var weightEditor by rememberSaveable { mutableStateOf(false) }
        var pendingRestore by remember { mutableStateOf<Backup?>(null) }
        var restoring by remember { mutableStateOf(false) }
        var restoreError by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        val snackbar = remember { SnackbarHostState() }
        val notify: (suspend () -> Unit) -> Unit = { action ->
            scope.launch {
                try { action() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { snackbar.showSnackbar(e.message ?: "Could not save. Try again.") }
            }
        }
        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) notify { vm.export(uri); snackbar.showSnackbar("Backup exported. Keep this file safe.") }
        }
        var csvData by rememberSaveable { mutableStateOf(CsvData.Weight) }
        var csvRange by rememberSaveable { mutableStateOf(CsvRange.ThirtyDays) }
        var csvEnd by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) {
                val request = CsvExportRequest(csvData, csvRange, LocalDate.parse(csvEnd))
                notify { vm.exportCsv(uri, request); snackbar.showSnackbar("${request.data.label} CSV exported.") }
            }
        }
        val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) notify { pendingRestore = vm.readBackup(uri); restoreError = null }
        }
        fun navigate(route: String) { nav.navigate(route) { popUpTo(nav.graph.startDestinationId) { saveState = true }; launchSingleTop = true; restoreState = true } }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    val tabs = listOf("Day" to Icons.Outlined.Today, "Meals" to Icons.Outlined.Restaurant, "Dashboard" to Icons.Outlined.Dashboard, "Workouts" to Icons.Outlined.FitnessCenter, "Profile" to Icons.Outlined.Person)
                    tabs.forEach { (name, icon) -> NavigationBarItem(selected = current == name || (name == "Day" && current == "NutritionBreakdown") || (name == "Meals" && current == "FoodLibrary") || (name == "Workouts" && current == "ExerciseLibrary"), onClick = { navigate(name) }, icon = { Icon(icon, contentDescription = null) }, label = { Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }) }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                if (current !in listOf("Profile", "FoodLibrary", "ExerciseLibrary")) {
                    DateNavigation(date = date, onSelect = { dateText = it.toString() })
                }
                if (data == null) Box(Modifier.padding(24.dp)) { CircularProgressIndicator() }
                else NavHost(navController = nav, startDestination = "Day", modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth()) {
                    composable("Day") { ScreenColumn { DayScreen(data, date, { navigate("Meals") }, { navigate("Workouts") }, { weightEditor = true }, onNutrition = { nav.navigate("NutritionBreakdown") { launchSingleTop = true } }) } }
                    composable("NutritionBreakdown") { ScreenColumn { NutritionBreakdownScreen(data, date, back = { nav.popBackStack() }) } }
                    composable("Dashboard") { ScreenColumn { DashboardScreen(data, date) } }
                    composable("Meals") { ScreenColumn {
                        MealsScreen(data, date, vm.repository, notify, { meal ->
                            notify {
                                vm.repository.dao.deleteEntry(meal.id)
                                val result = snackbar.showSnackbar("Removed ${meal.foodName}", actionLabel = "Undo", duration = SnackbarDuration.Long)
                                if (result == SnackbarResult.ActionPerformed) vm.repository.saveEntry(meal)
                            }
                        }, openLibrary = { nav.navigate("FoodLibrary") { launchSingleTop = true } })
                    } }
                    composable("FoodLibrary") { FoodLibraryScreen(data, date, vm.repository, back = { nav.popBackStack() }) }
                    composable("Workouts") { ScreenColumn {
                        WorkoutsScreen(data, date, vm.repository, notify, openLibrary = { nav.navigate("ExerciseLibrary") { launchSingleTop = true } })
                    } }
                    composable("ExerciseLibrary") { ExerciseLibraryScreen(data, vm.repository, back = { nav.popBackStack() }) }
                    composable("Profile") { ScreenColumn {
                        ProfileScreen(data, date, vm.repository, { weightEditor = true }, { export.launch("make-fit-${LocalDate.now()}.json") }, { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, notify, onDateSelect = { dateText = it.toString() }, exportCsv = { request ->
                            csvData = request.data
                            csvRange = request.range
                            csvEnd = request.end.toString()
                            exportCsv.launch(request.filename)
                        })
                    } }
                }
            }
        }
        if (weightEditor && data != null) WeightEditor(data.weights.find { it.date == dateText }, date, { weightEditor = false }, { weight, unit -> vm.repository.saveWeight(weight, unit) }, preferredUnit = data.profile.weightUnit)
        pendingRestore?.let { backup ->
            AlertDialog(onDismissRequest = { if (!restoring) pendingRestore = null }, title = { Text("Replace all current data?") }, text = {
                Column { Text("Validated backup: ${backup.summary()}"); Text("This cannot be undone. Export your current data first."); restoreError?.let { Text(it, color = MaterialTheme.colorScheme.error) } }
            }, confirmButton = { TextButton(enabled = !restoring, onClick = {
                restoring = true
                scope.launch {
                    try { vm.repository.restore(backup); pendingRestore = null; snackbar.showSnackbar("Backup restored.") }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { restoreError = e.message ?: "Restore failed. Current data is unchanged." }
                    finally { restoring = false }
                }
            }) { Text(if (restoring) "Restoring…" else "Replace data") } }, dismissButton = { TextButton(enabled = !restoring, onClick = { pendingRestore = null }) { Text("Cancel") } })
        }
    }
}
@Composable fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}
