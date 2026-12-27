package xyz.arm202237.braintodo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * brain.db tasks 字段映射：id / title / status(open|done) / due(YYYY-MM-DD，可空)。
 * 服务端接口（默认 base = https://mcp.arm.202237.xyz/api/device-todo）：
 *   GET  /tasks?include_done=1
 *   POST /tasks                      {title, due?}
 *   POST /tasks/:id/complete
 *   POST /tasks/:id/reopen
 * 鉴权：Authorization: Bearer <设备令牌>（setup 页生成，服务端只存 hash）。
 */
data class TodoTask(
    val id: String,
    val title: String,
    val status: String,
    val due: String?
) {
    val isDone: Boolean get() = status == "done"
    val dueAt: String? get() = due
}

object TodoApi {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun buildRequest(context: Context, path: String): Request.Builder {
        val base = TokenStore.getBaseUrl(context)
        val token = TokenStore.getToken(context)
        val builder = Request.Builder().url("$base$path")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    fun parseTasks(jsonArrayStr: String): List<TodoTask> {
        return runCatching {
            val arr = JSONArray(jsonArrayStr)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                TodoTask(
                    id = obj.getString("id"),
                    title = obj.optString("title", obj.optString("text", "")),
                    status = obj.optString("status", "open"),
                    due = obj.optString("due", "").ifBlank { null }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun filterTodayTasks(tasks: List<TodoTask>): List<TodoTask> {
        val today = LocalDate.now()
        return tasks.filter { task ->
            val due = task.due?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
            when {
                due == null -> !task.isDone
                due <= today -> true
                else -> false
            }
        }.sortedWith(compareBy({ it.isDone }, { it.due ?: "9999-12-31" }))
    }

    suspend fun fetchAndCacheTasks(context: Context): Result<List<TodoTask>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = buildRequest(context, "/tasks?include_done=1").get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("HTTP ${res.code}")
                val body = res.body?.string() ?: "{}"
                val arr = JSONObject(body).optJSONArray("tasks") ?: JSONArray()
                TokenStore.saveCachedTasksJson(context, arr.toString())
                parseTasks(arr.toString())
            }
        }
    }

    suspend fun createTask(context: Context, title: String, due: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("title", title.trim())
                    val d = due?.take(10)
                    if (!d.isNullOrBlank()) put("due", d)
                }
                val req = buildRequest(context, "/tasks")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                }
                fetchAndCacheTasks(context)
                Unit
            }
        }

    /** nextStatus: "done" -> complete，其余（"open"/"todo"）-> reopen。 */
    suspend fun toggleTask(context: Context, taskId: String, nextStatus: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val action = if (nextStatus == "done") "complete" else "reopen"
                val id = URLEncoder.encode(taskId, "UTF-8")
                val req = buildRequest(context, "/tasks/$id/$action")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                }
                fetchAndCacheTasks(context)
                Unit
            }
        }

    /** 无 SSE：前台每 60 秒轮询一次，内容变化时回调刷新。 */
    suspend fun listenSseEvents(context: Context, onEvent: suspend () -> Unit) = withContext(Dispatchers.IO) {
        var last = TokenStore.getCachedTasksJson(context)
        while (coroutineContext.isActive) {
            delay(60_000)
            val r = fetchAndCacheTasks(context)
            if (r.isSuccess) {
                val now = TokenStore.getCachedTasksJson(context)
                if (now != last) {
                    last = now
                    onEvent()
                }
            }
        }
    }
}
