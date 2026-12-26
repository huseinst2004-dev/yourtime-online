package app.nabd.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.nabd.NabdApp
import app.nabd.R
import app.nabd.core.*
import app.nabd.data.AppRow
import app.nabd.data.todayKeys
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

data class Series(val keys: List<Int>, val values: List<Long>)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryVm(private val app: NabdApp) : ViewModel() {
    private val dao = app.db.dao()
    private val zone = ZoneId.systemDefault()

    // "اليوم" يتجدد بعد منتصف الليل (انظر todayKeys)؛ لا نثبّته عند إنشاء الـ ViewModel.
    private val today: Flow<Int> = todayKeys(zone)

    val mode = MutableStateFlow(Mode.WEEK)
    val selectedDay = MutableStateFlow<Int?>(null)   // null = اليوم الحالي أياً كان
    val pkg = MutableStateFlow<String?>(null)

    /** اليوم المعروض فعلياً: المختار أو اليوم الحالي. */
    val shownDay: Flow<Int> = combine(selectedDay, today) { sel, t -> sel ?: t }

    fun setMode(m: Mode) { mode.value = m; if (m == Mode.DAY) { pkg.value = null; selectedDay.value = null } }

    val series: Flow<Series> = combine(mode, pkg, today) { m, p, t -> Triple(m, p, t) }.flatMapLatest { (m, p, t) ->
        if (m == Mode.DAY) dao.screensForDay(t).map { rows ->
            val map = MinuteMap.from(rows.map { Span("", it.startMs, it.endMs, t) }, zone)
            Series((0 until 24).toList(), History.hourly(map).map { it * 60_000L })
        } else {
            val keys = History.dayKeys(History.dateOf(t), m.days)
            val src = if (p == null) dao.screenTotals(keys.first(), keys.last()) else dao.appTotals(p, keys.first(), keys.last())
            src.map { Series(keys, History.fill(keys, it.associate { t2 -> t2.dayKey to t2.ms })) }
        }
    }
    val apps: Flow<List<AppRow>> = shownDay.flatMapLatest { dao.appsForDay(it) }

    /** أسماء التطبيقات تُحلّ خارج الخيط الرئيسي (استعلام PackageManager بطيء) وتصل للواجهة جاهزة. */
    val labels: Flow<Map<String, String>> = apps.map { rows -> rows.associate { it.pkg to app.label(it.pkg) } }.flowOn(Dispatchers.Default)
}

private fun fmtMs(ms: Long): String { val m = ms / 60_000; return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }
private fun dayLabel(key: Int) = History.dateOf(key).let { "${it.dayOfMonth}/${it.monthValue}" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HistoryScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as NabdApp
    val vm: HistoryVm = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(c: Class<T>) = HistoryVm(app) as T })
    val mode by vm.mode.collectAsStateWithLifecycle()
    val sel by vm.shownDay.collectAsStateWithLifecycle(History.keyOf(LocalDate.now()))
    val labels by vm.labels.collectAsStateWithLifecycle(emptyMap<String, String>())
    val pkg by vm.pkg.collectAsStateWithLifecycle()
    val series by vm.series.collectAsStateWithLifecycle(Series(emptyList(), emptyList()))
    val rows by vm.apps.collectAsStateWithLifecycle(emptyList())
    val stats = History.stats(series.values)
    val selIndex = if (mode == Mode.DAY) -1 else series.keys.indexOf(sel)
    val total = rows.sumOf { it.fgMs }.coerceAtLeast(1)

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Mode.values().forEachIndexed { i, m ->
                    SegmentedButton(selected = mode == m, onClick = { vm.setMode(m) }, shape = SegmentedButtonDefaults.itemShape(i, Mode.values().size)) {
                        Text(stringResource(when (m) { Mode.DAY -> R.string.mode_day; Mode.WEEK -> R.string.mode_week; Mode.MONTH -> R.string.mode_month }))
                    }
                }
            }
        }
        item {
            pkg?.let { p ->
                AssistChip(onClick = { vm.pkg.value = null }, label = { Text("${labels[p] ?: AppLabels.fallback(p)}  ✕") })
            }
            Text(fmtMs(stats.total), style = MaterialTheme.typography.displaySmall)
            if (mode != Mode.DAY) Text(stringResource(R.string.avg_per_day, fmtMs(stats.avgPerDay)), style = MaterialTheme.typography.bodyMedium)
            BarChart(series, selIndex, onSelect = { i -> if (mode != Mode.DAY) vm.selectedDay.value = series.keys[i] })
            if (series.keys.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (mode == Mode.DAY) { Text("0"); Text("23") } else { Text(dayLabel(series.keys.first())); Text(dayLabel(series.keys.last())) }
            }
            if (mode != Mode.DAY && selIndex >= 0) Text(stringResource(R.string.selected_day, dayLabel(sel), fmtMs(series.values[selIndex])), style = MaterialTheme.typography.titleMedium)
        }
        if (mode != Mode.DAY) {
            item { Text(stringResource(R.string.apps_that_day), style = MaterialTheme.typography.titleSmall) }
            items(rows, key = { it.pkg }) { r ->
                Card(onClick = { vm.pkg.value = r.pkg }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(labels[r.pkg] ?: AppLabels.fallback(r.pkg)); Text(fmtMs(r.fgMs)) }
                        LinearProgressIndicator(progress = { r.fgMs.toFloat() / total }, Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable private fun BarChart(s: Series, selected: Int, onSelect: (Int) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bar = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val hi = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val n = s.values.size.coerceAtLeast(1)
    val maxV = (s.values.maxOrNull() ?: 0L).coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(160.dp)
        .pointerInput(n, rtl) { detectTapGestures { o -> val raw = (o.x / (size.width / n)).toInt().coerceIn(0, n - 1); onSelect(if (rtl) n - 1 - raw else raw) } }) {
        drawRect(track.copy(alpha = 0.4f), size = size)
        val slot = size.width / n; val gap = slot * 0.2f
        s.values.forEachIndexed { i, v ->
            val h = size.height * (v.toFloat() / maxV)
            val col = if (rtl) n - 1 - i else i
            drawRect(if (i == selected) hi else bar, Offset(col * slot + gap / 2, size.height - h), Size(slot - gap, h))
        }
    }
}
