import ru.bshaykhraziev.checker.SiteRepository
import ru.bshaykhraziev.checker.SiteEntry
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import java.nio.file.Files
import java.nio.file.Path

class SiteRepositoryTest {
    @Test
    fun testAddRemoveAndUpdate() = runBlocking {
        val dir = Files.createTempDirectory("sites-repo-test")
        val file: Path = dir.resolve("sites.json")
        val repo = SiteRepository(file)

        assertTrue(repo.getAll().isEmpty())

        val url = "https://example.com"
        val added = repo.add(url)
        assertTrue(added)
        assertEquals(1, repo.getAll().size)

        // update status
        val changed = repo.updateLastStatus(url, 200)
        assertTrue(changed)
        val list1 = repo.getAll()
        assertEquals(200, list1.first { it.url == url }.lastStatusCode)

        // second update same status should not be marked changed
        val changed2 = repo.updateLastStatus(url, 200)
        assertFalse(changed2)

        val removed = repo.remove(url)
        assertTrue(removed)
        assertTrue(repo.getAll().isEmpty())
    }
}

