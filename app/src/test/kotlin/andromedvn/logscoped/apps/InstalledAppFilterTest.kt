package andromedvn.logscoped.apps

import kotlin.test.Test
import kotlin.test.assertEquals

class InstalledAppFilterTest {
    private val apps = listOf(
        AppIdentity("z.app", 100, "Zebra"),
        AppIdentity("a.app", 101, "Alpha Notes"),
        AppIdentity("b.app", 102, "Beta", isSystemApp = true),
    )

    @Test
    fun `sorts by label and searches both label and package without duplicates`() {
        assertEquals(listOf("Alpha Notes", "Beta", "Zebra"), filterInstalledApps(apps, "").map(AppIdentity::label))
        assertEquals(listOf("Alpha Notes"), filterInstalledApps(apps, "notes").map(AppIdentity::label))
        assertEquals(listOf("Zebra"), filterInstalledApps(apps, "z.app").map(AppIdentity::label))
        assertEquals(emptyList(), filterInstalledApps(apps, "missing"))
    }

    @Test
    fun `filters user and system apps without changing search behavior`() {
        assertEquals(listOf("Alpha Notes", "Zebra"), filterInstalledApps(apps, "", AppTypeFilter.USER).map(AppIdentity::label))
        assertEquals(listOf("Beta"), filterInstalledApps(apps, "", AppTypeFilter.SYSTEM).map(AppIdentity::label))
        assertEquals(listOf("Beta"), filterInstalledApps(apps, "beta", AppTypeFilter.SYSTEM).map(AppIdentity::label))
        assertEquals(emptyList(), filterInstalledApps(apps, "notes", AppTypeFilter.SYSTEM))
    }

    @Test
    fun `active filter lists every active package and no others`() {
        val active = setOf("z.app", "b.app")
        assertEquals(listOf("Beta", "Zebra"), filterInstalledApps(apps, "", AppTypeFilter.ACTIVE, active).map(AppIdentity::label))
        assertEquals(listOf("Zebra"), filterInstalledApps(apps, "z.app", AppTypeFilter.ACTIVE, active).map(AppIdentity::label))
        assertEquals(emptyList(), filterInstalledApps(apps, "", AppTypeFilter.ACTIVE))
    }
}
