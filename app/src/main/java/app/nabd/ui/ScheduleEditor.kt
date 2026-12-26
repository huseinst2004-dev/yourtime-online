package app.nabd.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.nabd.NabdApp
import app.nabd.R
import app.nabd.core.*
import app.nabd.data.ScheduleE
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SchedVm(private val app: NabdApp) : ViewModel() {
    private val dao = app.db.dao()
    val list = dao.schedules().map { l -> l.map { Sched(it.id, it.name, Kind.valueOf(it.kind), it.daysMask, it.startMin, it.endMin, it.limitMin, it.enabled) } }
    fun save(s: Sched) = viewModelScope.launch {
        dao.upsertSchedule(ScheduleE(s.id, s.name.trim(), s.kind.name, s.daysMask, s.startMin, s.endMin, s.limitMin, s.enabled))
    }
    fun delete(id: Long) = viewModelScope.launch { dao.deleteSchedule(id) }
}

private fun hhmm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
private val blank = Sched(0, "", Kind.IDLE, 0b1111111, 23 * 60, 7 * 60, null, true)

@Composable fun SchedulesScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as NabdApp
    val vm: SchedVm = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(c: Class<T>) = SchedVm(app) as T })
    val list by vm.list.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Sched?>(null) }

    editing?.let { s -> EditDialog(s, onDismiss = { editing = null }, onSave = { vm.save(it); editing = null }, onDelete = if (s.id != 0L) ({ vm.delete(s.id); editing = null }) else null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Button(onClick = { editing = blank }) { Text(stringResource(R.string.add_schedule)) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list, key = { it.id }) { s ->
                Card(onClick = { editing = s }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text("${if (s.kind == Kind.IDLE) stringResource(R.string.kind_idle) else stringResource(R.string.kind_active)} · ${hhmm(s.startMin)}–${hhmm(s.endMin)}" +
                            (s.limitMin?.let { " · ≤ $it" } ?: ""))
                        Text(dayNames().filterIndexed { i, _ -> s.daysMask and (1 shl i) != 0 }.joinToString(" "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private fun dayNames() = DayOfWeek.values().map { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable private fun EditDialog(init: Sched, onDismiss: () -> Unit, onSave: (Sched) -> Unit, onDelete: (() -> Unit)?) {
    var s by remember { mutableStateOf(init) }
    var limitText by remember { mutableStateOf(init.limitMin?.toString().orEmpty()) }
    var picking by remember { mutableStateOf<Boolean?>(null) }   // true = البداية، false = النهاية
    val candidate = s.copy(limitMin = if (s.kind == Kind.ACTIVE) limitText.toIntOrNull() else null)
    val errors = ScheduleValidation.check(candidate) + if (s.kind == Kind.ACTIVE && limitText.isNotBlank() && limitText.toIntOrNull() == null) listOf(ScheduleError.BAD_LIMIT) else emptyList()

    picking?.let { isStart ->
        val cur = if (isStart) s.startMin else s.endMin
        val st = rememberTimePickerState(cur / 60, cur % 60, is24Hour = true)
        AlertDialog(onDismissRequest = { picking = null },
            confirmButton = { TextButton(onClick = { val m = st.hour * 60 + st.minute; s = if (isStart) s.copy(startMin = m) else s.copy(endMin = m); picking = null }) { Text(stringResource(R.string.ok)) } },
            text = { TimePicker(state = st) })
        return
    }

    AlertDialog(onDismissRequest = onDismiss,
        confirmButton = { TextButton(enabled = errors.isEmpty(), onClick = { onSave(candidate) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { Row { onDelete?.let { TextButton(onClick = it) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(s.name, { s = s.copy(name = it) }, label = { Text(stringResource(R.string.sched_name)) }, singleLine = true,
                    isError = ScheduleError.NAME_EMPTY in errors)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(s.kind == Kind.IDLE, { s = s.copy(kind = Kind.IDLE) }, { Text(stringResource(R.string.kind_idle)) })
                    FilterChip(s.kind == Kind.ACTIVE, { s = s.copy(kind = Kind.ACTIVE) }, { Text(stringResource(R.string.kind_active)) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayNames().forEachIndexed { i, n -> FilterChip(s.daysMask and (1 shl i) != 0, { s = s.copy(daysMask = s.daysMask xor (1 shl i)) }, { Text(n) }) }
                }
                if (ScheduleError.NO_DAYS in errors) Text(stringResource(R.string.err_days), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picking = true }) { Text(stringResource(R.string.from_time, hhmm(s.startMin))) }
                    OutlinedButton(onClick = { picking = false }) { Text(stringResource(R.string.to_time, hhmm(s.endMin))) }
                }
                if (ScheduleError.SAME_TIME in errors) Text(stringResource(R.string.err_same), color = MaterialTheme.colorScheme.error)
                if (s.kind == Kind.ACTIVE) OutlinedTextField(limitText, { limitText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.limit_min)) }, singleLine = true, isError = ScheduleError.BAD_LIMIT in errors)
            }
        })
}
