package app.nabd.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.nabd.NabdApp
import app.nabd.R
import app.nabd.core.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import app.nabd.data.todayKeys
import kotlinx.coroutines.flow.map
import app.nabd.data.AppRow
import app.nabd.data.UsageAccess
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent { MaterialTheme(colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) { Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding()) { Root() } } } }
    }
}

@Composable private fun Root() {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(UsageAccess.granted(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = UsageAccess.granted(ctx) }
    var screen by rememberSaveable { mutableStateOf(0) }   // 0 لوحة، 1 جداول، 2 سجل
    androidx.activity.compose.BackHandler(enabled = screen != 0) { screen = if (screen == 4) 3 else 0 }   // من شاشة الاستبعاد نرجع للإعدادات
    if (!granted) Onboarding() else when (screen) {
        1 -> SchedulesScreen { screen = 0 }
        2 -> HistoryScreen { screen = 0 }
        3 -> SettingsScreen(onBack = { screen = 0 }, onExcluded = { screen = 4 })
        4 -> ExcludedAppsScreen { screen = 3 }
        else -> Dashboard(onManage = { screen = 1 }, onHistory = { screen = 2 }, onSettings = { screen = 3 })
    }
}

@Composable private fun Onboarding() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.onb_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.onb_body))
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            val i = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            try { ctx.startActivity(i) } catch (e: Exception) { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }) { Text(stringResource(R.string.onb_cta)) }
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashVm(private val app: NabdApp) : androidx.lifecycle.ViewModel() {
    private val zone = ZoneId.systemDefault()

    // "اليوم" يتجدد بعد منتصف الليل (انظر todayKeys)؛ لو ثبّتناه هنا لبقيت اللوحة تعرض أمس إن بقيت العملية حية.
    private val today = todayKeys(zone)
    val screenMs = today.flatMapLatest { app.db.dao().screenMsForDay(it) }
    val apps = today.flatMapLatest { app.db.dao().appsForDay(it) }

    /** أسماء التطبيقات تُحلّ خارج الخيط الرئيسي (استعلام PackageManager بطيء) وتصل للواجهة جاهزة. */
    val labels = apps.map { rows -> rows.associate { it.pkg to app.label(it.pkg) } }.flowOn(kotlinx.coroutines.Dispatchers.Default)

    val scheds = app.db.dao().schedules().map { l -> l.map {
        Sched(it.id, it.name, Kind.valueOf(it.kind), it.daysMask, it.startMin, it.endMin, it.limitMin, it.enabled) } }
    val dayView = combine(today.flatMapLatest { d -> app.db.dao().screensForDay(d).map { d to it } }, scheds) { (day, screens), sc ->
        val map = MinuteMap.from(screens.map { Span("", it.startMs, it.endMs, day) }, zone)
        val dow = History.dateOf(day).dayOfWeek
        DayView(map, sc, dow, ScheduleEval.evaluate(map, sc, dow))
    }
    fun toggle(id: Long, on: Boolean) { viewModelScope.launch { app.db.dao().setScheduleEnabled(id, on) } }
    init { viewModelScope.launch { runCatching { app.ingest.run() } } }
}

@Composable private fun Dashboard(onManage: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    val app = LocalContext.current.applicationContext as NabdApp
    val vm: DashVm = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : androidx.lifecycle.ViewModel> create(c: Class<T>) = DashVm(app) as T })
    val ms by vm.screenMs.collectAsStateWithLifecycle(0L)
    val rows by vm.apps.collectAsStateWithLifecycle(emptyList<AppRow>())
    val labels by vm.labels.collectAsStateWithLifecycle(emptyMap<String, String>())
    val total = rows.sumOf { it.fgMs }.coerceAtLeast(1)
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(stringResource(R.string.today), style = MaterialTheme.typography.titleMedium)
            Text(fmt(ms), style = MaterialTheme.typography.displayMedium)
            Row { TextButton(onClick = onHistory) { Text(stringResource(R.string.history)) }
                TextButton(onClick = onSettings) { Text(stringResource(R.string.settings)) } }
            NudgeToggle()
        }
        item {
            val dv by vm.dayView.collectAsStateWithLifecycle(null)
            dv?.let { v ->
                Text(stringResource(R.string.timeline), style = MaterialTheme.typography.titleMedium)
                Timeline(v)
                TextButton(onClick = onManage) { Text(stringResource(R.string.edit_schedules)) }
                Text(stringResource(R.string.idle_use, v.report.idleOnMin), style = MaterialTheme.typography.bodyMedium)
                if (v.report.limitExceeded) Text(stringResource(R.string.limit_hit), color = MaterialTheme.colorScheme.error)
                v.scheds.forEach { s ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${s.name} · %02d:%02d–%02d:%02d".format(s.startMin / 60, s.startMin % 60, s.endMin / 60, s.endMin % 60))
                        Switch(checked = s.enabled, onCheckedChange = { vm.toggle(s.id, it) })
                    }
                }
            }
        }
        items(rows, key = { it.pkg }) { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(labels[r.pkg] ?: AppLabels.fallback(r.pkg)); Text(fmt(r.fgMs))
                    }
                    LinearProgressIndicator(progress = { r.fgMs.toFloat() / total }, Modifier.fillMaxWidth().padding(top = 6.dp))
                    Text("${r.sessions} · ${r.fgMs * 100 / total}%", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun fmt(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }

data class DayView(val map: MinuteMap, val scheds: List<Sched>, val dow: java.time.DayOfWeek, val report: Report)

/** شريط 24 ساعة: نطاقات الجدول في الخلفية (أزرق = خمول، أخضر = نشاط) وفوقها دقائق الشاشة. يُعكس في RTL. */
@Composable private fun Timeline(v: DayView) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val track = MaterialTheme.colorScheme.surfaceVariant
    val use = MaterialTheme.colorScheme.primary
    val warn = MaterialTheme.colorScheme.error
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(36.dp)) {
        val w = size.width; val h = size.height; val u = w / 1440f
        fun x(m: Int, end: Int) = if (rtl) w - end * u else m * u
        drawRect(track, size = size)
        v.scheds.forEach { s ->
            val c = (if (s.kind == Kind.IDLE) androidx.compose.ui.graphics.Color(0xFF3F6FD1) else androidx.compose.ui.graphics.Color(0xFF2E9E5B)).copy(alpha = 0.35f)
            ScheduleEval.rangesForDay(s, v.dow).forEach { (a, b) -> drawRect(c, androidx.compose.ui.geometry.Offset(x(a, b), 0f), androidx.compose.ui.geometry.Size((b - a) * u, h)) }
        }
        val idle = v.scheds.filter { it.kind == Kind.IDLE }.flatMap { ScheduleEval.rangesForDay(it, v.dow) }
        for (i in 0 until 1440) if (v.map[i]) {
            val bad = idle.any { i >= it.first && i < it.second }
            drawRect(if (bad) warn else use, androidx.compose.ui.geometry.Offset(x(i, i + 1), h * 0.2f), androidx.compose.ui.geometry.Size(u + 0.5f, h * 0.6f))
        }
    }
}

/** التنبيهات معطّلة افتراضياً؛ صلاحية الإشعارات تُطلب فقط عند تفعيلها (أندرويد 13+). */
@Composable private fun NudgeToggle() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(app.nabd.data.Prefs.nudges(ctx) && (android.os.Build.VERSION.SDK_INT < 33 ||
        androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        on = ok; app.nabd.data.Prefs.setNudges(ctx, ok)
    }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(stringResource(R.string.nudges_title), style = MaterialTheme.typography.titleSmall)
            Switch(checked = on, onCheckedChange = { want ->
                if (!want) { on = false; app.nabd.data.Prefs.setNudges(ctx, false) }
                else if (android.os.Build.VERSION.SDK_INT >= 33) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else { on = true; app.nabd.data.Prefs.setNudges(ctx, true) }
            })
        }
        Text(stringResource(R.string.nudges_desc), style = MaterialTheme.typography.bodySmall)
    }
}
