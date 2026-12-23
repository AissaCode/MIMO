package com.aissacode.mimo.ui

import android.content.Intent
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.aissacode.mimo.R
import com.aissacode.mimo.data.SettingsRepository
import com.aissacode.mimo.data.UsageRepository
import com.aissacode.mimo.domain.AppUsage
import com.aissacode.mimo.domain.DailyLimitMath
import com.aissacode.mimo.domain.DurationFormat
import com.aissacode.mimo.data.LimitCheckWorker
import com.aissacode.mimo.data.LimitWorkScheduler
import com.aissacode.mimo.domain.LimitAlertPolicy
import com.aissacode.mimo.ui.character.MimoCharacter
import com.aissacode.mimo.ui.character.MimoExpression
import com.aissacode.mimo.domain.UsageCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab { HOME, LIMITS, SETTINGS }

@Composable
fun MimoApp() {
    val context = LocalContext.current
    val settingsRepository = remember { SettingsRepository(context) }
    val usageRepository = remember { UsageRepository(context) }
    val scope = rememberCoroutineScope()

    val dailyLimit by settingsRepository.dailyLimitMinutes.collectAsState(
        initial = SettingsRepository.DEFAULT_DAILY_LIMIT_MINUTES,
    )

    val limitAlertsEnabled by settingsRepository.limitAlertsEnabled.collectAsState(initial = true)

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    fun enqueueLimitWorker() {
        runCatching { LimitWorkScheduler.enqueue(context) }
    }

    var notificationPermissionGranted by remember { mutableStateOf(hasNotificationPermission()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionGranted = granted
        if (granted) enqueueLimitWorker()
    }

    var tab by remember { mutableStateOf(Tab.HOME) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var hasAccess by remember { mutableStateOf(false) }
    var usage by remember { mutableStateOf<List<AppUsage>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var resetMessageShown by remember { mutableStateOf(false) }

    // Re-check permission and reload when the user returns from system Settings.
    DisposableEffect(context) {
        val activity = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick) {
        hasAccess = withContext(Dispatchers.IO) { usageRepository.hasUsageAccess() }
        if (hasAccess) {
            loading = true
            usage = withContext(Dispatchers.IO) { usageRepository.todayForegroundUsage() }
            loading = false
        } else {
            usage = emptyList()
        }
    }

    LaunchedEffect(refreshTick) {
        notificationPermissionGranted = hasNotificationPermission()
    }

    LaunchedEffect(limitAlertsEnabled) {
        if (limitAlertsEnabled) {
            enqueueLimitWorker()
        } else {
            runCatching { LimitWorkScheduler.cancel(context) }
        }
    }

    LaunchedEffect(hasAccess, usage, dailyLimit, limitAlertsEnabled, notificationPermissionGranted) {
        if (!hasAccess || !limitAlertsEnabled) return@LaunchedEffect
        if (usage.isEmpty()) return@LaunchedEffect
        val totalMinutes = usage.sumOf { it.foregroundMinutes }
        LimitCheckWorker.evaluateAndNotify(
            context = context,
            settings = settingsRepository,
            usedMinutes = totalMinutes,
            limitMinutes = dailyLimit.toLong(),
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (tab) {
                Tab.HOME -> HomeTab(
                    hasAccess = hasAccess,
                    loading = loading,
                    usage = usage,
                    dailyLimitMinutes = dailyLimit.toLong(),
                    onOpenUsageSettings = {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            }
                    },
                    onCheckAgain = { refreshTick++ },
                )
                Tab.LIMITS -> LimitsTab(
                    dailyLimitMinutes = dailyLimit,
                    onLimitChosen = { minutes ->
                        scope.launch { settingsRepository.setDailyLimitMinutes(minutes) }
                    },
                    limitAlertsEnabled = limitAlertsEnabled,
                    notificationPermissionGranted = notificationPermissionGranted,
                    onLimitAlertsEnabledChange = { enabled ->
                        scope.launch { settingsRepository.setLimitAlertsEnabled(enabled) }
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenNotificationSettings = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                )
                Tab.SETTINGS -> SettingsTab(
                    resetMessageShown = resetMessageShown,
                    onReset = {
                        scope.launch {
                            settingsRepository.resetSettings()
                            resetMessageShown = true
                        }
                    },
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                TabButton(
                    label = stringResource(R.string.home_tab),
                    selected = tab == Tab.HOME,
                    modifier = Modifier.weight(1f),
                    onClick = { tab = Tab.HOME },
                )
                TabButton(
                    label = stringResource(R.string.limits_tab),
                    selected = tab == Tab.LIMITS,
                    modifier = Modifier.weight(1f),
                    onClick = { tab = Tab.LIMITS },
                )
                TabButton(
                    label = stringResource(R.string.settings_tab),
                    selected = tab == Tab.SETTINGS,
                    modifier = Modifier.weight(1f),
                    onClick = { tab = Tab.SETTINGS },
                )
            }
        }
    }
}

@Composable
private fun TabButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun HomeTab(
    hasAccess: Boolean,
    loading: Boolean,
    usage: List<AppUsage>,
    dailyLimitMinutes: Long,
    onOpenUsageSettings: () -> Unit,
    onCheckAgain: () -> Unit,
) {
    Text(
        text = stringResource(R.string.meet_mimo_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = stringResource(R.string.meet_mimo_body),
        style = MaterialTheme.typography.bodyLarge,
    )

    val characterTotal = usage.sumOf { it.foregroundMinutes }
    val characterProgress = if (hasAccess && dailyLimitMinutes > 0) {
        DailyLimitMath.progress(characterTotal, dailyLimitMinutes)
    } else {
        null
    }
    val mimoExpression = when {
        !hasAccess -> MimoExpression.CURIOUS
        loading -> MimoExpression.THINKING
        characterProgress != null && characterProgress.overtimeMinutes > 0 -> MimoExpression.WORRIED
        characterProgress != null && characterProgress.fraction >= LimitAlertPolicy.NEAR_FRACTION -> MimoExpression.WORRIED
        usage.isEmpty() -> MimoExpression.CURIOUS
        else -> MimoExpression.HAPPY
    }
    val mimoMessage = when {
        !hasAccess -> stringResource(R.string.mimo_msg_no_access)
        loading -> stringResource(R.string.mimo_msg_loading)
        characterProgress != null && characterProgress.overtimeMinutes > 0 -> stringResource(R.string.mimo_msg_over)
        characterProgress != null && characterProgress.fraction >= LimitAlertPolicy.NEAR_FRACTION -> stringResource(R.string.mimo_msg_near)
        usage.isEmpty() -> stringResource(R.string.mimo_msg_empty)
        else -> stringResource(R.string.mimo_msg_ready)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MimoCharacter(
                expression = mimoExpression,
                modifier = Modifier.size(132.dp),
            )
            Text(
                text = mimoMessage,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
    }

    if (!hasAccess) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.usage_access_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(text = stringResource(R.string.usage_access_body))
                Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.open_usage_settings))
                }
                OutlinedButton(onClick = onCheckAgain, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.check_again))
                }
            }
        }
        return
    }

    val totalMinutes = usage.sumOf { it.foregroundMinutes }
    val progress = DailyLimitMath.progress(totalMinutes, dailyLimitMinutes)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.today_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(text = stringResource(R.string.total_screen_time))
            Text(
                text = formatDuration(totalMinutes),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
            )
            Text(
                text = stringResource(R.string.daily_limit_label) + ": " + formatDuration(progress.limitMinutes),
            )
            if (progress.overtimeMinutes > 0) {
                Text(
                    text = stringResource(R.string.overtime_label) + " " + formatDuration(progress.overtimeMinutes),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(text = stringResource(R.string.within_limit))
                if (progress.remainingMinutes > 0) {
                    Text(
                        text = stringResource(R.string.remaining_label) + ": " + formatDuration(progress.remainingMinutes),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(onClick = onCheckAgain, modifier = Modifier.fillMaxWidth()) {
                Text(text = if (loading) stringResource(R.string.refresh) else stringResource(R.string.refresh))
            }
        }
    }

    Text(
        text = stringResource(R.string.top_apps_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
    if (usage.isEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.no_usage_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(text = stringResource(R.string.no_usage_body))
            }
        }
    } else {
        usage.take(10).forEach { app ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = app.label, fontWeight = FontWeight.Bold)
                        Text(
                            text = categoryLabel(app.category),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(text = formatDuration(app.foregroundMinutes))
                }
            }
        }
    }
}

@Composable
private fun LimitsTab(
    dailyLimitMinutes: Int,
    onLimitChosen: (Int) -> Unit,
    limitAlertsEnabled: Boolean,
    notificationPermissionGranted: Boolean,
    onLimitAlertsEnabledChange: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    Text(
        text = stringResource(R.string.limits_tab),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Text(text = stringResource(R.string.limit_explanation))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.daily_limit_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = formatDuration(dailyLimitMinutes.toLong()),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            var sliderValue by remember(dailyLimitMinutes) {
                mutableFloatStateOf(dailyLimitMinutes.toFloat())
            }
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    val minutes = sliderValue.toInt().coerceIn(
                        SettingsRepository.MIN_DAILY_LIMIT_MINUTES,
                        SettingsRepository.MAX_DAILY_LIMIT_MINUTES,
                    )
                    // Save in 15-minute steps to match the promised simple choices.
                    val stepped = ((minutes + 7) / 15 * 15).coerceIn(
                        SettingsRepository.MIN_DAILY_LIMIT_MINUTES,
                        SettingsRepository.MAX_DAILY_LIMIT_MINUTES,
                    )
                    sliderValue = stepped.toFloat()
                    onLimitChosen(stepped)
                },
                valueRange = SettingsRepository.MIN_DAILY_LIMIT_MINUTES.toFloat()..
                    SettingsRepository.MAX_DAILY_LIMIT_MINUTES.toFloat(),
                steps = 94,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.alerts_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(text = stringResource(R.string.alerts_body))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_enabled_label),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = limitAlertsEnabled,
                    onCheckedChange = onLimitAlertsEnabledChange,
                )
            }
            Text(
                text = stringResource(
                    if (notificationPermissionGranted) {
                        R.string.notifications_ready
                    } else {
                        R.string.notifications_needed
                    },
                ),
            )
            if (!notificationPermissionGranted) {
                Button(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.enable_notifications))
                }
            }
            OutlinedButton(
                onClick = onOpenNotificationSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.open_notification_settings))
            }
        }
    }

}

@Composable
private fun SettingsTab(
    resetMessageShown: Boolean,
    onReset: () -> Unit,
) {
    Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.privacy_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(text = stringResource(R.string.privacy_body))
            Text(text = stringResource(R.string.language_note))
            Text(text = stringResource(R.string.theme_note))
        }
    }
    OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
        Text(text = stringResource(R.string.reset_settings))
    }
    if (resetMessageShown) {
        Text(text = stringResource(R.string.reset_done))
    }
}

@Composable
private fun formatDuration(totalMinutes: Long): String {
    val (hours, minutes) = DurationFormat.hoursAndMinutes(totalMinutes)
    return if (hours > 0) {
        stringResource(R.string.duration_hm, hours, minutes)
    } else {
        stringResource(R.string.duration_m, minutes)
    }
}

@Composable
private fun categoryLabel(category: UsageCategory): String {
    return stringResource(
        when (category) {
            UsageCategory.SOCIAL -> R.string.cat_social
            UsageCategory.ENTERTAINMENT -> R.string.cat_entertainment
            UsageCategory.GAMES -> R.string.cat_games
            UsageCategory.PRODUCTIVITY -> R.string.cat_productivity
            UsageCategory.EDUCATION -> R.string.cat_education
            UsageCategory.COMMUNICATION -> R.string.cat_communication
            UsageCategory.BROWSING -> R.string.cat_browsing
            UsageCategory.OTHER -> R.string.cat_other
        },
    )
}
