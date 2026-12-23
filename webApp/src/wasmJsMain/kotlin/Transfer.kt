import data.Task
import domain.templates
import domain.validDue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable data class Portable(val title: String, val kind: String, val items: List<Task>)
@Serializable private data class Archive(val format: String, val lists: List<Portable>)
var incoming = emptyList<Portable>()
private const val header = "Tarea,Cantidad,Notas,Fecha,RepetirDias,Favorita,Completada"
private const val sample = "\uFEFF$header\r\n\"Comprar fruta\",\"1 kg\",\"Mercado\",,0,1,0\r\n\"Reservar alojamiento\",\"\",\"Confirmar horario\",,0,0,0\r\n"
private const val format = "ToDoKMP-1"

private fun text(value: String, limit: Int, required: Boolean = false): String {
    require(value.length <= limit && '\u0000' !in value && (!required || value.isNotBlank()))
    return value.trim()
}
private fun Portable.clean(): Portable {
    require(items.size <= 500 && templates.any { it.key == kind })
    return Portable(text(title,100,true),kind,items.map {
        require(it.repeatDays in listOf(0,1,7) && validDue(it.due.orEmpty(),it.repeatDays))
        it.copy(id=null,assignee=null,title=text(it.title,200,true),notes=text(it.notes,2000),
            quantity=text(it.quantity,40),due=it.due?.ifBlank { null })
    })
}
private fun unsafe(s: String) = s.dropWhile { it.isWhitespace() || it <= '\u001f' }.firstOrNull()?.let { it in "=+@-＝＋＠－" } == true
private fun quote(value: String): String {
    val prefix = if (unsafe(value) || value.startsWith("'")) "'" else ""
    return "\"" + prefix + value.replace("\"","\"\"") + "\""
}
private fun unquote(s: String) = if (s.startsWith("'") && (unsafe(s.drop(1)) || s.startsWith("''"))) s.drop(1) else s
private fun csv(list: Portable) = "\uFEFF$header\r\n" + list.items.joinToString("\r\n") {
    listOf(it.title,it.quantity,it.notes,it.due.orEmpty(),it.repeatDays.toString(),
        if (it.favorite) "1" else "0",if (it.completed) "1" else "0").joinToString(",") { v -> quote(v) }
}

// Bounded, quoted CSV with doubled quotes and embedded line breaks. Reject partial rows.
private fun parseCsv(s: String): List<Task> {
    val rows = mutableListOf<Task>()
    val row = mutableListOf<String>()
    val cell = StringBuilder()
    val separator = s.first { it in ",;\t" }
    var quoted = false
    var closed = false
    var first = true
    var i = 0
    while (i <= s.length) {
        val c = s.getOrNull(i++) ?: '\n'
        if (quoted) {
            if (c != '"') cell.append(c)
            else if (s.getOrNull(i) == '"') { cell.append('"'); i++ }
            else { quoted = false; closed = true }
        } else if (c == separator || c == '\n' || c == '\r') {
            row.add(cell.toString())
            require(row.size <= 7)
            closed = false
            cell.clear()
            if (c != separator) {
                if (row.any { it.isNotBlank() }) {
                    require(row.size == 7)
                    if (first) {
                        require(row.joinToString(",") { it.trim() } == header)
                        first = false
                    } else {
                        require(rows.size < 500 && row[4] in listOf("","0","1","7") &&
                            row.drop(5).all { it in listOf("","0","1") })
                        rows.add(Task(title=unquote(row[0]),quantity=unquote(row[1]),notes=unquote(row[2]),
                            due=row[3].ifBlank { null },repeatDays=row[4].toIntOrNull() ?: 0,
                            favorite=row[5]=="1",completed=row[6]=="1"))
                    }
                }
                row.clear()
            }
        } else {
            require(!closed)
            if (c == '"') { require(cell.isEmpty()); quoted = true } else cell.append(c)
        }
        require(cell.length <= 2002)
    }
    require(!quoted && rows.isNotEmpty())
    return rows
}

fun createPrivate(copy: Portable) = save("me/lists",json.encodeToString(copy.clean()))

fun fileDialog(): String {
    val export = if (boards.isEmpty()) "" else {
        val options = boards.joinToString("") { option(it.id,it.title,retention?.id.orEmpty()) }
        select("export",t("Lista","List"),options)+button("csv",t("Exportar lista CSV","Export list CSV"))+
            button("json",t("Exportar todas en JSON","Export all as JSON"))+"<hr>"
    }
    return export+button("template",t("Descargar plantilla CSV","Download CSV template"),css="outline")+
        """<small>${t("Máximo 500 tareas por lista. Fecha AAAA-MM-DD. RepetirDias admite 0, 1 o 7. Usa 1 para sí y 0 para no.",
            "Up to 500 tasks per list. Dates YYYY-MM-DD. RepetirDias accepts 0, 1 or 7. Use 1 for yes and 0 for no.")}</small>
        <label>${t("Importar CSV o JSON","Import CSV or JSON")}<input type="file" id="upload" accept=".csv,.json"></label>
        <div id="preview"></div>"""
}

private fun preview(index: Int) {
    val item = incoming[index]
    val options = incoming.mapIndexed { i,v -> option(i.toString(),v.title,index.toString()) }.joinToString("")
    val choose = if (incoming.size > 1) select("incoming",t("Lista del archivo","List in file"),options) else ""
    put("preview",form(choose+input("name",t("Nombre","Name"),item.title)+
        "<p>${item.items.size} "+t("tareas. Se creará una lista privada.","tasks. Creates a private list.")+"</p>",
        t("Importar como lista privada","Import as private list"),"import"))
}

fun fileAction(action: String, value: String) {
    when (action) {
        "template" -> download("ToDoKMP.csv",sample)
        "csv" -> boards.find { it.id == read("export") }?.let { download("Lista.csv",csv(Portable(it.title,it.kind,it.items))) }
        "json" -> download("ToDoKMP.json",json.encodeToString(Archive(format,boards.map { Portable(it.title,it.kind,it.items).clean() })))
        "file" -> {
            incoming = emptyList()
            put("preview","")
            error("")
            try {
                val s = read("content").removePrefix("\uFEFF")
                incoming = if (value.endsWith(".json",true)) {
                    val archive = json.decodeFromString<Archive>(s)
                    require(archive.format == format && archive.lists.size in 1..100)
                    archive.lists.map { it.clean() }
                } else listOf(Portable(value.dropLast(4).take(100),"tasks",parseCsv(s)).clean())
                preview(0)
            } catch (_: Exception) { error(t("Revisa el formato, los límites y las fechas del archivo.","Check file format, limits and dates.")) }
        }
        "incoming" -> preview(value.toInt())
        "import" -> if (read("name").isNotBlank()) createPrivate(incoming[read("incoming").toIntOrNull() ?: 0].copy(title=read("name")))
    }
}
