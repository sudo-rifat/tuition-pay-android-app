package com.studentpay.manager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.studentpay.manager.R
import com.studentpay.manager.data.StudentPayRepository
import com.studentpay.manager.domain.DeletedStudentSummary
import com.studentpay.manager.ui.appViewModel
import com.studentpay.manager.ui.components.AppTopBar
import com.studentpay.manager.ui.components.EmptyState
import com.studentpay.manager.ui.components.groupedShape
import com.studentpay.manager.ui.formatDate
import com.studentpay.manager.ui.formatTaka
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeletedUiState(
    val isLoading: Boolean = true,
    val students: List<DeletedStudentSummary> = emptyList(),
    /** Name of the student that was just restored (one-shot notice). */
    val restoredName: String? = null,
    /** Student the user is about to erase permanently (waiting for the typed confirmation). */
    val purgeCandidate: DeletedStudentSummary? = null,
    /** Name of a student that was just erased permanently (one-shot notice). */
    val purgedName: String? = null,
    val error: Boolean = false,
)

class DeletedStudentsViewModel(private val repository: StudentPayRepository) : ViewModel() {
    private val restored = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow(false)
    private val candidate = MutableStateFlow<DeletedStudentSummary?>(null)
    private val purged = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DeletedUiState> =
        combine(repository.observeDeletedSummaries(), restored, error, candidate, purged) { list, r, e, c, p ->
            DeletedUiState(isLoading = false, students = list, restoredName = r, purgeCandidate = c, purgedName = p, error = e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeletedUiState())

    fun requestPurge(summary: DeletedStudentSummary) { candidate.value = summary }
    fun cancelPurge() { candidate.value = null }

    /** Only reached after the typed confirmation. Erases the student and all their payments for good. */
    fun confirmPurge() {
        val s = candidate.value ?: return
        candidate.value = null
        viewModelScope.launch {
            try {
                if (repository.purgeStudent(s.student.id)) purged.value = s.student.name
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = true
            }
        }
    }

    fun restore(summary: DeletedStudentSummary) {
        viewModelScope.launch {
            try {
                repository.restoreStudent(summary.student.id)
                restored.value = summary.student.name
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = true
            }
        }
    }

    fun noticeShown() {
        restored.value = null
        purged.value = null
        error.value = false
    }
}

/** Deleted students and what they paid. Their income stays in totals and reports; Restore brings them back. */
@Composable
fun DeletedStudentsScreen(onBack: () -> Unit) {
    val vm = appViewModel { DeletedStudentsViewModel(it.repository) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val restoredText = state.restoredName?.let { stringResource(R.string.deleted_restored, it) }
    val purgedText = state.purgedName?.let { stringResource(R.string.deleted_purged, it) }
    val errorText = stringResource(R.string.error_generic)
    LaunchedEffect(state.restoredName, state.purgedName, state.error) {
        if (restoredText != null) { snackbar.showSnackbar(restoredText); vm.noticeShown() }
        else if (purgedText != null) { snackbar.showSnackbar(purgedText); vm.noticeShown() }
        else if (state.error) { snackbar.showSnackbar(errorText); vm.noticeShown() }
    }

    Scaffold(
        topBar = { AppTopBar(stringResource(R.string.settings_deleted), onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.students.isEmpty() -> EmptyState(
                title = stringResource(R.string.deleted_empty_title),
                body = stringResource(R.string.deleted_empty_body),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "info") {
                    Text(
                        stringResource(R.string.deleted_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                itemsIndexed(state.students, key = { _, s -> s.student.id }) { index, s ->
                    DeletedRow(s, index, state.students.size, onRestore = { vm.restore(s) }, onPurge = { vm.requestPurge(s) })
                }
            }
        }
    }
    state.purgeCandidate?.let { c ->
        PurgeDialog(c, onConfirm = vm::confirmPurge, onDismiss = vm::cancelPurge)
    }
}

@Composable
private fun DeletedRow(s: DeletedStudentSummary, index: Int, count: Int, onRestore: () -> Unit, onPurge: () -> Unit) {
    Surface(
        shape = groupedShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(s.student.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    stringResource(
                        R.string.deleted_row_support,
                        formatDate(s.student.deletedAtMillis ?: 0L),
                        formatTaka(s.totalReceived),
                        s.paymentCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onRestore) { Text(stringResource(R.string.deleted_restore)) }
                TextButton(onClick = onPurge) {
                    Text(stringResource(R.string.deleted_purge), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/**
 * The one irreversible action. It removes the student AND every payment they made, so that income disappears from
 * Home, all reports and future backups. Requires typing a word, like the "Forgot PIN" reset.
 */
@Composable
private fun PurgeDialog(c: DeletedStudentSummary, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var typed by remember(c.student.id) { mutableStateOf("") }
    val word = stringResource(R.string.purge_word)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.purge_title, c.student.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.purge_body, formatTaka(c.totalReceived), c.paymentCount))
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.purge_type, word)) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = typed.trim() == word) {
                Text(stringResource(R.string.purge_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
