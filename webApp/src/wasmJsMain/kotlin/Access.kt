import kotlinx.serialization.json.*

private val shapes = mapOf(
    "email" to "M3 5h18v14H3z M3 6l9 7 9-7",
    "lock" to "M5 10h14v11H5z M8 10V7a4 4 0 0 1 8 0v3 M12 14v3",
    "eye" to "M2 12Q12 -3 22 12Q12 27 2 12Z M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
    "arrow" to "M4 12h16m-7-7 7 7-7 7", "add" to "M4 12h16M12 4v16",
    "today" to "M3 5h18v16H3zM3 10h18M7 3v4M17 3v4M8 14h3v3H8z",
    "later" to "M3 5h18v16H3zM3 10h18M7 3v4M17 3v4M7 15h10",
    "star" to "M12 2l3 6.6 7 .8-5 5 1.2 7L12 18l-6.2 3.4 1.2-7-5-5 7-.8Z",
    "mine" to "M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0M4 21v-2c0-7 16-7 16 0v2H4Z",
    "menu" to "M3 5h18M3 12h18M3 19h18", "close" to "M5 5l14 14M19 5 5 19",
    "tasks" to "M3 5h1m4 0h13M3 12h1m4 0h13M3 19h1m4 0h13",
    "shopping" to "M2 3h3l3 13h11l3-9H6M9 20h1m7 0h1",
    "travel" to "M3 20h18M3 12l3 3L21 7Q21 4 18 5l-4 2-7-4-2 1 5 6-4 2-3-2z",
    "home" to "M2 11 12 2l10 9M5 9v12h5v-7h4v7h5V9",
    "couple" to "M12 21 4 13C-3 4 8 0 12 7c4-7 15-3 8 6Z",
    "group" to "M13 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M2 20c0-8 14-8 14 0ZM16 4q6 4 0 8m1 3q5 0 5 5",
    "files" to "M7 20V4L3 8m4-4 4 4M17 4v16l-4-4m4 4 4-4",
    "logout" to "M11 3H3v18h8M9 12h12m-5-5 5 5-5 5",
    "search" to "M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0M15 15l6 6",
    "refresh" to "M20 10a8 8 0 1 0-1 7M20 4v6h-6",
    "check" to "M4 12l5 5L20 6", "more" to "M4 12h1m6 0h1m6 0h1"
)
fun icon(key: String) = """<svg aria-hidden="true" viewBox="0 0 24 24"><path d="${shapes[key] ?: shapes["tasks"]}"/></svg>"""
fun button(action: String, text: String, value: String = "", css: String = "", attrs: String = "") =
    """<button type="button" data-action="$action" value="${value.html()}" class="$css" $attrs>$text</button>"""
fun tool(action: String, label: String, symbol: String, value: String = "", css: String = "") =
    button(action, icon(symbol), value, css, """aria-label="${label.html()}"""".trim())
fun option(key: String, title: String, current: String = "") =
    """<option value="${key.html()}" ${if (key == current) "selected" else ""}>${title.html()}</option>"""
const val brand = """<b class="brand">ToDoKMP</b>"""
val language get() = """<a class="lang" href="?lang=${t("en","es")}" aria-label="${t("English","Español")}">${t("EN","ES")} <span>⌄</span></a>"""
val portal get() = "https://xdatacore.com/$lang"
private var mode = "login"

private fun field(id: String, label: String, symbol: String, attrs: String, extra: String = "") =
    """<label>$label<span class="field">${icon(symbol)}<input id="$id" name="$id" required $attrs>$extra</span></label>"""

fun loginPage(page: String = "login") {
    mode = page
    val verify = page == "verify"
    val create = page == "register"
    val title = when (page) {
        "register" -> t("Crear cuenta","Create account")
        "verify" -> t("Verifica tu correo","Verify your email")
        else -> t("Iniciar sesión","Sign in")
    }
    val subtitle = when (page) {
        "register" -> t("Una cuenta para ToDoKMP y XDataCore","One account for ToDoKMP and XDataCore")
        "verify" -> t("Introduce el código enviado a ","Enter the code sent to ") + email.html()
        else -> t("Usa tu cuenta de XDataCore","Use your XDataCore account")
    }
    val fields = buildString {
        if (verify) {
            append(field("code", t("Código de 6 dígitos","6-digit code"), "lock", """inputmode="numeric" autocomplete="one-time-code" maxlength="6" pattern="[0-9]{6}""""))
        } else {
            if (create) append(field("displayName", t("Nombre","Name"), "mine", """autocomplete="name" maxlength="100""""))
            append(field("email", t("Correo electrónico","Email"), "email",
                """type="email" autocomplete="username" placeholder="${t("tu@ejemplo.com","you@example.com")}" value="${email.html()}""""))
            val reveal = button("showPassword", icon("eye"), attrs = """id="reveal" aria-label="${t("Mostrar contraseña","Show password")}" aria-pressed="false"""")
            append(field("password", t("Contraseña","Password"), "lock",
                """type="password" placeholder="••••••••" minlength="${if (create) 12 else 1}" autocomplete="${if (create) "new" else "current"}-password"""", reveal))
            if (create) append("<small>"+t("Usa al menos 12 caracteres variados, sin secuencias ni datos personales.","Use 12 or more varied characters without sequences or personal details.")+"</small>")
            else append("""<a href="$portal/account/forgot-password">${t("¿Olvidaste tu contraseña?","Forgot password?")}</a>""")
        }
    }
    val other = if (page == "login") button("page",t("Crear cuenta","Create account"),"register","outline")
        else button("page",t("Volver al inicio de sesión","Back to sign in"),"login","outline")
    put("root", """
        <main class="welcome"><header>$brand$language</header>
        <section class="valley"><div><h1>${t("Tu día, en orden.","Your day, organized.")}</h1>
        <p>${t("Organiza tus tareas, compras y viajes.","Plan your tasks, shopping and trips.")}<br>
        ${t("A tu ritmo o en pareja.","At your pace or together.")}</p></div></section>
        <section class="access"><div><h2>$title</h2><p>$subtitle</p>
        <form data-action="login" method="post">$fields<small role="alert" id="error"></small>
        <button class="primary">${if (page=="login") t("Entrar","Sign in") else title} ${icon("arrow")}</button>
        ${if (verify) button("resend",t("Reenviar código","Resend code")) else ""}$other</form>
        <footer><a href="$portal/privacy">${t("Privacidad","Privacy")}</a> · <a href="$portal/terms">${t("Condiciones","Terms")}</a></footer>
        </div></section></main>""")
}

fun accountAction(action: String, value: String) {
    when (action) {
        "page" -> { if (mode != "verify") email = read("email"); loginPage(value) }
        "showPassword" -> put("show", if (read("visibility") == "text") "password" else "text")
        "resend" -> request("auth/resend-verification", buildJsonObject {
            put("email",email); put("language",lang)
        }.toString()) { error(t("Revisa tu correo.","Check your inbox.")) }
        "login" -> {
            if (mode != "verify") email = read("email").trim()
            val payload = buildJsonObject {
                put("email", email)
                if (mode == "verify") put("code",read("code").trim())
                else {
                    put("password",read("password"))
                    put("language",lang)
                    if (mode == "register") put("displayName",read("displayName").trim())
                }
            }
            request("auth/" + (if (mode == "verify") "verify-email" else mode), payload.toString()) {
                if (mode == "register") loginPage("verify") else start()
            }
        }
    }
}
