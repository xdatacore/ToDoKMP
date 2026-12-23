package data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

@Serializable
private data class Tokens(val accessToken: String, val refreshToken: String)

class ApiFailure(val status: Int, val code: String? = null) : Exception()

class PlannerApi(
    private val origin: String = "https://api.xdatacore.com",
    private val client: HttpClient = HttpClient {
        followRedirects = false
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var tokens: Tokens? = null

    private suspend fun send(path: String, payload: String?, auth: Boolean = true, retry: Boolean = true): String {
        val response = client.request("$origin/api/$path") {
            method = if (payload == null) HttpMethod.Get else HttpMethod.Post
            if (auth) bearerAuth(tokens?.accessToken ?: throw ApiFailure(401))
            if (payload != null) {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        }
        val body = response.bodyAsText()
        if (response.status.isSuccess()) return body
        if (auth && retry && response.status.value == 401) {
            val refresh = json.encodeToString(mapOf("refreshToken" to tokens!!.refreshToken))
            tokens = json.decodeFromString<Tokens>(send("auth/refresh", refresh, auth = false))
            return send(path, payload, retry = false)
        }
        val error = runCatching { json.parseToJsonElement(body).jsonObject["code"]?.jsonPrimitive?.content }.getOrNull()
        throw ApiFailure(response.status.value, error)
    }

    suspend fun login(email: String, password: String) {
        val body = json.encodeToString(mapOf("email" to email.trim(), "password" to password, "language" to "es"))
        tokens = json.decodeFromString<Tokens>(send("auth/login", body, auth = false))
    }

    suspend fun logout() {
        val refresh = tokens?.refreshToken ?: return
        tokens = null
        send("auth/logout", json.encodeToString(mapOf("refreshToken" to refresh)), auth = false)
    }

    suspend fun deleteAccount(password: String): String {
        val response = send("me/delete", json.encodeToString(mapOf("currentPassword" to password)))
        tokens = null
        return json.parseToJsonElement(response).jsonObject.getValue("recoverableUntil").jsonPrimitive.content
    }

    suspend fun lists(): List<Board> = json.decodeFromString(send("me/lists", null))

    suspend fun create(title: String, kind: String, tasks: List<String>): Change =
        json.decodeFromString(send("me/lists", buildJsonObject {
            put("title", title.trim())
            put("kind", kind)
            put("items", json.encodeToJsonElement(tasks.map { Task(title = it) }))
        }.toString()))

    suspend fun join(code: String): Change =
        json.decodeFromString(send("me/lists/join", json.encodeToString(mapOf("code" to code.trim()))))

    suspend fun change(board: Board, action: String, task: Task? = null, title: String? = null, member: String? = null): Change =
        json.decodeFromString(send("me/lists/${board.id}", buildJsonObject {
            put("revision", board.revision)
            put("action", action)
            if (member != null) put("member", member)
            if (title != null) put("title", title.trim())
            if (task?.id != null) put("itemId", task.id)
            if (action == "add" || action == "edit") put("item", json.encodeToJsonElement(task))
        }.toString()))

    suspend fun block(board: Board, reason: String?, member: String): List<Board> =
        json.decodeFromString(send("me/lists/${board.id}/block", buildJsonObject {
            put("revision", board.revision)
            put("reason", reason)
            put("member", member)
        }.toString()))

    fun close() {
        tokens = null
        client.close()
    }
}
