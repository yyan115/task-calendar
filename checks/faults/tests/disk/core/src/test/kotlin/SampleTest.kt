import org.junit.Test
import kotlin.test.assertEquals

class SampleTest {
    @Test
    fun `a file is read`() {
        assertEquals("", File("data").readText())
    }
}
