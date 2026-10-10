package com.example.tasktablet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class TaskCodecTest {
    @get:Rule val tmp = TemporaryFolder()

    private val sample = listOf(
        Task(1, "件名\"引用\"", "改行\nあり", Priority.HIGH, LocalDate.of(2026, 12, 31), false, 100),
        Task(2, "期日なし", priority = Priority.LOW, done = true, createdAt = 200),
    )

    @Test fun 往復しても同じ() {
        assertEquals(sample, TaskCodec.decode(TaskCodec.encode(sample)))
    }

    @Test fun 空や壊れた要素は読み飛ばす() {
        assertTrue(TaskCodec.decode("").isEmpty())
        val json = """{"version":1,"tasks":[{"id":1,"title":"OK","priority":"???"},{"title":"IDなし"},{"id":3,"title":"日付不正","due":"2026-99-99"}]}"""
        val r = TaskCodec.decode(json)
        assertEquals(1, r.size)
        assertEquals(Priority.MEDIUM, r[0].priority)
    }

    @Test fun ファイルへ保存して読み戻す() {
        val store = TaskStore(tmp.root)
        assertTrue(store.load().isEmpty())
        store.save(sample)
        store.save(sample.take(1))
        assertEquals(sample.take(1), TaskStore(tmp.root).load())
    }
}
