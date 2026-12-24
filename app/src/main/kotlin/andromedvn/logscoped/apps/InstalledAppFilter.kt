package andromedvn.logscoped.apps

enum class AppTypeFilter { ALL, USER, SYSTEM, ACTIVE }

fun filterInstalledApps(
    apps: List<AppIdentity>,
    query: String,
    type: AppTypeFilter = AppTypeFilter.ALL,
    activePackages: Set<String> = emptySet(),
): List<AppIdentity> {
    val needle = query.trim().lowercase()
    return apps.filter { app ->
        val matchesType = when (type) {
            AppTypeFilter.ALL -> true
            AppTypeFilter.USER -> !app.isSystemApp
            AppTypeFilter.SYSTEM -> app.isSystemApp
            AppTypeFilter.ACTIVE -> app.packageName in activePackages
        }
        matchesType && (
            needle.isEmpty() ||
                app.label.lowercase().contains(needle) ||
                app.packageName.lowercase().contains(needle)
            )
    }.sortedWith(compareBy(AppIdentity::label, AppIdentity::packageName))
}
