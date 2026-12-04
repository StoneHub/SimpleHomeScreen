package com.stonecode.simplehomescreen.ui

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import com.stonecode.simplehomescreen.R

/**
 * Asks Android to make this app the Home app.
 *
 * The role dialog must be started for a result: launched with plain startActivity it has no
 * calling package and closes immediately. If the role is refused, including Android's silent
 * refusal after the user has declined before, open the system Home app settings instead.
 *
 * Create it as an activity property so the result launcher is registered before onStart.
 */
internal class DefaultLauncherRequest(private val activity: ComponentActivity) {
    private val roleManager get() = activity.getSystemService(RoleManager::class.java)

    private val launcher = activity.registerForActivityResult(StartActivityForResult()) {
        if (!isDefault()) openHomeSettings()
    }

    fun isDefault(): Boolean = roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true

    fun request() {
        val roles = roleManager
        when {
            roles == null || !roles.isRoleAvailable(RoleManager.ROLE_HOME) -> openHomeSettings()
            roles.isRoleHeld(RoleManager.ROLE_HOME) ->
                Toast.makeText(activity, R.string.default_launcher_already, Toast.LENGTH_SHORT).show()
            else -> try {
                launcher.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } catch (_: ActivityNotFoundException) {
                openHomeSettings()
            }
        }
    }

    private fun openHomeSettings() {
        try {
            activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
