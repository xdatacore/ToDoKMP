package domain

import data.Board
import data.Task


data class Template(val key: String, val label: String, val suggestions: List<String> = emptyList())

val templates = listOf(
    Template("tasks", "Pendientes"),
    Template("shopping", "Compras", listOf("Frutas y verduras", "Pan", "Leche", "Café")),
    Template("travel", "Viaje", listOf("Revisar documentos", "Reservar transporte", "Confirmar alojamiento", "Preparar maletas", "Descargar mapas")),
    Template("home", "Casa", listOf("Planificar comidas", "Lavar la ropa", "Regar las plantas", "Pagar servicios")),
    Template("couple", "En pareja", listOf("Elegir una cita", "Revisar el presupuesto", "Planear una escapada"))
)

enum class Filter(val label: String) {
    All("Todas"), Open("Pendientes"), Done("Hechas"), Today("Hoy y atrasadas"), Mine("Mías")
}


fun Board.visible(filter: Filter, query: String, day: String): List<Task> =
    items.filter { task ->
        (task.title.contains(query.trim(), true) || task.notes.contains(query.trim(), true)) &&
            when (filter) {
                Filter.All -> true
                Filter.Open -> !task.completed
                Filter.Done -> task.completed
                Filter.Today -> !task.completed && task.due != null && task.due <= day
                Filter.Mine -> task.assignee == myRole
            }
    }.sortedWith(compareBy<Task> { it.completed }.thenByDescending { it.favorite }.thenBy { it.due ?: "9999-12-31" })

fun validDue(day: String, repeat: Int): Boolean {
    if (day.isBlank()) return repeat == 0
    if (day.length != 10 || day[4] != '-' || day[7] != '-') return false
    val year = day.take(4).toIntOrNull() ?: return false
    val month = day.substring(5, 7).toIntOrNull() ?: return false
    val number = day.takeLast(2).toIntOrNull() ?: return false
    if (year !in 1..9999 || month !in 1..12 || day.any { it != '-' && it !in '0'..'9' }) return false
    val last = when (month) {
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
    return number in 1..last
}
