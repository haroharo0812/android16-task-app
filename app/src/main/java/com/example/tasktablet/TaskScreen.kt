package com.example.tasktablet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 編集中の対象。null = 何も開いていない、NEW_ID = 新規作成。 */
private const val NEW_ID = -1L

/** この幅以上なら一覧と編集を左右に並べる(タブレット横向き想定)。 */
private val TWO_PANE_MIN_WIDTH = 720.dp

private val dateFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskApp(vm: TaskViewModel = viewModel()) {
    val tasks by vm.tasks.collectAsState()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.ACTIVE) }
    var query by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val summary = TaskLogic.summary(tasks, today)
    val visible = TaskLogic.visible(tasks, filter, query)
    val editing = editingId?.let { id -> tasks.firstOrNull { it.id == id } }

    fun deleteWithUndo(task: Task) {
        vm.delete(task.id)
        if (editingId == task.id) editingId = null
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("「${task.title}」を削除しました", "元に戻す", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restore(task)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("タスク管理", fontWeight = FontWeight.Bold) },
                actions = {
                    SummaryChip("未完了 ${summary.active}")
                    if (summary.overdue > 0) SummaryChip("期限切れ ${summary.overdue}", MaterialTheme.colorScheme.error)
                    TextButton(onClick = { confirmClear = true }, enabled = summary.done > 0) { Text("完了を一括削除") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingId = NEW_ID },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("新しいタスク") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val twoPane = maxWidth >= TWO_PANE_MIN_WIDTH
            val list: @Composable (Modifier) -> Unit = { m ->
                TaskListPane(
                    modifier = m,
                    tasks = visible,
                    totalCount = tasks.size,
                    filter = filter,
                    onFilter = { filter = it },
                    query = query,
                    onQuery = { query = it },
                    selectedId = editingId,
                    today = today,
                    onOpen = { editingId = it.id },
                    onToggle = { vm.toggle(it.id) },
                    onDelete = { deleteWithUndo(it) },
                )
            }
            val onSave: (Task?, String, String, Priority, LocalDate?) -> Unit = { original, title, note, priority, due ->
                if (original == null) vm.add(title, note, priority, due)
                else vm.update(original.copy(title = title, note = note, priority = priority, due = due))
                editingId = null
            }

            if (twoPane) {
                Row(Modifier.fillMaxSize()) {
                    list(Modifier.weight(1f).fillMaxHeight())
                    Surface(
                        modifier = Modifier.width(420.dp).fillMaxHeight().padding(12.dp),
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.large,
                    ) {
                        if (editingId == null || (editingId != NEW_ID && editing == null)) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("左の一覧からタスクを選ぶか、\n「新しいタスク」で追加します。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            TaskEditor(
                                original = editing,
                                onSave = onSave,
                                onCancel = { editingId = null },
                                onDelete = editing?.let { t -> { deleteWithUndo(t) } },
                            )
                        }
                    }
                }
            } else {
                list(Modifier.fillMaxSize())
                if (editingId == NEW_ID || editing != null) {
                    Dialog(onDismissRequest = { editingId = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                        Surface(Modifier.fillMaxWidth(0.92f).imePadding(), shape = MaterialTheme.shapes.extraLarge) {
                            TaskEditor(
                                original = editing,
                                onSave = onSave,
                                onCancel = { editingId = null },
                                onDelete = editing?.let { t -> { deleteWithUndo(t) } },
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("完了済みを削除") },
            text = { Text("完了済みのタスク ${summary.done} 件を削除します。元に戻せません。") },
            confirmButton = { TextButton(onClick = { vm.clearDone(); confirmClear = false }) { Text("削除する") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("やめる") } },
        )
    }
}

@Composable
private fun SummaryChip(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    AssistChip(
        onClick = {},
        label = { Text(text, color = color) },
        border = BorderStroke(1.dp, color),
        modifier = Modifier.padding(end = 6.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskListPane(
    modifier: Modifier,
    tasks: List<Task>,
    totalCount: Int,
    filter: TaskFilter,
    onFilter: (TaskFilter) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    selectedId: Long?,
    today: LocalDate,
    onOpen: (Task) -> Unit,
    onToggle: (Task) -> Unit,
    onDelete: (Task) -> Unit,
) {
    Column(modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("検索(件名・メモ)") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, "検索を消す") }
                },
            )
            SingleChoiceSegmentedButtonRow {
                TaskFilter.entries.forEachIndexed { i, f ->
                    SegmentedButton(
                        selected = filter == f,
                        onClick = { onFilter(f) },
                        shape = SegmentedButtonDefaults.itemShape(i, TaskFilter.entries.size),
                    ) { Text(f.label) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (totalCount == 0) "タスクはまだありません。\n右下の「新しいタスク」から追加します。" else "条件に合うタスクはありません。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tasks, key = { it.id }) { t ->
                    TaskRow(t, t.id == selectedId, today, { onOpen(t) }, { onToggle(t) }, { onDelete(t) })
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: Task, selected: Boolean, today: LocalDate, onOpen: () -> Unit, onToggle: () -> Unit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = if (selected) cs.secondaryContainer else cs.surfaceContainerLow),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            PriorityBadge(task.priority)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) cs.onSurfaceVariant else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.note.isNotBlank()) {
                    Text(task.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            task.due?.let { due ->
                val (label, color) = when {
                    TaskLogic.isOverdue(task, today) -> "期限切れ ${due.format(dateFormat)}" to cs.error
                    TaskLogic.isDueToday(task, today) -> "今日まで" to cs.tertiary
                    else -> due.format(dateFormat) to cs.onSurfaceVariant
                }
                Text(label, color = color, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp))
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "削除") }
        }
    }
}

@Composable
private fun PriorityBadge(p: Priority) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (p) {
        Priority.HIGH -> cs.errorContainer to cs.onErrorContainer
        Priority.MEDIUM -> cs.primaryContainer to cs.onPrimaryContainer
        Priority.LOW -> cs.surfaceVariant to cs.onSurfaceVariant
    }
    Surface(color = bg, shape = MaterialTheme.shapes.small) {
        Text(p.label, color = fg, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditor(
    original: Task?,
    onSave: (Task?, String, String, Priority, LocalDate?) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    // 開く対象が変わったら入力欄を作り直す
    val key = original?.id ?: NEW_ID
    var title by rememberSaveable(key) { mutableStateOf(original?.title ?: "") }
    var note by rememberSaveable(key) { mutableStateOf(original?.note ?: "") }
    var priority by rememberSaveable(key) { mutableStateOf(original?.priority ?: Priority.MEDIUM) }
    var dueEpochDay by rememberSaveable(key) { mutableStateOf(original?.due?.toEpochDay()) }
    var pickDate by remember { mutableStateOf(false) }
    val due = dueEpochDay?.let { LocalDate.ofEpochDay(it) }

    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (original == null) "新しいタスク" else "タスクを編集", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("件名(必須)") },
            singleLine = true,
            isError = title.isBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("メモ") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("優先度", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Priority.entries.forEach { p ->
                FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
            }
        }
        Text("期日", style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickDate = true }) {
                Icon(Icons.Filled.DateRange, null)
                Spacer(Modifier.width(6.dp))
                Text(due?.format(dateFormat) ?: "期日を選ぶ")
            }
            if (due != null) TextButton(onClick = { dueEpochDay = null }) { Text("期日なし") }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onDelete != null) TextButton(onClick = onDelete) { Text("削除", color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) { Text("閉じる") }
            Button(onClick = { onSave(original, title, note, priority, due) }, enabled = title.isNotBlank()) { Text("保存") }
        }
    }

    if (pickDate) {
        // DatePicker は UTC 0 時のミリ秒で日付を扱う
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (due ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        dueEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    pickDate = false
                }) { Text("決定") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("やめる") } },
        ) { DatePicker(state = state) }
    }
}
