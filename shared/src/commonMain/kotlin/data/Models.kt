package data

import kotlinx.serialization.Serializable

@Serializable
data class Task(
    val id: String? = null, val title: String, val notes: String = "", val quantity: String = "",
    val due: String? = null, val repeatDays: Int = 0, val assignee: String? = null,
    val favorite: Boolean = false, val completed: Boolean = false
)

@Serializable
data class Member(val slot: String, val name: String, val me: Boolean)

@Serializable
data class Board(
    val id: String, val title: String, val kind: String, val revision: Int,
    val owner: Boolean, val shared: Boolean, val inviteUntil: String? = null, val items: List<Task>, val expiresAt: String? = null,
    val members: List<Member> = emptyList()
) {
    val myRole get() = members.firstOrNull { it.me }?.slot ?: if (owner) "owner" else "partner"
    val others get() = members.filterNot { it.me }
    fun label(slot: String): String {
        val name = members.find { it.slot == slot }?.name.orEmpty()
        if (name.isBlank()) return slot
        return if (members.count { it.name == name } > 1) "$name · $slot" else name
    }
    val companions get() = others.joinToString(", ") { label(it.slot) }
    val canInvite get() = owner && members.size < 10 && (!shared || members.isNotEmpty())
}

@Serializable
data class Change(val list: Board? = null, val code: String? = null)
