package com.example.tasktablet

import java.time.LocalDate

enum class Priority(val label: String, val rank: Int) {
    HIGH("高", 0),
    MEDIUM("中", 1),
    LOW("低", 2),
}

enum class TaskFilter(val label: String) {
    ALL("すべて"),
    ACTIVE("未完了"),
    DONE("完了"),
}

data class Task(
    val id: Long,
    val title: String,
    val note: String = "",
    val priority: Priority = Priority.MEDIUM,
    val due: LocalDate? = null,
    val done: Boolean = false,
    val createdAt: Long = 0L,
)

/** 画面に依存しない計算をまとめたもの(ユニットテスト対象)。 */
object TaskLogic {

    /** 未完了→優先度→期日(なしは最後)→作成順 で並べ、絞り込みと検索を適用する。 */
    fun visible(tasks: List<Task>, filter: TaskFilter, query: String = ""): List<Task> {
        val q = query.trim()
        return tasks
            .filter {
                when (filter) {
                    TaskFilter.ALL -> true
                    TaskFilter.ACTIVE -> !it.done
                    TaskFilter.DONE -> it.done
                }
            }
            .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.note.contains(q, ignoreCase = true) }
            .sortedWith(
                compareBy<Task> { it.done }
                    .thenBy { it.priority.rank }
                    .thenBy { it.due ?: LocalDate.MAX }
                    .thenBy { it.createdAt }
            )
    }

    fun isOverdue(task: Task, today: LocalDate): Boolean =
        !task.done && task.due != null && task.due.isBefore(today)

    fun isDueToday(task: Task, today: LocalDate): Boolean =
        !task.done && task.due == today

    data class Summary(val total: Int, val active: Int, val done: Int, val overdue: Int)

    fun summary(tasks: List<Task>, today: LocalDate) = Summary(
        total = tasks.size,
        active = tasks.count { !it.done },
        done = tasks.count { it.done },
        overdue = tasks.count { isOverdue(it, today) },
    )

    fun nextId(tasks: List<Task>): Long = (tasks.maxOfOrNull { it.id } ?: 0L) + 1
}
