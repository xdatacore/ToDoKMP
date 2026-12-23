@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

internal fun mount(callback: (String, String) -> Unit): Unit = js("window.todo.mount(callback)")
internal fun read(key: String): String = js("window.todo.read(key)")
internal fun put(key: String, value: String): Unit = js("window.todo.put(key, value)")
internal fun send(path: String, body: String, access: String, done: (Int, String) -> Unit): Unit =
    js("window.todo.send(path, body, access, done)")
internal fun download(name: String, text: String): Unit = js("window.todo.download(name, text)")
internal fun normalize(value: String): String = js("value.normalize('NFD').replace(/[\\u0300-\\u036f]/g,'').toLowerCase()")
internal fun date(offset: Int): String = js("window.todo.date(offset)")
internal fun soon(value: String): Boolean = js("Date.parse(value) < Date.now()+1296000000")
internal fun active(value: String): Boolean = js("Date.parse(value) > Date.now()")
internal fun prettyDay(lang: String): String = js("new Date().toLocaleDateString(lang,{weekday:'long',day:'numeric',month:'long'})")
