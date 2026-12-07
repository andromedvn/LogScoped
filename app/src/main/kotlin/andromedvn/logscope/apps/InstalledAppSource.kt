package andromedvn.logscope.apps

import android.content.pm.PackageManager

interface InstalledAppSource {
    fun listInstalled(): List<AppIdentity>
}

class PackageManagerAppSource(private val packageManager: PackageManager) : InstalledAppSource {
    @Suppress("DEPRECATION")
    override fun listInstalled(): List<AppIdentity> =
        packageManager.getInstalledPackages(0)
            .mapNotNull { info ->
                val uid = info.applicationInfo?.uid ?: return@mapNotNull null
                AppIdentity(
                    packageName = info.packageName,
                    uid = uid,
                    label = info.applicationInfo?.loadLabel(packageManager)?.toString() ?: info.packageName,
                )
            }
            .sortedBy(AppIdentity::packageName)
}
