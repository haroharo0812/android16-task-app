package com.example.tasktablet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskLogicTest {
    private val today = LocalDate.of(2026, 10, 11)

    private val tasks = listOf(
        Task(1, "牛乳を買う", priority = Priority.LOW, createdAt = 1),
        Task(2, "見積書を送る", "A社へ", Priority.HIGH, today.plusDays(3), createdAt = 2),
        Task(3, "請求書の確認", priority = Priority.HIGH, due = today.minusDays(1), createdAt = 3),
        Task(4, "会議資料", priority = Priority.MEDIUM, due = today, done = true, createdAt = 4),
        Task(5, "電話をかける", priority = Priority.HIGH, createdAt = 5),
    )

    @Test fun 未完了が先_優先度_期日_作成順で並ぶ() {
        assertEquals(listOf(3L, 2L, 5L, 1L, 4L), TaskLogic.visible(tasks, TaskFilter.ALL).map { it.id })
    }

    @Test fun 絞り込み() {
        assertEquals(listOf(3L, 2L, 5L, 1L), TaskLogic.visible(tasks, TaskFilter.ACTIVE).map { it.id })
        assertEquals(listOf(4L), TaskLogic.visible(tasks, TaskFilter.DONE).map { it.id })
    }

    @Test fun 検索は件名とメモの両方を見る() {
        assertEquals(listOf(2L), TaskLogic.visible(tasks, TaskFilter.ALL, " a社 ").map { it.id })
        assertEquals(listOf(3L), TaskLogic.visible(tasks, TaskFilter.ALL, "請求").map { it.id })
        assertEquals(5, TaskLogic.visible(tasks, TaskFilter.ALL, "   ").size)
    }

    @Test fun 期限切れと今日() {
        assertTrue(TaskLogic.isOverdue(tasks[2], today))
        assertFalse(TaskLogic.isOverdue(tasks[1], today))
        assertFalse("完了済みは期限切れ扱いしない", TaskLogic.isOverdue(tasks[3].copy(due = today.minusDays(5)), today))
        assertFalse(TaskLogic.isDueToday(tasks[3], today))
        assertTrue(TaskLogic.isDueToday(tasks[3].copy(done = false), today))
    }

    @Test fun 集計() {
        assertEquals(TaskLogic.Summary(total = 5, active = 4, done = 1, overdue = 1), TaskLogic.summary(tasks, today))
    }

    @Test fun 次のID() {
        assertEquals(1L, TaskLogic.nextId(emptyList()))
        assertEquals(6L, TaskLogic.nextId(tasks))
    }
}
