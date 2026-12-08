package andromedvn.logscope.ai

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

class AiReportStoreTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `saves only an explicitly selected report and deletes it by signature`() {
        val store = AiReportStore(temp)
        val report = SavedAiReport("signature", "model", 1234, "Line one\nLine two 😀")
        store.save(report)
        assertEquals(report, store.get("signature"))
        store.delete("signature")
        assertNull(store.get("signature"))
    }

    @Test
    fun `delete all removes saved reports without touching other files`() {
        val store = AiReportStore(temp)
        store.save(SavedAiReport("one", "model", 1, "one"))
        store.save(SavedAiReport("two", "model", 2, "two"))
        store.deleteAll()
        assertNull(store.get("one"))
        assertNull(store.get("two"))
    }
}
