import data.Board
import data.Task
import kotlinx.serialization.json.*

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
val lang by lazy { read("lang") }
fun t(es: String, en: String) = if (lang == "es") es else en
fun String.html() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&#39;")
fun String.field(key: String) = runCatching {
    json.parseToJsonElement(this).jsonObject[key]?.jsonPrimitive?.contentOrNull
}.getOrNull().orEmpty()

var boards = listOf<Board>()
var view = "today"
val selected get() = boards.find { it.id == view }
var displayName = ""
var email = ""
var search = false
var loaded = false
var busy = false
var access = ""
private val offline get() = t("No se pudo conectar. Inténtalo de nuevo.", "Connection failed. Try again.")
fun error(message: String) = put(if (modal.isEmpty()) "error" else "problem", message)
fun ready() { busy = false; put("busy", "false") }

fun signOut() {
    access = ""
    loaded = false
    boards = emptyList()
    displayName = ""
    email = ""
    view = "today"
    search = false
    put("hint", "")
    close()
    loginPage()
}

private fun accept(body: String) {
    access = body.field("accessToken")
    check(access.isNotEmpty())
    put("hint", "1")
}

// Serialize UI operations and retry an authenticated request at most once.
fun request(path: String, body: String = "", retry: Boolean = true, success: (String) -> Unit) {
    busy = true
    put("busy", "true")
    val auth = path.startsWith("auth/")
    send(path, body, if (auth) "" else access) { status, response ->
        ready()
        try {
            when {
                status in 200..299 -> {
                    if (path in listOf("auth/login", "auth/verify-email", "auth/refresh")) accept(response)
                    success(response)
                }
                status == 401 && !auth && retry -> request("auth/refresh", "{}") { request(path, body, false, success) }
                status == 401 && (path == "auth/refresh" || !auth) -> {
                    signOut()
                    error(t("Vuelve a iniciar sesión para continuar.", "Please sign in again."))
                }
                response.field("code") == "email-not-verified" -> loginPage("verify")
                status == 429 -> error(t("Espera unos minutos antes de volver a intentar.", "Wait a few minutes and try again."))
                status == 0 || status >= 500 -> error(offline)
                path == "auth/login" -> error(t("Revisa el correo y la contraseña.", "Check your email and password."))
                path == "auth/verify-email" -> error(t("Código inválido o vencido.", "Invalid or expired code."))
                path == "me/lists/join" -> error(t("Código inválido o vencido.", "Invalid or expired code."))
                status in listOf(404, 409) && !auth -> {
                    close()
                    load(t("La lista cambió. Revisa la última versión.", "List changed. Review the latest version."))
                }
                else -> error(t("Revisa los datos y los límites permitidos.", "Check your details and the allowed limits."))
            }
        } catch (_: Exception) { error(t("No se pudo leer la respuesta.", "Could not read the response.")) }
    }
}

fun load(message: String = "") {
    request("me/lists") {
        boards = json.decodeFromString(it)
        loaded = true
        if (selected == null && view !in views) view = "today"
        workspace()
        put("status", message)
        if (read("files") == "1") {
            put("files", "")
            show("files")
        }
    }
}

fun start() {
    request("me") {
        displayName = it.field("displayName")
        email = it.field("email")
        workspace()
        load()
    }
}

fun change(action: String, board: Board, task: Task? = null, title: String? = null, member: String? = null) {
    save("me/lists/${board.id}", buildJsonObject {
        put("revision", board.revision)
        put("action", action)
        if (member != null) put("member", member)
        if (title != null) put("title", title)
        if (task?.id != null) put("itemId", task.id)
        if (action == "add" || action == "edit") put("item", json.encodeToJsonElement(task))
    }.toString(), board)
}

fun save(path: String, payload: String, original: Board? = null) {
    request(path, payload) { body ->
        val result = json.decodeFromString<data.Change>(body)
        val board = result.list
        boards = when {
            board == null -> boards.filterNot { it.id == original?.id }
            boards.any { it.id == board.id } -> boards.map { if (it.id == board.id) board else it }
            else -> boards + board
        }
        if (board != null && original == null) { view = board.id; search = false }
        if (selected == null && view !in views) view = "today"
        close()
        workspace()
        if (result.code != null) show("code", result.code)
    }
}

fun dispatch(action: String, value: String) {
    if (busy && action != "showPassword") return
    when (action) {
        "sync" -> if (loaded && modal.isEmpty() && (value != "timer" ||
            boards.any { it.shared || active(it.inviteUntil.orEmpty()) })) load()
        "logout" -> request("auth/logout", "{}") { signOut() }
        "refresh" -> if (access.isEmpty()) request("auth/refresh", "{}") { start() } else load(t("Todo al día", "Up to date"))
        "escape" -> { put("drawer", ""); if (search) { search = false; workspace() } }
        "drawer" -> put("drawer", value)
        "go" -> { view = value; search = false; workspace() }
        "find" -> { search = !search; workspace(); if (search) put("focus", "q") }
        "search" -> put("results", results(value))
        "add" -> {
            val board = selected ?: boards.find { it.id == read("destination") } ?: return
            val title = read("draft").trim()
            if (title.isNotEmpty()) change("add", board, Task(title = title,
                due = when (view) { "today" -> date(0); "later" -> date(1); else -> null },
                favorite = view == "star", assignee = if (view == "mine") board.myRole else null))
        }
        "toggle", "star", "edit" -> {
            val board = boards.find { it.id == value.substringBefore('/') } ?: return
            val task = board.items.find { it.id == value.substringAfter('/') } ?: return
            if (action == "edit") { target = board; editing = task; show("edit") }
            else change(action, board, task)
        }
        "renew" -> boards.find { it.id == value }?.let { change("renew", it) }
        "modal" -> { if (modal.isEmpty()) target = selected; show(value) }
        "close" -> close()
        else -> if (access.isEmpty()) accountAction(action, value) else dialogAction(action, value)
    }
}

fun main() {
    mount(::dispatch)
    put("title", "ToDoKMP · " + t("Tu día, en orden", "Your day, organized"))
    loginPage()
    if (read("hint") == "1") request("auth/refresh", "{}") { start() }
}
