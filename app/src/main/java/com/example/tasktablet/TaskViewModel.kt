package com.example.tasktablet

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class TaskViewModel(app: Application) : AndroidViewModel(app) {

    private val store = TaskStore(app.filesDir)

    // 保存は 1 本ずつ順番に行い、古い内容で上書きされないようにする
    private val saveDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    init {
        viewModelScope.launch {
            _tasks.value = withContext(Dispatchers.IO) { store.load() }
        }
    }

    fun add(title: String, note: String, priority: Priority, due: LocalDate?): Long {
        val id = TaskLogic.nextId(_tasks.value)
        mutate { it + Task(id, title.trim(), note.trim(), priority, due, false, System.currentTimeMillis()) }
        return id
    }

    fun update(task: Task) = mutate { list -> list.map { if (it.id == task.id) task.copy(title = task.title.trim(), note = task.note.trim()) else it } }

    fun toggle(id: Long) = mutate { list -> list.map { if (it.id == id) it.copy(done = !it.done) else it } }

    fun delete(id: Long) = mutate { list -> list.filterNot { it.id == id } }

    /** 削除の取り消し用。 */
    fun restore(task: Task) = mutate { list -> if (list.any { it.id == task.id }) list else list + task }

    fun clearDone() = mutate { list -> list.filterNot { it.done } }

    private fun mutate(change: (List<Task>) -> List<Task>) {
        _tasks.update(change)
        val snapshot = _tasks.value
        viewModelScope.launch(saveDispatcher) { store.save(snapshot) }
    }
}
