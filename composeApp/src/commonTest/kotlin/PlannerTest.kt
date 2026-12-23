import data.*
import domain.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlin.test.*
import kotlinx.coroutines.test.runTest

class PlannerTest {
    @Test fun filtersAndCalendar() {
        val mine = Task(title = "Pan", assignee = "partner", due = "2028-02-29")
        val board = Board("a", "Lista", "shopping", 1, false, true,
            items = listOf(Task(title = "Leche", completed = true), mine, Task(title = "Café", favorite = true)))
        assertEquals(listOf(mine), board.visible(Filter.Mine, "", "2028-03-01"))
        assertEquals(listOf(mine), board.visible(Filter.Today, "PAN", "2028-03-01"))
        assertEquals("Café", board.visible(Filter.All, "", "2028-03-01").first().title)
        assertTrue(validDue("2028-02-29", 1))
        assertFalse(validDue("2027-02-29", 0))
        assertFalse(validDue("", 7))
    }

    @Test fun sessionRotatesAndLogsOut() = runTest {
        val routes = mutableListOf<String>()
        val engine = MockEngine { request ->
            routes.add(request.url.encodedPath)
            when (routes.size) {
                1 -> respond("""{"accessToken":"first","refreshToken":"one"}""")
                2 -> respond("", HttpStatusCode.Unauthorized)
                3 -> respond("""{"accessToken":"next","refreshToken":"two"}""")
                4 -> {
                    assertEquals("Bearer next", request.headers[HttpHeaders.Authorization])
                    respond("[]")
                }
                else -> respond("", HttpStatusCode.NoContent)
            }
        }
        val api = PlannerApi(client = HttpClient(engine))
        api.login("dev@example.test", "test")
        assertTrue(api.lists().isEmpty())
        api.logout()
        assertFailsWith<ApiFailure> { api.lists() }
        assertEquals(listOf("/api/auth/login", "/api/me/lists", "/api/auth/refresh", "/api/me/lists", "/api/auth/logout"), routes)
        api.close()
    }
}
