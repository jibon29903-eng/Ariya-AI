package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PrayerTimeCalculator
import com.example.model.AppLanguage
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.viewmodel.PlannerViewModel

@Composable
fun PlannerScreen(
    preferences: UserPreferences,
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val prayerSummary by viewModel.prayerSummary.collectAsStateWithLifecycle()

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    val categories = when (lang) {
        AppLanguage.BENGALI -> listOf("ব্যক্তিগত", "কাজ", "নামাজ/ইবাদত", "পড়াশোনা")
        AppLanguage.ENGLISH -> listOf("Personal", "Work", "Prayer", "Study")
        AppLanguage.ARABIC -> listOf("شخصي", "عمل", "صلاة", "دراسة")
    }

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskTime by remember { mutableStateOf("09:00 AM") }
    var newTaskCategory by remember(lang) { mutableStateOf(categories.first()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.plannerTitle,
            subtitle = ext.plannerSelectCity,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Prayer times card with manual city selector
            item {
                FuturisticCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Mosque,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "${ext.plannerTabPrayer} (${prayerSummary.city.localizedName(lang)})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = prayerSummary.dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocationCity,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = ext.plannerSelectCity,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PrayerTimeCalculator.supportedCities) { city ->
                            FilterChip(
                                selected = city.id == prayerSummary.city.id,
                                onClick = { viewModel.selectCity(city.id) },
                                label = { Text(city.localizedName(lang)) },
                                modifier = Modifier.testTag("planner_city_${city.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val nextSuffix = loc("(পরবর্তী)", "(Next)", "(القادمة)")
                    PrayerRow(loc("ফজর", "Fajr", "الفجر"), prayerSummary.fajr, prayerSummary.nextPrayerNameEn == "Fajr", nextSuffix)
                    PrayerRow(loc("সূর্যোদয়", "Sunrise", "الشروق"), prayerSummary.sunrise, false, nextSuffix)
                    PrayerRow(loc("যোহর", "Dhuhr", "الظهر"), prayerSummary.dhuhr, prayerSummary.nextPrayerNameEn == "Dhuhr", nextSuffix)
                    PrayerRow(loc("আসর", "Asr", "العصر"), prayerSummary.asr, prayerSummary.nextPrayerNameEn == "Asr", nextSuffix)
                    PrayerRow(loc("মাগরিব", "Maghrib", "المغرب"), prayerSummary.maghrib, prayerSummary.nextPrayerNameEn == "Maghrib", nextSuffix)
                    PrayerRow(loc("এশা", "Isha", "العشاء"), prayerSummary.isha, prayerSummary.nextPrayerNameEn == "Isha", nextSuffix)

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = loc(
                            "নোট: এটি ম্যানুয়াল শহর-ভিত্তিক অফলাইন হিসাব এবং ইন-অ্যাপ দৈনিক সূচি।",
                            "Note: Calculated offline from your manually selected city (no background alarms set).",
                            "ملاحظة: حساب محلي غير متصل بناءً على المدينة المختارة يدويًا."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Add task card
            item {
                FuturisticCard {
                    Text(
                        text = ext.plannerTabTasks,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = newTaskCategory == cat,
                                onClick = { newTaskCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newTaskTitle,
                        onValueChange = { newTaskTitle = it },
                        label = { Text(ext.plannerAddTaskHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("planner_task_title_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTaskTime,
                            onValueChange = { newTaskTime = it },
                            label = { Text(loc("সময়", "Time", "الوقت")) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("planner_task_time_input")
                        )
                        Button(
                            onClick = {
                                if (newTaskTitle.isNotBlank()) {
                                    viewModel.addTask(newTaskTitle, newTaskCategory, newTaskTime)
                                    newTaskTitle = ""
                                }
                            },
                            enabled = newTaskTitle.isNotBlank(),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("planner_add_task_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.plannerAddTaskBtn)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "${ext.plannerTabTasks} (${tasks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (tasks.isEmpty()) {
                item {
                    FuturisticCard {
                        Text(
                            text = loc("কোনো কাজ এখনো যোগ করা হয়নি।", "No tasks added yet.", "لا توجد مهام مضافة بعد."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    FuturisticCard(accentBorder = !task.isCompleted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { viewModel.toggleTask(task) },
                                modifier = Modifier.testTag("planner_task_check_${task.id}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                )
                                Text(
                                    text = "${task.category} • ${task.scheduledTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerRow(name: String, time: String, isNext: Boolean, nextSuffix: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isNext) "$name $nextSuffix" else name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
            color = if (isNext) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = time,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
            color = if (isNext) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
