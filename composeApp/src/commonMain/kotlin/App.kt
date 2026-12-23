import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import data.*
import domain.*
import kotlinx.coroutines.delay
import presentation.*

@Composable
fun App(localDevelopment: Boolean = false) {
    val api = remember { if (localDevelopment) PlannerApi("http://localhost:5180") else PlannerApi() }
    val scope = rememberCoroutineScope()
    val state = remember { PlannerState(api, scope) }
    DisposableEffect(api) { onDispose { api.close() } }
    LaunchedEffect(state.signedIn) {
        while (state.signedIn) {
            delay(120_000)
            if (state.signedIn && !state.busy && state.modal.isEmpty() && state.message.isEmpty() &&
                state.lists.any { it.shared || it.inviteUntil != null }) state.refresh()
        }
    }
    val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF64DACB), onPrimary = Color(0xFF003731))
        else lightColorScheme(primary = Color(0xFF00796E), onPrimary = Color.White, surface = Color(0xFFFAFCFF), onSurface = Color(0xFF101D36))
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                if (localDevelopment) Text("Desarrollo local · Solo cuentas de prueba")
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.message.isNotEmpty() && state.modal.isEmpty()) Text(state.message, Modifier.padding(8.dp))
                if (!state.signedIn) Login(state) else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ToDoKMP", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(state::refresh, enabled = !state.busy) { Icon(Icons.Default.Refresh, "Actualizar") }
                        TextButton({ state.modal = "account" }, enabled = !state.busy) { Text("Mi cuenta") }
                    }
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val wide = maxWidth >= 720.dp
                        if (wide) {
                            Row {
                                Column(Modifier.width(240.dp).verticalScroll(rememberScrollState())) { Sidebar(state, true) }
                                Workspace(state, Modifier.weight(1f).padding(start = 20.dp))
                            }
                        } else {
                            Column {
                                Sidebar(state, false)
                                Workspace(state, Modifier.weight(1f))
                            }
                        }
                    }
                    PlannerDialogs(state)
                }
            }
        }
    }
}

@Composable
private fun Login(state: PlannerState) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.CheckCircle, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
            Text("ToDoKMP", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Tus listas, a solas o en compañía", style = MaterialTheme.typography.titleLarge)
            Text("Entra con XDataCore. Guardamos las listas en tu cuenta para sincronizarlas. Solo quien use tu código podrá colaborar en esa lista.")
            OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            Password(password) { password = it }
            LegalLinks()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(consent, { consent = it })
                Text("Acepto las condiciones y autorizo el tratamiento descrito en la política de privacidad.")
            }
            Button({ state.login(email, password); password = "" }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = consent && email.isNotBlank() && password.isNotEmpty() && !state.busy) { Text("Iniciar sesión") }
            TextButton({ uri.openUri("https://xdatacore.com/es/account/register") }) { Text("Crear cuenta en XDataCore") }
            TextButton({ uri.openUri("https://xdatacore.com/es/account/forgot-password") }) { Text("Recuperar contraseña") }
        }
    }
}

@Composable
private fun Sidebar(state: PlannerState, wide: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Mis listas", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        IconButton({ state.modal = "new" }, enabled = !state.busy) { Icon(Icons.Default.AddCircle, "Nueva lista") }
        if (!wide) TextButton({ state.modal = "join" }, enabled = !state.busy) { Text("Unirme") }
    }
    @Composable fun entry(board: Board) {
        val selected = state.active == board
        Surface(onClick = { state.selected = board.id }, enabled = !state.busy, shape = RoundedCornerShape(12.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.padding(3.dp).then(if (wide) Modifier.fillMaxWidth() else Modifier.widthIn(max = 220.dp))) {
            Column(Modifier.padding(12.dp)) {
                Text(board.title, maxLines = 2)
                Text(if (board.shared) board.companions.ifBlank { "Compartida" } else "Privada",
                    style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
        }
    }
    if (wide) {
        state.lists.filterNot { it.shared }.forEach { entry(it) }
        if (state.lists.any { it.shared }) Text("Compartidas", Modifier.padding(8.dp))
        state.lists.filter { it.shared }.forEach { entry(it) }
        TextButton({ state.modal = "join" }, enabled = !state.busy) { Text("Unirme con código") }
    } else Row(Modifier.horizontalScroll(rememberScrollState())) { state.lists.forEach { entry(it) } }
}

@Composable
private fun Workspace(state: PlannerState, modifier: Modifier) {
    val board = state.active
    if (board == null && state.message.isNotEmpty()) {
        TextButton(state::refresh, enabled = !state.busy) { Text("Volver a cargar mis listas") }
        return
    }
    if (board == null) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("¿Qué quieres organizar?", style = MaterialTheme.typography.headlineSmall)
            Text("Empieza desde cero o elige una plantilla para las compras, la casa, una cita o un viaje.")
            Button({ state.modal = "new" }, enabled = !state.busy) { Text("Crear mi primera lista") }
            TextButton({ state.modal = "join" }, enabled = !state.busy) { Text("Tengo un código") }
        }
        return
    }
    var draft by remember(board.id) { mutableStateOf("") }
    var filter by remember(board.id) { mutableStateOf(Filter.All) }
    var search by remember(board.id) { mutableStateOf<String?>(null) }
    val done = board.items.count { it.completed }
    val day = today()
    val tasks = board.visible(filter, search.orEmpty(), day)
    fun add() {
        if (draft.isNotBlank()) state.change("add", Task(title = draft.trim())) {
            draft = ""
            filter = Filter.All
            search = null
        }
    }
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    Text(board.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text((if (board.shared) board.companions.ifBlank { "Compartida" } else "Privada") + " · $done de ${board.items.size}", style = MaterialTheme.typography.bodySmall)
                }
                IconButton({ search = if (search == null) "" else null }) { Icon(Icons.Default.Search, "Buscar") }
                IconButton({ state.modal = "manage" }, enabled = !state.busy) { Icon(Icons.Default.MoreVert, "Compartir y gestionar") }
            }
            LinearProgressIndicator(progress = { done.toFloat() / board.items.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(draft, { draft = it.take(200) }, Modifier.fillMaxWidth().padding(vertical = 10.dp),
                label = { Text(if (board.kind == "shopping") "Añadir producto" else "Añadir una tarea") }, singleLine = true,
                enabled = !state.busy, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                trailingIcon = { IconButton(::add, enabled = draft.isNotBlank() && !state.busy) { Icon(Icons.Default.Add, "Añadir") } })
            if (search != null) OutlinedTextField(search.orEmpty(), { search = it }, Modifier.fillMaxWidth(), label = { Text("Buscar por título o nota") }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Filter.entries.forEach { f -> FilterChip(filter == f, { filter = f }, { Text(f.label) }) }
            }
            if (tasks.isEmpty()) Text(if (board.items.isEmpty()) "Añade tu primera tarea arriba." else "Sin resultados para este filtro.", Modifier.padding(vertical = 18.dp))
        }
        items(tasks, key = { it.id!! }) { task ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ state.change("toggle", task) }, enabled = !state.busy) {
                    if (task.completed) Icon(Icons.Default.CheckCircle, "Reabrir", tint = MaterialTheme.colorScheme.primary)
                    else Box(Modifier.size(23.dp).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape).semantics { contentDescription = "Completar" })
                }
                Column(Modifier.weight(1f).clickable(enabled = !state.busy) { state.editing = task; state.modal = "edit" }) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (task.completed) TextDecoration.LineThrough else null)
                    val detail = listOfNotNull(task.quantity.takeIf { it.isNotEmpty() }, task.due,
                        when(task.repeatDays) { 1 -> "Diaria"; 7 -> "Semanal"; else -> null },
                        task.assignee?.let { if (it == board.myRole) "Yo" else board.label(it) }).joinToString(" · ")
                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall,
                        color = if (!task.completed && task.due != null && task.due < day) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    if (task.notes.isNotEmpty()) Text(task.notes, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                }
                IconButton({ state.change("star", task) }, enabled = !state.busy) {
                    Icon(Icons.Default.Star, if (task.favorite) "Quitar prioridad" else "Priorizar",
                        tint = if (task.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                }
                IconButton({ state.editing = task; state.modal = "edit" }, enabled = !state.busy) { Icon(Icons.Default.Edit, "Editar") }
            }
            HorizontalDivider()
        }
    }
}
