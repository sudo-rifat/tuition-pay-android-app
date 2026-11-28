package com.studentpay.manager.ui.home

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.studentpay.manager.R
import com.studentpay.manager.data.StudentPayRepository
import com.studentpay.manager.domain.Outstanding
import com.studentpay.manager.domain.OutstandingSummary
import com.studentpay.manager.domain.StudentOutstanding
import com.studentpay.manager.ui.appViewModel
import com.studentpay.manager.ui.components.AppTopBar
import com.studentpay.manager.ui.components.EmptyState
import com.studentpay.manager.ui.components.groupedShape
import com.studentpay.manager.ui.formatTaka
import com.studentpay.manager.ui.shortLabel
import com.studentpay.manager.ui.todayPeriod
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OutstandingUiState(
    val isLoading: Boolean = true,
    val summary: OutstandingSummary = OutstandingSummary(emptyList(), 0, 0L),
)

class OutstandingViewModel(repository: StudentPayRepository) : ViewModel() {
    val uiState: StateFlow<OutstandingUiState> =
        combine(repository.observeStudents(), repository.observeAllPayments()) { students, payments ->
            OutstandingUiState(false, Outstanding.compute(students, payments, todayPeriod()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OutstandingUiState())
}

/** Who still owes what: every student with unpaid months since their billing start, biggest amount first. */
@Composable
fun OutstandingScreen(onBack: () -> Unit, onOpenStudent: (Long) -> Unit) {
    val vm = appViewModel { OutstandingViewModel(it.repository) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar(stringResource(R.string.outstanding_title), onBack = onBack) }) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.summary.students.isEmpty() -> EmptyState(
                title = stringResource(R.string.outstanding_none_title),
                body = stringResource(R.string.outstanding_none_body),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "total") {
                    Column(Modifier.padding(bottom = 12.dp)) {
                        Text(
                            formatTaka(state.summary.totalAmount),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.home_outstanding_detail, state.summary.totalMonths, state.summary.students.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.detail_outstanding_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                itemsIndexed(state.summary.students, key = { _, s -> s.student.id }) { index, s ->
                    OutstandingRow(s, index, state.summary.students.size, onClick = { onOpenStudent(s.student.id) })
                }
            }
        }
    }
}

@Composable
private fun OutstandingRow(s: StudentOutstanding, index: Int, count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = groupedShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(s.student.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                val shown = s.months.take(6).joinToString(", ") { it.shortLabel() }
                val more = s.months.size - 6
                Text(
                    if (more > 0) stringResource(R.string.detail_outstanding_more, shown, more) else shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatTaka(s.amount), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    stringResource(R.string.outstanding_months, s.months.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
