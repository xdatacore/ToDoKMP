import data.PlannerApi
import data.Task
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

class PlannerIntegrationTest {
    @Test
    fun localXDataCoreRoundTrip() {
        val email = System.getenv("TODO_TEST_EMAIL")
        val password = System.getenv("TODO_TEST_PASSWORD")
        assumeTrue(email?.endsWith("@example.test") == true && !password.isNullOrBlank())
        runBlocking {
            val api = PlannerApi("http://localhost:5180")
            try {
                api.login(email, password)
                val list = api.create("Prueba KMP", "home", listOf("Plantas")).list!!
                try {
                    val saved = api.change(list, "add", Task(title = "Pan", quantity = "2", due = "2027-03-15")).list!!
                    val item = saved.items.single { it.title == "Pan" }
                    api.change(saved, "toggle", item)
                    val restored = api.lists().single { it.id == list.id }.items.single { it.id == item.id }
                    assertTrue(restored.completed)
                    assertEquals("2", restored.quantity)
                    assertEquals("2027-03-15", restored.due)
                } finally {
                    api.change(api.lists().single { it.id == list.id }, "delete")
                }
                api.logout()
            } finally {
                api.close()
            }
        }
    }
}
