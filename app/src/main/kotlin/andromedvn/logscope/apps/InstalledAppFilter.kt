package andromedvn.logscope.apps

fun filterInstalledApps(apps: List<AppIdentity>, query: String): List<AppIdentity> {
    val needle = query.trim().lowercase()
    return apps.filter { app ->
        needle.isEmpty() || app.label.lowercase().contains(needle) || app.packageName.lowercase().contains(needle)
    }.sortedWith(compareBy(AppIdentity::label, AppIdentity::packageName))
}
