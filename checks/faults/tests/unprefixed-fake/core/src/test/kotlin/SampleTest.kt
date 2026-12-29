import org.junit.Test
import kotlin.test.assertEquals

class SampleTest {
    @Test
    fun `one and one make two`() {
        assertEquals(2, 1 + 1)
    }
}

class MemoryStore : Store
