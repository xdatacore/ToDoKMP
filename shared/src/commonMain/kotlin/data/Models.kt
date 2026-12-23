package data

import kotlinx.serialization.Serializable

@Serializable
data class Task(
    val id: String? = null, val title: String, val notes: String = "", val quantity: String = "",
    val due: String? = null, val repeatDays: Int = 0, val assignee: String? = null,
    val favorite: Boolean = false, val completed: Boolean = false
)

@Serializable
data class Board(
    val id: String, val title: String, val kind: String, val revision: Int,
    val owner: Boolean, val shared: Boolean, val inviteUntil: String? = null, val items: List<Task>, val expiresAt: String? = null
) {
    val myRole get() = if (owner) "owner" else "partner"
}

@Serializable
data class Change(val list: Board? = null, val code: String? = null)
