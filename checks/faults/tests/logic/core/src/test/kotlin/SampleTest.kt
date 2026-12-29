import org.junit.Test
import kotlin.test.assertEquals

class SampleTest {
    @Test
    fun `one and one make two`() {
        for (one in listOf(1)) {
            assertEquals(2, one + one)
        }
    }
}
