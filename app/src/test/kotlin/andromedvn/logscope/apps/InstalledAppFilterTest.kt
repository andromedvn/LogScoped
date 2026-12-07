package andromedvn.logscope.apps

import kotlin.test.Test
import kotlin.test.assertEquals

class InstalledAppFilterTest {
    private val apps = listOf(
        AppIdentity("z.app", 100, "Zebra"),
        AppIdentity("a.app", 101, "Alpha Notes"),
        AppIdentity("b.app", 102, "Beta"),
    )

    @Test
    fun `sorts by label and searches both label and package without duplicates`() {
        assertEquals(listOf("Alpha Notes", "Beta", "Zebra"), filterInstalledApps(apps, "").map(AppIdentity::label))
        assertEquals(listOf("Alpha Notes"), filterInstalledApps(apps, "notes").map(AppIdentity::label))
        assertEquals(listOf("Zebra"), filterInstalledApps(apps, "z.app").map(AppIdentity::label))
        assertEquals(emptyList(), filterInstalledApps(apps, "missing"))
    }
}
