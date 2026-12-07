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
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Today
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
        primary = Color(0xFF34D399), onPrimary = Color(0xFF022C22),
        primaryContainer = Color(0xFF065F46), onPrimaryContainer = Color(0xFFD1FAE5),
        secondary = Color(0xFF60A5FA), onSecondary = Color(0xFF0B1F44),
        secondaryContainer = Color(0xFF1E3A5F), onSecondaryContainer = Color(0xFFDBEAFE),
        tertiary = Color(0xFFFB923C), onTertiary = Color(0xFF3B1504),
        tertiaryContainer = Color(0xFF6B2A0C), onTertiaryContainer = Color(0xFFFFEDD5),
        error = Color(0xFFF87171), onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
        background = Color(0xFF0B1110), surface = Color(0xFF0B1110),
        onBackground = Color(0xFFF1F5F9), onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1E2926), onSurfaceVariant = Color(0xFFCBD5E1),
        outline = Color(0xFF64748B), outlineVariant = Color(0xFF334741),
        surfaceContainerLowest = Color(0xFF090E0D),
        surfaceContainerLow = Color(0xFF131C1A),
        surfaceContainer = Color(0xFF1A2623),
        surfaceContainerHigh = Color(0xFF23322E),
        surfaceContainerHighest = Color(0xFF2C3E39)
    ) else lightColorScheme(
        primary = Color(0xFF047857), onPrimary = Color.White,
        primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF064E3B),
        secondary = Color(0xFF2563EB), onSecondary = Color.White,
        secondaryContainer = Color(0xFFDBEAFE), onSecondaryContainer = Color(0xFF1E3A8A),
        tertiary = Color(0xFFC2410C), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFEDD5), onTertiaryContainer = Color(0xFF7C2D12),
        error = Color(0xFFDC2626), onError = Color.White,
        errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF7F1D1D),
        background = Color(0xFFF2F6F4), surface = Color(0xFFF2F6F4),
        onBackground = Color(0xFF0F172A), onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE2ECE8), onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFF64748B), outlineVariant = Color(0xFFC5D2CC),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFEAF1EE),
        surfaceContainerHigh = Color(0xFFDFE9E4),
        surfaceContainerHighest = Color(0xFFD5E0DC)
    )
    MaterialTheme(colorScheme = colors, typography = Typography(
        displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, fontFeatureSettings = "tnum"),
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
        headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    ), shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp))) {
        val state by vm.state.collectAsStateWithLifecycle()
        val data = state
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val current = entry?.destination?.route ?: "Day"
        LaunchedEffect(reminderDestination, data != null) {
            if (data != null && reminderDestination in listOf("Day", "Profile", "Meals")) {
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
                Column {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                        val tabs = listOf(
                            Triple("Day", Icons.Outlined.Today, Icons.Filled.Today),
                            Triple("Meals", Icons.Outlined.Restaurant, Icons.Filled.Restaurant),
                            Triple("Workouts", Icons.Outlined.FitnessCenter, Icons.Filled.FitnessCenter),
                            Triple("Dashboard", Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
                            Triple("Profile", Icons.Outlined.Person, Icons.Filled.Person)
                        )
                        tabs.forEach { (name, outlinedIcon, filledIcon) ->
                            val isSelected = current == name || (name == "Day" && current in listOf("NutritionBreakdown", "StepsBreakdown")) || (name == "Meals" && current == "FoodLibrary") || (name == "Workouts" && current == "ExerciseLibrary")
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { navigate(name) },
                                icon = { Icon(if (isSelected) filledIcon else outlinedIcon, contentDescription = null) },
                                label = {
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), horizontalAlignment = Alignment.CenterHorizontally) {
                if (current !in listOf("Profile", "FoodLibrary", "ExerciseLibrary")) {
                    DateNavigation(date = date, onSelect = { dateText = it.toString() })
                }
                if (data == null) Box(Modifier.padding(24.dp)) { CircularProgressIndicator() }
                else NavHost(navController = nav, startDestination = "Day", modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth()) {
                    composable("Day") { ScreenColumn { DayScreen(data, date, { navigate("Meals") }, { navigate("Workouts") }, { weightEditor = true }, onNutrition = { nav.navigate("NutritionBreakdown") { launchSingleTop = true } }, onSteps = { nav.navigate("StepsBreakdown") { launchSingleTop = true } }) } }
                    composable("NutritionBreakdown") { ScreenColumn { NutritionBreakdownScreen(data, date, back = { nav.popBackStack() }) } }
                    composable("StepsBreakdown") { ScreenColumn { StepsBreakdownScreen(data.steps, date, target = data.profile.stepTarget, back = { nav.popBackStack() }) } }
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
                        }, onMessage = { message ->
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar(message)
                            }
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
