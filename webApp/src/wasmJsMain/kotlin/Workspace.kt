import data.Board
import data.Task

val views by lazy { mapOf("today" to t("Hoy","Today"), "later" to t("Próximas","Upcoming"),
    "star" to t("Favoritas","Favorites"), "mine" to t("Mis tareas","Assigned to me")) }
val create get() = t("Nueva lista","New list")
val join get() = t("Unirme con código","Join with code")
val files get() = t("Importar y exportar","Import and export")
val dismiss get() = t("Cerrar","Close")
val retention get() = selected ?: boards.filter { soon(it.expiresAt.orEmpty()) }.minByOrNull { it.expiresAt.orEmpty() }

private fun navigation() = buildString {
    fun link(id: String, contents: String) = button("go", contents, id, attrs = """aria-current="${view == id}"""")
    views.forEach { (id,label) -> append(link(id, icon(id) + label)) }
    append("""<hr><div class="lists">${icon("tasks")}${t("Mis listas","My lists")}${tool("modal",create,"add","new")}</div>""")
    boards.sortedBy { it.shared }.forEach { b ->
        if (b.shared && b.id == boards.firstOrNull { it.shared }?.id)
            append("""<div class="lists">${icon("group")}${t("Compartidas","Shared lists")}</div>""")
        val people = if (b.shared) """<small>${b.companions.html()}</small>""" else ""
        append(link(b.id, """<i class="${b.kind.html()}"></i>${icon(b.kind)}<span>${b.title.html()}$people</span>${if (b.shared) icon("group") else ""}"""))
    }
    append("<hr>" + button("modal",icon("group")+join,"join") + button("modal",icon("files")+files,"files"))
}

private fun keep(b: Board): String {
    val expires = b.expiresAt ?: return ""
    return """<section class="keep"><div>
      <strong>${if (selected == null) b.title.html()+" · " else ""}${t("Plan gratis","Free plan")}</strong>
      <p>${t("Se elimina por inactividad a partir del ","Inactive list expires on or after ")}${expires.take(10).html()}.
      ${t("Editar o renovar reinicia los tres meses.","Edit or renew to restart the three months.")}</p></div>
      ${button("renew", t("Renovar","Renew"), b.id)}${button("modal", t("Exportar","Export"), "files")}</section>"""
}

private fun composer(): String {
    val add = t("Añadir tarea","Add task")
    if (search) return """<input type="search" class="search" id="q" aria-label="${t("Buscar","Search")}" placeholder="${t("Buscar en todas las listas","Search all lists")}">"""
    if (boards.isEmpty()) return if (!loaded) "" else """
      <div class="empty"><h2>${t("Crea tu primera lista","Create your first list")}</h2>
      <p>${t("Empieza en blanco o usa una plantilla para compras, viajes, casa o planes en pareja.","Start from scratch or use a shopping, travel, home or couples template.")}</p>
      ${button("modal",icon("add")+create,"new","primary")}${button("modal",icon("group")+join,"join")}</div>"""
    val default = boards.find { it.owner && !it.shared }?.id.orEmpty()
    val options = boards.joinToString("") {
        option(it.id,it.title + if (it.shared) " · " + it.companions.ifBlank { t("Compartida","Shared") } else "",default)
    }
    val choose = if (selected != null) "" else """<label>${t("Guardar en","Save in")}
      <select required id="destination" aria-label="${t("Lista","List")}">
      <option value="" disabled ${if (default.isEmpty()) "selected" else ""}>${t("Elige una lista","Choose list")}</option>$options</select></label>"""
    return """<form id="compose" class="composer" data-action="add"><div>${icon("add")}
      <input id="draft" placeholder="$add" aria-label="$add" required maxlength="200" autocomplete="off">
      <button class="primary" aria-label="$add">${icon("arrow")}</button></div>$choose</form>"""
}

private fun row(board: Board, task: Task, day: String): String {
    val key = board.id + "/" + task.id
    val meta = listOfNotNull(task.quantity,task.notes,task.assignee?.let {
        if (it == board.myRole) t("Yo","Me") else board.label(it).takeIf { board.members.isNotEmpty() } ?: t("Participante","Participant") },
        when(task.repeatDays) { 1 -> t("Diaria","Daily"); 7 -> t("Semanal","Weekly"); else -> null }
    ).filter { it.isNotBlank() }.joinToString(" · ").html()
    val due = task.due?.let {
        val css = if (it < day && !task.completed) "late" else ""
        """<small class="$css">${it.html()}</small>"""
    }.orEmpty()
    val tick = button("toggle", "<i>"+(if (task.completed) icon("check") else "")+"</i>", key, "tick",
        """role="checkbox" aria-checked="${task.completed}" aria-label="${task.title.html()}"""")
    val taskButton = button("edit","<strong>${task.title.html()}</strong><small>$meta</small>$due",key,"task")
    val tag = button("go",icon(board.kind)+"<span>${board.title.html()}</span>",board.id,"tag "+board.kind.html())
    val star = button("star",icon("star"),key,"star",
        """aria-pressed="${task.favorite}" aria-label="${t("Favorita","Favorite")} · ${task.title.html()}"""")
    return "<li>$tick$taskButton$tag$star"+tool("edit",t("Editar","Edit")+" · "+task.title,"more",key)+"</li>"
}

fun results(query: String = ""): String {
    val day = date(0)
    val term = normalize(query.trim())
    val rows = boards.flatMap { board -> board.items.filter { item ->
        if (term.isNotEmpty()) normalize("${item.title} ${item.notes} ${item.quantity} ${board.title}").contains(term)
        else when (view) {
            "today" -> item.due != null && item.due <= day
            "later" -> item.due != null && item.due > day
            "star" -> item.favorite
            "mine" -> item.assignee == board.myRole
            else -> board.id == view
        }
    }.map { board to it } }.sortedWith(compareBy<Pair<Board,Task>> { it.second.due ?: "9999-12-31" }
        .thenByDescending { it.second.favorite })
    val (done, open) = rows.partition { it.second.completed }
    fun list(values: List<Pair<Board,Task>>) = values.joinToString("") { row(it.first,it.second,day) }
    return buildString {
        if (open.isNotEmpty()) append("<ul>${list(open)}</ul>")
        if (rows.isEmpty() && boards.isNotEmpty()) {
            val message = when {
                search -> t("Sin resultados","No results")
                view == "today" -> t("No hay tareas con fecha de hoy ni atrasadas.","No tasks due today or overdue.")
                else -> t("Aquí todavía no hay tareas.","No tasks here yet.")
            }
            append("""<p class="quiet">$message</p>""")
        }
        if (done.isNotEmpty()) append("""<details><summary>${t("Completadas","Completed")} (${done.size})</summary><ul class="done">${list(done)}</ul></details>""")
    }
}

fun workspace() {
    val title = selected?.title?.html() ?: views[view].orEmpty()
    val subtitle = selected?.let {
        (if (it.shared) it.companions.html().ifBlank { t("Compartida","Shared") } else t("Privada","Private")) + " · " +
            it.items.count { x -> x.completed } + " / " + it.items.size
    } ?: prettyDay(lang)
    val manage = if (selected == null) "" else button("modal",icon("group")+t("Gestionar y compartir","Manage and share"),"manage","share")
    put("root", """
      <div class="app"><div class="mobile">${tool("drawer",t("Menú","Menu"),"menu","1")}$brand$language</div>
      <button hidden type="button" class="backdrop" data-action="drawer" aria-label="$dismiss"></button>
      <aside><header>$brand${tool("drawer",dismiss,"close",css="dismiss")}</header><nav>${navigation()}</nav>
      <div class="profile"><a href="$portal/account" title="${t("Gestionar o eliminar mi cuenta","Manage or delete my account")}">
      ${icon("mine")}<span>${displayName.html()}<small>${email.html()}</small></span></a>
      ${tool("logout",t("Cerrar sesión","Sign out"),"logout")}</div></aside>
      <main class="desk"><div class="banner"><div><h1>$title</h1><p>$subtitle</p></div>$language</div>
      <section class="pad"><div class="actions">$manage
      ${tool("find",t("Buscar en todas las listas","Search all lists"),if (search) "close" else "search")}
      ${tool("refresh",t("Actualizar","Refresh"),"refresh")}</div>
      ${retention?.let(::keep).orEmpty()}<p role="alert" id="error"></p>
      <p role="status" id="status">${if (loaded) "" else t("Sincronizando…","Syncing…")}</p>
      ${composer()}<fieldset id="results">${results()}</fieldset></section></main></div>""")
}
