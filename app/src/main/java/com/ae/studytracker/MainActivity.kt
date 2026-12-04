package com.ae.studytracker

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FailCheckWorker.createNotificationChannel(this)
        requestNotificationPermissionIfNeeded()
        scheduleBackgroundFailChecker()

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1A56DB),
                    secondary = Color(0xFF0E9F6E),
                    error = Color(0xFFC81E1E),
                    background = Color(0xFFF3F4F6),
                    surface = Color.White
                )
            ) {
                StateAETrackerApp()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun scheduleBackgroundFailChecker() {
        val workRequest = PeriodicWorkRequestBuilder<FailCheckWorker>(12, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "AE_FAIL_CHECK_WORK",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateAETrackerApp() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var startDate by remember { mutableStateOf(StudyRepository.getStartDate(context)) }
    var weeks by remember { mutableStateOf(StudyRepository.loadWeeks(context)) }
    val initialDaily = remember { StudyRepository.loadDailyBlocks(context) }
    var dailyBlocks by remember { mutableStateOf(initialDaily.first) }
    var streak by remember { mutableIntStateOf(initialDaily.second) }
    var phaseFilter by remember { mutableIntStateOf(0) } // 0=All, 1,2,3=Phases, 4=Failed

    val failedWeeks = weeks.filter { StudyRepository.isWeekFailed(it, startDate) }
    val completedCount = weeks.count { it.isCompleted }
    val totalHours = weeks.sumOf { it.hoursLogged }

    fun updateWeek(updated: StudyWeek) {
        val newList = weeks.map { if (it.week == updated.week) updated else it }
        weeks = newList
        StudyRepository.saveWeeks(context, newList)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("State AE Electrical", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "$completedCount/24 Weeks Done • ${String.format("%.1f", totalHours)}/600 hrs",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                ),
                actions = {
                    IconButton(onClick = {
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val picked = LocalDate.of(y, m + 1, d)
                                startDate = picked
                                StudyRepository.saveStartDate(context, picked)
                            },
                            startDate.year, startDate.monthValue - 1, startDate.dayOfMonth
                        ).show()
                    }) {
                        Icon(Icons.Default.DateRange, contentDescription = "Set Start Date", tint = Color.White)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("24-Week Plan") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                    label = { Text("Daily") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text("Alerts (${failedWeeks.size})") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Overdue / Fail Banner
            if (failedWeeks.isNotEmpty() && selectedTab != 2) {
                Surface(
                    color = Color(0xFFFDE8E8),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFC81E1E))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${failedWeeks.size} week(s) missed/overdue! Tap Alerts tab to review.",
                            color = Color(0xFF9B1C1C),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> ScheduleTab(
                    weeks = weeks,
                    startDate = startDate,
                    phaseFilter = phaseFilter,
                    onFilterChange = { phaseFilter = it },
                    onUpdateWeek = { updateWeek(it) }
                )
                1 -> DailyTab(
                    blocks = dailyBlocks,
                    streak = streak,
                    onToggleBlock = { id ->
                        val updated = dailyBlocks.map {
                            if (it.id == id) it.copy(done = !it.done) else it
                        }
                        val wasAllDone = dailyBlocks.all { it.done }
                        val isAllDoneNow = updated.all { it.done }
                        val newStreak = if (!wasAllDone && isAllDoneNow) streak + 1 else streak
                        dailyBlocks = updated
                        streak = newStreak
                        StudyRepository.saveDailyBlocks(context, updated, newStreak)
                    }
                )
                2 -> AlertsAndStatsTab(
                    weeks = weeks,
                    failedWeeks = failedWeeks,
                    startDate = startDate,
                    onMarkDone = { w ->
                        updateWeek(w.copy(vodDone = true, pyqDone = true, weekendDone = true))
                    },
                    onMoveToBacklog = { w ->
                        updateWeek(w.copy(movedToBacklog = true))
                    },
                    onTestAlert = {
                        FailCheckWorker.sendNotification(
                            context,
                            "Test Alert: State AE Target Missed!",
                            "Your native Android fail-notification system is active and working.",
                            9999
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun ScheduleTab(
    weeks: List<StudyWeek>,
    startDate: LocalDate,
    phaseFilter: Int,
    onFilterChange: (Int) -> Unit,
    onUpdateWeek: (StudyWeek) -> Unit
) {
    val filtered = when (phaseFilter) {
        1, 2, 3 -> weeks.filter { it.phase == phaseFilter }
        4 -> weeks.filter { StudyRepository.isWeekFailed(it, startDate) }
        else -> weeks
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0 to "All", 1 to "Ph 1", 2 to "Ph 2", 3 to "Ph 3", 4 to "Failed").forEach { (id, label) ->
                FilterChip(
                    selected = phaseFilter == id,
                    onClick = { onFilterChange(id) },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.week }) { week ->
                val due = StudyRepository.getDueDate(startDate, week.week)
                val failed = StudyRepository.isWeekFailed(week, startDate)
                val cardColor = when {
                    week.isCompleted -> Color(0xFFECFDF5)
                    failed -> Color(0xFFFEF2F2)
                    else -> Color.White
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    elevation = CardDefaults.cardElevation(2.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Week ${week.week}: ${week.subject}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = when {
                                    week.isCompleted -> "DONE"
                                    failed -> "FAILED"
                                    else -> "Due $due"
                                },
                                color = when {
                                    week.isCompleted -> Color(0xFF047857)
                                    failed -> Color(0xFFC81E1E)
                                    else -> Color.Gray
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(week.topics, fontSize = 13.sp, color = Color(0xFF374151))
                        if (week.movedToBacklog && !week.isCompleted) {
                            Text(
                                "Scheduled for 4th-Week Backlog Buffer",
                                fontSize = 12.sp,
                                color = Color(0xFFB45309),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        CheckRow("PW VOD Lectures (1.5x-1.75x) + Notes", week.vodDone) {
                            onUpdateWeek(week.copy(vodDone = it))
                        }
                        CheckRow("Topic-wise PYQs + Short Formula Sheet", week.pyqDone) {
                            onUpdateWeek(week.copy(pyqDone = it))
                        }
                        CheckRow("Weekend: ${week.weekendTarget}", week.weekendDone) {
                            onUpdateWeek(week.copy(weekendDone = it))
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Hours: ${String.format("%.1f", week.hoursLogged)} / 25.0 hrs",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateWeek(week.copy(hoursLogged = (week.hoursLogged - 1.0).coerceAtLeast(0.0)))
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text("-1h", fontSize = 12.sp) }
                                Button(
                                    onClick = {
                                        onUpdateWeek(week.copy(hoursLogged = week.hoursLogged + 1.0))
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text("+1h", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun DailyTab(
    blocks: List<DailyBlock>,
    streak: Int,
    onToggleBlock: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Working JE Daily Micro-Blocks", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Daily Target: 3.0 hrs  •  Current Streak: $streak day(s)",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp
                    )
                }
            }
        }

        items(blocks) { block ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (block.done) Color(0xFFECFDF5) else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Checkbox(checked = block.done, onCheckedChange = { onToggleBlock(block.id) })
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("${block.title} (${block.duration})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(block.description, fontSize = 13.sp, color = Color(0xFF4B5563))
                    }
                }
            }
        }
    }
}

@Composable
fun AlertsAndStatsTab(
    weeks: List<StudyWeek>,
    failedWeeks: List<StudyWeek>,
    startDate: LocalDate,
    onMarkDone: (StudyWeek) -> Unit,
    onMoveToBacklog: (StudyWeek) -> Unit,
    onTestAlert: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Native Fail Notification Engine", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Android WorkManager checks your schedule every 12 hours in the background and alerts you if any week is missed or due within 24 hours.",
                        fontSize = 13.sp,
                        color = Color(0xFF4B5563)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Prep Start Date: $startDate (tap top-right calendar icon to change)", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onTestAlert, modifier = Modifier.fillMaxWidth()) {
                        Text("Send Test Fail Notification Now")
                    }
                }
            }
        }

        item {
            Text(
                text = if (failedWeeks.isEmpty()) "No Missed / Failed Weeks!" else "Missed / Overdue Weeks (${failedWeeks.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (failedWeeks.isEmpty()) Color(0xFF047857) else Color(0xFFC81E1E)
            )
        }

        items(failedWeeks) { w ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Week ${w.week}: ${w.subject}", fontWeight = FontWeight.Bold, color = Color(0xFF9B1C1C))
                    Text("Due Date Passed: ${StudyRepository.getDueDate(startDate, w.week)}", fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onMoveToBacklog(w) }) {
                            Text("4th-Wk Backlog", fontSize = 12.sp)
                        }
                        Button(onClick = { onMarkDone(w) }) {
                            Text("Mark Done", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
