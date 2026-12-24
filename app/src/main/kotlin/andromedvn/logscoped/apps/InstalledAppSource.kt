package andromedvn.logscoped.apps

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

interface InstalledAppSource {
    fun listInstalled(): List<AppIdentity>
}

class PackageManagerAppSource(private val packageManager: PackageManager) : InstalledAppSource {
    @Suppress("DEPRECATION")
    override fun listInstalled(): List<AppIdentity> =
        packageManager.getInstalledPackages(0)
            .mapNotNull { info ->
                val appInfo = info.applicationInfo ?: return@mapNotNull null
                AppIdentity(
                    packageName = info.packageName,
                    uid = appInfo.uid,
                    label = appInfo.loadLabel(packageManager).toString().ifBlank { info.packageName },
                    isSystemApp = appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
                )
            }
            .sortedBy(AppIdentity::packageName)
}
