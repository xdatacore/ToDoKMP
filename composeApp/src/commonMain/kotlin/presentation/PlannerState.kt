package presentation

import androidx.compose.runtime.*
import data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class PlannerState(private val api: PlannerApi, private val scope: CoroutineScope) {
    var signedIn by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
    var lists by mutableStateOf(emptyList<Board>())
        private set
    var selected by mutableStateOf<String?>(null)
    val active get() = lists.find { it.id == selected } ?: lists.firstOrNull()
    var modal by mutableStateOf("")
    var editing by mutableStateOf<Task?>(null)
    var invitation by mutableStateOf("")

    private fun clear() {
        signedIn = false
        lists = emptyList()
        selected = null
        modal = ""
        invitation = ""
        editing = null
    }

    private fun execute(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiFailure) {
                val expired = signedIn && e.status == 401
                if (expired) clear()
                message = when {
                    expired -> "La sesión venció. Vuelve a entrar."
                    e.status == 401 -> "Revisa el correo y la contraseña."
                    e.code == "email-not-verified" -> "Confirma tu correo en XDataCore antes de entrar."
                    e.code == "company-sole-owner" -> "Asigna otra persona propietaria de la compañía antes de eliminar tu cuenta."
                    e.status == 429 -> "Espera un momento antes de volver a intentarlo."
                    e.status == 404 && modal == "join" -> "El código no es válido, venció o ya se usó."
                    (e.status == 409 || e.status == 404) && active != null -> {
                        modal = ""
                        editing = null
                        "La lista cambió. Actualiza y revisa los cambios antes de reintentar."
                    }
                    e.status == 404 -> "El servicio de listas aún no está disponible en este servidor."
                    modal == "erase" -> "No se pudo eliminar la cuenta. Verifica tu contraseña y permisos."
                    else -> "No se pudo guardar. Revisa los datos y los límites de la lista."
                }
            } catch (_: Exception) {
                message = "Sin respuesta de XDataCore. Comprueba tu conexión y actualiza antes de repetir."
            } finally {
                busy = false
            }
        }
    }

    fun login(email: String, password: String) = execute {
        api.login(email, password)
        signedIn = true
        lists = api.lists()
    }

    fun logout() = execute {
        clear()
        try {
            api.logout()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = "Sesión cerrada en este dispositivo. No se pudo confirmar la revocación remota."
        }
    }

    fun deleteAccount(password: String) = execute {
        val until = api.deleteAccount(password)
        clear()
        message = "Cuenta eliminada. Puedes recuperarla al entrar antes de $until."
    }

    fun refresh() = execute { lists = api.lists() }

    fun block(board: Board, reason: String?, member: String) = execute {
        lists = api.block(board, reason, member)
        modal = ""
        selected = null
        message = if (reason == null) "Persona bloqueada." else "Denuncia recibida. Persona bloqueada."
    }

    private fun update(after: () -> Unit = {}, operation: suspend () -> Change) = execute {
        val previous = active
        val result = operation()
        val updated = result.list
        lists = when {
            updated == null -> lists.filterNot { it.id == previous?.id }
            lists.any { it.id == updated.id } -> lists.map { if (it.id == updated.id) updated else it }
            else -> lists + updated
        }
        selected = updated?.id
        editing = null
        invitation = result.code.orEmpty()
        modal = if (invitation.isEmpty()) "" else "code"
        after()
    }

    fun create(title: String, kind: String, tasks: List<String>) = update { api.create(title, kind, tasks) }
    fun join(code: String) = update { api.join(code) }
    fun change(action: String, task: Task? = null, title: String? = null, member: String? = null, after: () -> Unit = {}) {
        val board = active ?: return
        update(after) { api.change(board, action, task, title, member) }
    }
}
