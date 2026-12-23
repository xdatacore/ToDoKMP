package presentation

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import data.*
import domain.*

@Composable
fun Password(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text("Contraseña") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}

@Composable
fun LegalLinks() {
    val uri = LocalUriHandler.current
    Row {
        TextButton({ uri.openUri("https://xdatacore.com/es/privacy") }) { Text("Privacidad") }
        TextButton({ uri.openUri("https://xdatacore.com/es/terms") }) { Text("Condiciones") }
    }
}

@Composable
fun PlannerDialogs(state: PlannerState) {
    val mode = state.modal
    if (mode.isEmpty()) return
    val board = state.active
    var member by remember(board?.id) { mutableStateOf("") }
    val uri = LocalUriHandler.current
    fun close() {
        if (state.busy) return
        state.modal = ""
        state.invitation = ""
        state.editing = null
        state.message = ""
    }
    Dialog(onDismissRequest = ::close) {
        Surface(shape = MaterialTheme.shapes.large) {
            key(mode) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    @Composable fun heading(text: String) = Text(text, style = MaterialTheme.typography.titleLarge)
                    @Composable fun action(text: String, enabled: Boolean = true, click: () -> Unit) {
                        Button(click, Modifier.fillMaxWidth(), enabled = enabled && !state.busy) { Text(text) }
                    }
                    when (mode) {
                        "new", "join", "rename" -> {
                            val creating = mode == "new"
                            val joining = mode == "join"
                            var title by remember { mutableStateOf(if (mode == "rename") board!!.title else "") }
                            var template by remember { mutableStateOf(templates.first()) }
                            var seeded by remember { mutableStateOf(true) }
                            heading(if (creating) "Nueva lista" else if (joining) "Unirme con código" else "Cambiar nombre")
                            if (creating) {
                                templates.forEach { option ->
                                    Row(Modifier.fillMaxWidth().clickable {
                                        if (title.isBlank() || title == template.label) title = option.label
                                        template = option
                                    }, verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(option == template, null, Modifier.padding(10.dp))
                                        Text(option.label)
                                    }
                                }
                                if (template.suggestions.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(seeded, { seeded = it })
                                        Text("Incluir sugerencias")
                                    }
                                    Text(template.suggestions.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (joining) Text("Quienes participen podrán ver, editar y eliminar las tareas de esa lista.")
                            OutlinedTextField(title, { title = it.take(100) }, label = { Text(if (joining) "Código" else "Nombre") }, singleLine = true)
                            action(if (joining) "Unirme" else "Guardar", title.isNotBlank()) {
                                when {
                                    joining -> state.join(title)
                                    creating -> state.create(title, template.key, if (seeded) template.suggestions else emptyList())
                                    else -> state.change("rename", title = title)
                                }
                            }
                        }
                        "manage" -> if (board != null) {
                            heading(board.title)
                            board.expiresAt?.let {
                                Text("Plan gratis · Borrado por inactividad a partir del ${it.take(10)} (UTC). Al editar o renovar se reinician los tres meses.")
                                action("Renovar lista") { state.change("renew") }
                            }
                            action("Importar, exportar o descargar plantilla en la web") { uri.openUri("https://todokmp-4691f.web.app/?files=1") }
                            board.others.forEach { person ->
                                heading(board.label(person.slot) + if (person.slot == "owner") " · Titular" else "")
                                if (board.owner) action("Retirar acceso a esta lista") { member = person.slot; state.modal = "revoke" }
                                TextButton({ member = person.slot; state.modal = "block" }) { Text("Bloquear o denunciar") }
                            }
                            if (board.shared) TextButton({ uri.openUri("https://xdatacore.com/es#contact") }) { Text("Ayuda o denunciar abuso") }
                            if (board.owner) {
                                action("Cambiar nombre") { state.modal = "rename" }
                                if (board.canInvite) {
                                    Text("Cada código sirve para una persona durante 24 horas y solo para esta lista. Quien se una verá los nombres y podrá leer, editar y borrar tareas. Un código nuevo sustituye al pendiente.")
                                    action("Generar código") { state.change("invite") }
                                }
                                if (board.inviteUntil != null) action("Cancelar invitación") { state.change("cancelInvite") }
                                action("Eliminar lista") { state.modal = "delete" }
                            } else action("Salir de esta lista") { state.modal = "disconnect" }
                        }
                        "block" -> if (board != null) {
                            heading("Bloquear a " + board.label(member))
                            Text("Esta persona perderá acceso a tus listas. Saldrás de las demás listas que compartan y no podrán volver a compartir.")
                            Text("Si denuncias, el equipo recibirá el motivo y los identificadores de las cuentas y la lista, sin el contenido.")
                            var reason by remember { mutableStateOf<String?>(null) }
                            val options = listOf(null to "Solo bloquear", "harassment" to "Acoso", "spam" to "Spam", "content" to "Contenido inapropiado")
                            options.forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clickable { reason = value }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(reason == value, null, Modifier.padding(10.dp))
                                    Text(label)
                                }
                            }
                            action(if (reason == null) "Confirmar bloqueo" else "Denunciar y bloquear") { state.block(board, reason, member) }
                        }
                        "code" -> {
                            heading("Invitación privada")
                            Text("Mantén pulsado para copiar. Comparte este código en privado. Funciona una vez durante 24 horas.")
                            SelectionContainer { Text(state.invitation, style = MaterialTheme.typography.titleMedium) }
                        }
                        "edit" -> if (board != null) TaskForm(state, board, state.editing!!)
                        "delete", "remove", "disconnect", "revoke" -> {
                            heading("Confirmar cambio")
                            Text(when (mode) {
                                "delete" -> "Se borrará la lista y todas sus tareas para todas las personas. No se puede deshacer."
                                "remove" -> "Se eliminará esta tarea de la lista para todos."
                                "revoke" -> "Se retirará a ${board?.label(member)} solo de esta lista. Sus tareas quedarán sin asignar. También se cancelará el código pendiente."
                                else -> "Saldrás de esta lista y se conservarán las tareas para los demás."
                            })
                            action("Confirmar") { state.change(mode, state.editing, member = member.takeIf { mode == "revoke" }) }
                        }
                        "account" -> {
                            heading("Mi cuenta XDataCore")
                            LegalLinks()
                            action("Cerrar sesión") { state.logout() }
                            TextButton({ state.modal = "erase" }) { Text("Eliminar mi cuenta") }
                        }
                        "erase" -> {
                            var password by remember { mutableStateOf("") }
                            heading("Eliminar cuenta XDataCore")
                            Text("Afecta a todos los productos. Se ocultarán tus listas y se borrarán tras el plazo de recuperación indicado en Privacidad. Entrar antes del vencimiento recupera la cuenta. Tus aportes en listas ajenas se conservarán.")
                            LegalLinks()
                            Password(password) { password = it }
                            action("Confirmar eliminación", password.isNotEmpty()) { state.deleteAccount(password); password = "" }
                        }
                    }
                    if (state.message.isNotEmpty()) Text(state.message, color = MaterialTheme.colorScheme.error)
                    TextButton(::close, enabled = !state.busy) { Text("Cerrar") }
                }
            }
        }
    }
}

@Composable
private fun TaskForm(state: PlannerState, board: Board, initial: Task) {
    var task by remember { mutableStateOf(initial) }
    val day = task.due.orEmpty()
    Text("Editar tarea", style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(task.title, { task = task.copy(title = it.take(200)) }, label = { Text("Tarea") }, singleLine = true)
    OutlinedTextField(task.quantity, { task = task.copy(quantity = it.take(40)) }, label = { Text("Cantidad") }, singleLine = true)
    OutlinedTextField(task.notes, { task = task.copy(notes = it.take(2000)) }, label = { Text("Notas") }, maxLines = 4)
    OutlinedTextField(day, { task = task.copy(due = it.take(10).ifBlank { null }) }, label = { Text("Fecha AAAA-MM-DD") },
        singleLine = true, isError = !validDue(day, task.repeatDays), trailingIcon = { TextButton({ task = task.copy(due = today()) }) { Text("Hoy") } })
    Text("Repetir al completar")
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        listOf(0 to "Nunca", 1 to "Diaria", 7 to "Semanal").forEach { (days, label) ->
            FilterChip(task.repeatDays == days, { task = task.copy(repeatDays = days, due = task.due ?: today().takeIf { days > 0 }) }, { Text(label) })
        }
    }
    Text("Responsable")
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        val choices = listOf(null to "Sin asignar", board.myRole to "Yo") +
            board.others.map { it.slot to board.label(it.slot) }
        choices.forEach { (role, label) ->
            FilterChip(task.assignee == role, { task = task.copy(assignee = role) }, { Text(label) })
        }
    }
    Button({ state.change("edit", task) }, Modifier.fillMaxWidth(), enabled = !state.busy && task.title.isNotBlank() && validDue(day, task.repeatDays)) { Text("Guardar") }
    TextButton({ state.modal = "remove" }, enabled = !state.busy) { Text("Eliminar tarea") }
}
