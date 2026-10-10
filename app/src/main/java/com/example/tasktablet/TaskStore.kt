package com.example.tasktablet

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** タスクを JSON 文字列に変換する。保存形式を変えるときは version を上げる。 */
object TaskCodec {
    private const val VERSION = 1

    fun encode(tasks: List<Task>): String {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("note", t.note)
                    .put("priority", t.priority.name)
                    .put("due", t.due?.toString() ?: JSONObject.NULL)
                    .put("done", t.done)
                    .put("createdAt", t.createdAt)
            )
        }
        return JSONObject().put("version", VERSION).put("tasks", arr).toString(2)
    }

    /** 壊れた要素は読み飛ばし、読めたものだけ返す。 */
    fun decode(json: String): List<Task> {
        if (json.isBlank()) return emptyList()
        val arr = JSONObject(json).optJSONArray("tasks") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                Task(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    note = o.optString("note", ""),
                    priority = runCatching { Priority.valueOf(o.optString("priority")) }.getOrDefault(Priority.MEDIUM),
                    due = if (o.isNull("due")) null else LocalDate.parse(o.getString("due")),
                    done = o.optBoolean("done", false),
                    createdAt = o.optLong("createdAt", 0L),
                )
            }.getOrNull()
        }
    }
}

/** アプリ専用領域(filesDir)の tasks.json に保存する。書込みは一時ファイル経由で置き換える。 */
class TaskStore(dir: File) {
    private val file = File(dir, "tasks.json")

    fun load(): List<Task> =
        if (file.exists()) runCatching { TaskCodec.decode(file.readText()) }.getOrDefault(emptyList()) else emptyList()

    fun save(tasks: List<Task>) {
        val tmp = File(file.parentFile, "tasks.json.tmp")
        tmp.writeText(TaskCodec.encode(tasks))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}
