import org.junit.Test
import kotlin.test.assertEquals

class SampleTest {
    @Test
    fun `one and one make two`() {
        SystemClock.sleep(1)
        assertEquals(2, 1 + 1)
    }
}
