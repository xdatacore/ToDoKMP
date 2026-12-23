import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ToDoKMP",
    ) {
        App(localDevelopment = System.getenv("TODO_LOCAL_DEV") == "1")
    }
}