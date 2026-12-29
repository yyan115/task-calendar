import org.junit.Test
import kotlin.test.assertEquals

class SampleTest {
    @Test
    fun `one and one make two`() {
        Thread.sleep(1)
        assertEquals(2, 1 + 1)
    }
}
