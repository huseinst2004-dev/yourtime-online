package app.nabd.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.nabd.NabdApp
import app.nabd.R
import app.nabd.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SettingsScreen(onBack: () -> Unit, onExcluded: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as NabdApp
    val scope = rememberCoroutineScope()
    var keep by remember { mutableStateOf(Prefs.keepDays(ctx)) }
    var confirm by remember { mutableStateOf(false) }
    var alsoSched by remember { mutableStateOf(false) }

    fun toast(id: Int) = Toast.makeText(ctx, ctx.getString(id), Toast.LENGTH_SHORT).show()

    fun export(uri: Uri?, json: Boolean) {
        if (uri == null) return
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { app.data.write(uri, if (json) app.data.json() else app.data.csv()) } }.isSuccess
            toast(if (ok) R.string.export_done else R.string.export_failed)
        }
    }
    val csvOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { export(it, false) }
    val jsonOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { export(it, true) }

    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.del_title)) },
        text = {
            Column {
                Text(stringResource(R.string.del_body))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(alsoSched, { alsoSched = it }); Text(stringResource(R.string.del_sched))
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            confirm = false
            scope.launch { withContext(Dispatchers.IO) { app.data.deleteAll(alsoSched) }; toast(R.string.del_done) }
        }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } })

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }

        Text(stringResource(R.string.keep_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.keep_desc), style = MaterialTheme.typography.bodySmall)
        val opts = listOf(30, 90, 365)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            opts.forEachIndexed { i, d ->
                SegmentedButton(selected = keep == d, shape = SegmentedButtonDefaults.itemShape(i, opts.size), onClick = {
                    keep = d; Prefs.setKeepDays(ctx, d); scope.launch(Dispatchers.IO) { app.ingest.prune(d) }
                }) { Text(stringResource(R.string.days_n, d)) }
            }
        }

        HorizontalDivider()
        Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.export_desc), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { csvOut.launch("nabd-export.csv") }) { Text("CSV") }
            OutlinedButton(onClick = { jsonOut.launch("nabd-export.json") }) { Text("JSON") }
        }

        HorizontalDivider()
        Text(stringResource(R.string.access_title), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text(stringResource(R.string.access_btn)) }

        HorizontalDivider()
        Text(stringResource(R.string.excl_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.excl_desc), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onExcluded) { Text(stringResource(R.string.excl_btn)) }

        HorizontalDivider()
        Text(stringResource(R.string.del_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.del_hint), style = MaterialTheme.typography.bodySmall)
        Button(onClick = { alsoSched = false; confirm = true }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
            Text(stringResource(R.string.del_btn))
        }
    }
}
