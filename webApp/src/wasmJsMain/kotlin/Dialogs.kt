import data.Board
import data.Task
import domain.Template
import domain.templates
import domain.validDue
import kotlinx.serialization.json.*

var modal = ""
var target: Board? = null
var editing: Task? = null
private var invitation = ""
private var member = ""
private var kind = "tasks"
private val choices by lazy { if (lang == "es") templates else listOf(
    Template("tasks","Tasks"), Template("shopping","Shopping",listOf("Fruit and veg","Bread","Milk","Coffee")),
    Template("travel","Trip",listOf("Check documents","Book transport","Confirm accommodation","Pack bags","Download maps")),
    Template("home","Home",listOf("Plan meals","Do laundry","Water plants","Pay bills")),
    Template("couple","Together",listOf("Choose a date","Review budget","Plan a getaway"))
) }
private val template get() = choices.first { it.key == kind }
private val rename get() = t("Cambiar nombre","Rename")
private val delete get() = t("Eliminar lista","Delete list")
private val block get() = t("Bloquear o denunciar","Block or report")
private val remove get() = t("Eliminar tarea","Delete task")
private val disconnect get() = when {
    target?.owner == false -> t("Salir de la lista","Leave list")
    target?.shared == true -> t("Retirar acceso","Revoke access")
    else -> t("Cancelar invitación","Cancel invitation")
}

fun close() {
    modal = ""
    member = ""
    target = null
    editing = null
    invitation = ""
    incoming = emptyList()
    put("dialog","")
}

fun form(content: String, submit: String = t("Guardar","Save"), action: String = "submit") =
    """<form data-action="$action">$content<button class="primary">$submit</button></form>"""
fun input(id: String, label: String, value: String = "", max: Int = 100, attrs: String = "required") =
    """<label>$label<input id="$id" name="$id" maxlength="$max" value="${value.html()}" autocomplete="off" $attrs></label>"""
fun select(id: String, label: String, options: String) =
    """<label>$label<select id="$id" name="$id">$options</select></label>"""

private fun manage(b: Board) = buildString {
    if (b.owner) {
        append(button("modal",rename,"rename"))
        if (b.canInvite) {
            append("<p>"+t("Cada código permite que una persona se una a esta lista, vea los nombres y pueda leer, editar y borrar tareas. Un código nuevo sustituye al pendiente.",
                "A code lets one person see names and read, edit and delete tasks on this list. A new code replaces the pending one.")+"</p>")
            append(button("invite",t("Generar código","Generate code"),css="primary"))
        }
    }
    if (b.owner && b.inviteUntil != null) append(button("cancelInvite",t("Cancelar invitación","Cancel invitation")))
    b.others.forEach { person ->
        val name = b.label(person.slot).html()
        val role = if (person.slot == "owner") t(" · Titular"," · Owner") else ""
        append("""<div class="participant"><strong>$name$role</strong>""")
        if (b.owner) append(button("revoke",t("Retirar acceso","Revoke access"),person.slot))
        append(button("blockMember",block,person.slot))
        append("</div>")
    }
    if (b.shared) {
        append("""<a href="$portal#contact">${t("Ayuda o denunciar abuso","Help or report abuse")}</a>""")
    }
    if (!b.owner) append(button("modal",disconnect,"disconnect"))
    if (b.owner) append(button("modal",delete,"delete","late"))
}

private fun edit(b: Board, task: Task) = form(buildString {
    append(input("title",t("Tarea","Task"),task.title,200))
    append(input("quantity",t("Cantidad","Quantity"),task.quantity,40,""))
    append("""<label>${t("Notas","Notes")}<textarea id="notes" name="notes" maxlength="2000">${task.notes.html()}</textarea></label>""")
    append(input("due",t("Fecha","Date"),task.due.orEmpty(),10,"""type="date" min="0001-01-01" max="9999-12-31""""))
    append(select("repeat",t("Repetir al completar","Repeat on completion"), listOf("0" to t("Nunca","Never"),
        "1" to t("Diaria","Daily"), "7" to t("Semanal","Weekly")).joinToString("") { option(it.first,it.second,task.repeatDays.toString()) }))
    val who = task.assignee.orEmpty()
    append(select("assignee",t("Responsable","Assigned to"),option("",t("Sin asignar","Unassigned"),who)+
        option(b.myRole,t("Yo","Me"),who)+ b.others.joinToString("") { option(it.slot,b.label(it.slot),who) }))
}) + button("modal",remove,"remove","late")

fun show(next: String, code: String = "") {
    put("drawer","")
    modal = next
    invitation = code
    val b = target
    val name = t("Nombre","Name")
    val (heading, body) = when (next) {
        "new" -> {
            kind = "tasks"
            create to form(select("kind",t("Plantilla","Template"),choices.joinToString("") { option(it.key,it.label) }) +
                """<div id="seeds"></div>""" + input("name",name))
        }
        "join" -> join to form("<p>"+t("Los participantes verán tu nombre. Todos podrán leer, editar y borrar las tareas de esta lista.",
            "Participants will see your name. Everyone on the list can read, edit and delete tasks.")+"</p>"+ input("name",t("Código","Code")))
        "rename" -> rename to form(input("name",name,b!!.title))
        "manage" -> b!!.title.html() to manage(b)
        "edit" -> t("Editar tarea","Edit task") to edit(b!!,editing!!)
        "code" -> t("Invitación privada","Private invitation") to
            ("<p>"+t("Envía este código en privado. Funciona una vez durante 24 horas.","Send this code privately. It works once within 24 hours.")+
                "</p><code>${code.html()}</code>"+button("copy",t("Copiar código","Copy code"),css="primary"))
        "revoke" -> disconnect to form("<p>"+b!!.label(member).html()+t(
            " perderá el acceso solo a esta lista. Sus tareas quedarán sin asignar y el código pendiente se cancelará.",
            " will lose access only to this list. Their tasks will be unassigned and the pending invitation cancelled.")+"</p>",t("Confirmar","Confirm"))
        "block" -> (block+" · "+b!!.label(member).html()) to form("<p>"+t("Esta persona perderá acceso a tus listas. Saldrás de las demás listas que compartan y no podrán volver a compartir.",
            "They will lose access to your lists. You will leave other mutual lists and cannot share with them again.")+"</p><p>"+
            t("La denuncia incluye el motivo y los identificadores de las cuentas y la lista, sin el contenido.",
            "Reports include the reason, account IDs and list ID. No list content is sent.")+"</p>"+
            select("reason",t("Motivo de denuncia","Report reason"),option("",t("Solo bloquear","Block only"))+
            option("harassment",t("Acoso","Harassment"))+option("spam","Spam")+option("content",t("Contenido inapropiado","Inappropriate content"))),
            t("Confirmar bloqueo","Confirm block"))
        "files" -> files to fileDialog()
        "delete", "disconnect", "remove" -> {
            val label = when (next) { "delete" -> delete; "remove" -> remove; else -> disconnect }
            val confirm = if (next == "disconnect") t("Saldrás de esta lista. Los demás conservarán las tareas.",
                "You will leave this list. Other people will keep the tasks.") else t("Se borrará para todos. No se puede deshacer.",
                "This will be deleted for everyone and cannot be undone.")
            label to form("<p>$confirm</p>",t("Confirmar","Confirm"))
        }
        else -> return
    }
    put("dialog","""<div class="files"><h2 id="heading">$heading</h2>$body<small id="problem" role="alert"></small>
        ${button("close",dismiss)}</div>""")
}

private fun submit() {
    val name = read("name").trim()
    if (modal in listOf("new","rename","join") && name.isEmpty()) return
    val b = target
    when (modal) {
        "new" -> {
            val seeds = if (read("seed")=="1") template.suggestions else emptyList()
            createPrivate(Portable(name,kind,seeds.map { Task(title=it) }))
        }
        "join" -> save("me/lists/join",buildJsonObject { put("code",name) }.toString())
        "rename" -> change("rename", b!!, title=name)
        "edit" -> {
            val due = read("due")
            val repeat = read("repeat").toInt()
            if (!validDue(due,repeat)) return error(t("Selecciona una fecha válida.","Select a valid date."))
            change("edit",b!!,editing!!.copy(title=read("title").trim(),quantity=read("quantity").trim(),
                notes=read("notes").trim(),due=due.ifEmpty { null },repeatDays=repeat,assignee=read("assignee").ifEmpty { null }))
        }
        "remove", "delete", "disconnect" -> change(modal,b!!,editing)
        "revoke" -> change("revoke",b!!,member=member)
        "block" -> request("me/lists/${b!!.id}/block", buildJsonObject {
            put("revision",b.revision)
            put("member",member)
            put("reason",read("reason").ifEmpty { null })
        }.toString()) {
            boards = json.decodeFromString(it)
            close()
            view = "today"
            workspace()
        }
    }
}

fun dialogAction(action: String, value: String) {
    when (action) {
        "cancelInvite", "invite" -> change(action,target!!)
        "revoke", "blockMember" -> {
            member = value
            show(if (action == "revoke") "revoke" else "block")
        }
        "copy" -> put("copy",invitation)
        "copied" -> if (modal=="code") error(t("Copiado","Copied"))
        "copyFailed" -> if (modal=="code") error(t("Selecciona el código para copiarlo.","Select the code to copy it."))
        "kind" -> {
            val previous = template.label
            kind = value
            if (read("name").isBlank() || read("name")==previous) put("name",template.label)
            put("seeds", if (template.suggestions.isEmpty()) "" else """
                <label class="check"><input type="checkbox" id="seed" checked>${t("Incluir sugerencias","Include suggestions")}</label>
                <small>${template.suggestions.joinToString(" · ")}</small>""")
        }
        "submit" -> submit()
        else -> if (modal == "files") fileAction(action,value)
    }
}
