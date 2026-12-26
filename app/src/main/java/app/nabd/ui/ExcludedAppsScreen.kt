package app.nabd.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import app.nabd.core.AppItem
import app.nabd.core.Exclusions
import app.nabd.data.ExcludedApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class ExclVm(private val app: NabdApp) : ViewModel() {
    private val dao = app.db.dao()

    // flowOn(Default): استعلام PackageManager لكل تطبيق ثقيل نسبياً فلا نجريه على الخيط الرئيسي.
    val items: Flow<List<AppItem>> = combine(dao.knownPkgs(), dao.excludedPkgs()) { known, ex ->
        Exclusions.items(known, ex.toSet(), app::label)
    }.flowOn(Dispatchers.Default)

    fun set(pkg: String, excluded: Boolean) {
        viewModelScope.launch { if (excluded) dao.exclude(ExcludedApp(pkg)) else dao.include(pkg) }
    }
}

@Composable fun ExcludedAppsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as NabdApp
    val vm: ExclVm = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(c: Class<T>) = ExclVm(app) as T })
    val list by vm.items.collectAsStateWithLifecycle(emptyList())

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        Text(stringResource(R.string.excl_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.excl_desc), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) Text(stringResource(R.string.excl_empty))
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(list, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.label)
                        if (a.label != a.pkg) Text(a.pkg, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = a.excluded, onCheckedChange = { vm.set(a.pkg, it) })
                }
            }
        }
    }
}
