package com.example.focusgate

import android.app.StatusBarManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

/**
 * Dashboard: switch the gate on, set how long an unlock lasts, load a question bank,
 * and jump to the app picker.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var statusDot: View
    private lateinit var serviceStatus: TextView
    private lateinit var serviceHint: TextView
    private lateinit var durationValue: TextView
    private lateinit var bankName: TextView
    private lateinit var bankDetail: TextView
    private lateinit var blockedCount: TextView
    private lateinit var blockedNames: TextView
    private lateinit var protectSwitch: MaterialSwitch
    private lateinit var hideSwitch: MaterialSwitch
    private lateinit var reopenHint: TextView

    private lateinit var dpm: DevicePolicyManager
    private val adminComponent by lazy { AdminReceiver.component(this) }
    private val launcherAlias by lazy { ComponentName(this, "$packageName.LauncherAlias") }

    /** Storage Access Framework picker for the user's question file. */
    private val pickBankFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importBank(uri)
        }

    /** Result of the system's "activate device admin?" screen. */
    private val requestAdmin =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshStealth()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        statusDot = findViewById(R.id.statusDot)
        serviceStatus = findViewById(R.id.serviceStatus)
        serviceHint = findViewById(R.id.serviceHint)
        durationValue = findViewById(R.id.durationValue)
        bankName = findViewById(R.id.bankName)
        bankDetail = findViewById(R.id.bankDetail)
        blockedCount = findViewById(R.id.blockedCount)
        blockedNames = findViewById(R.id.blockedNames)
        protectSwitch = findViewById(R.id.protectSwitch)
        hideSwitch = findViewById(R.id.hideSwitch)
        reopenHint = findViewById(R.id.reopenHint)

        dpm = getSystemService(DevicePolicyManager::class.java)
        setupStealthControls()

        findViewById<MaterialButton>(R.id.serviceButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        val slider = findViewById<Slider>(R.id.durationSlider)
        slider.valueFrom = Prefs.MIN_UNLOCK_MINUTES.toFloat()
        slider.valueTo = Prefs.MAX_UNLOCK_MINUTES.toFloat()
        // A value saved under the old 120-minute cap could sit outside the range and crash the slider.
        val minutes = Prefs.unlockMinutes(this).coerceIn(Prefs.MIN_UNLOCK_MINUTES, Prefs.MAX_UNLOCK_MINUTES)
        slider.value = minutes.toFloat()
        durationValue.text = minutes.toString()
        slider.addOnChangeListener { _, value, fromUser ->
            val minutes = value.toInt()
            durationValue.text = minutes.toString()
            if (fromUser) Prefs.setUnlockMinutes(this, minutes)
        }

        findViewById<MaterialButton>(R.id.loadBankButton).setOnClickListener {
            // Plenty of file providers mislabel .json, so accept anything and validate on read.
            pickBankFile.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        findViewById<MaterialButton>(R.id.buildQbButton).setOnClickListener {
            startActivity(Intent(this, BuildQbActivity::class.java))
        }

        findViewById<MaterialCardView>(R.id.appsCard).setOnClickListener {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }

        // Warm the app list so the picker opens instantly and we can name blocked apps.
        InstalledApps.load(this) { if (!isFinishing) refreshBlockedApps() }
    }

    override fun onResume() {
        super.onResume()
        refreshServiceStatus()
        refreshBank()
        refreshBlockedApps()
        refreshStealth()
    }

    private fun setupStealthControls() {
        // OnClickListener (not OnCheckedChange) so programmatic refreshes never re-fire the action.
        protectSwitch.setOnClickListener {
            if (dpm.isAdminActive(adminComponent)) {
                dpm.removeActiveAdmin(adminComponent)
                refreshStealth()
            } else {
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                    .putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        getString(R.string.hint_uninstall_protection)
                    )
                requestAdmin.launch(intent)
                refreshStealth() // keep the switch showing the real state until admin is granted
            }
        }

        hideSwitch.setOnClickListener {
            if (isIconHidden()) {
                setIconHidden(false)
                refreshStealth()
            } else {
                MaterialAlertDialogBuilder(this)
                    .setTitle("Hide FocusGate?")
                    .setMessage(getString(R.string.hint_reopen_code))
                    .setPositiveButton("Hide") { _, _ ->
                        setIconHidden(true)
                        promptAddReopenTile()
                        refreshStealth()
                    }
                    .setNegativeButton("Cancel", null)
                    .setOnDismissListener { refreshStealth() }
                    .show()
                refreshStealth() // don't leave the switch flipped on until they confirm
            }
        }

        findViewById<MaterialButton>(R.id.removeButton).setOnClickListener { confirmRemoveApp() }
    }

    /** The deliberate, and only, full-deletion pathway — behind a confirmation on purpose. */
    private fun confirmRemoveApp() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.remove_confirm_title)
            .setMessage(R.string.remove_confirm_message)
            .setPositiveButton(R.string.remove_confirm_yes) { _, _ -> removeApp() }
            .setNegativeButton("Keep it", null)
            .show()
    }

    /** Ask the system to drop the reopen tile into Quick Settings so it's there when needed. */
    private fun promptAddReopenTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val statusBar = getSystemService(StatusBarManager::class.java) ?: return
        statusBar.requestAddTileService(
            ComponentName(this, ReopenTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_tile),
            mainExecutor
        ) { /* result code — nothing to do either way */ }
    }

    private fun refreshStealth() {
        protectSwitch.isChecked = dpm.isAdminActive(adminComponent)
        val hidden = isIconHidden()
        hideSwitch.isChecked = hidden
        reopenHint.isVisible = hidden
    }

    private fun isIconHidden(): Boolean =
        packageManager.getComponentEnabledSetting(launcherAlias) ==
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    private fun setIconHidden(hidden: Boolean) {
        val state = if (hidden) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        // DONT_KILL_APP: toggling our own component must not tear down this process.
        packageManager.setComponentEnabledSetting(launcherAlias, state, PackageManager.DONT_KILL_APP)
    }

    private fun removeApp() {
        // Clear both guards first, then hand off to the system uninstaller.
        if (dpm.isAdminActive(adminComponent)) dpm.removeActiveAdmin(adminComponent)
        setIconHidden(false)
        startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
    }

    private fun refreshServiceStatus() {
        val enabled = isServiceEnabled()
        val tint = getColor(if (enabled) R.color.blue_400 else R.color.danger)
        statusDot.backgroundTintList = ColorStateList.valueOf(tint)
        serviceStatus.text = if (enabled) "Gate active" else "Gate off"
        serviceHint.text = if (enabled) {
            "Your selected apps will ask a question before they open."
        } else {
            "Turn on \"${getString(R.string.app_name)}\" under Installed apps in " +
                "accessibility settings — until then nothing is blocked."
        }
    }

    private fun refreshBank() {
        val imported = QuestionBank.hasImportedBank(this)
        val saved = Prefs.bankName(this)
        val count = QuestionBank.questionCount(this)

        bankName.text = if (imported && saved != null) saved else "Built-in sample"
        bankDetail.text = if (imported) {
            "$count ${plural(count, "question")} ready."
        } else {
            "$count sample ${plural(count, "question")}. Tap Build Your QB to generate your own " +
                "with an AI, then Load file to use it."
        }
    }

    private fun refreshBlockedApps() {
        val blocked = Prefs.blockedPackages(this)
        blockedCount.text = when (blocked.size) {
            0 -> "No apps selected"
            1 -> "1 app gated"
            else -> "${blocked.size} apps gated"
        }
        blockedNames.text = if (blocked.isEmpty()) {
            "Tap to choose which apps to gate"
        } else {
            InstalledApps.labelsFor(blocked).joinToString(", ")
        }
    }

    private fun importBank(uri: Uri) {
        val name = displayName(uri) ?: "question bank"
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalArgumentException("That file could not be opened.")
            val count = QuestionBank.install(this, json)
            Prefs.setBankName(this, name)
            refreshBank()
            Toast.makeText(this, "Loaded $count questions from $name", Toast.LENGTH_LONG).show()
        } catch (e: IllegalArgumentException) {
            showBankError(e.message ?: "That file could not be read.")
        } catch (e: Exception) {
            showBankError("That file could not be read: ${e.message}")
        }
    }

    private fun showBankError(message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Couldn't load that bank")
            .setMessage("$message\n\nThe previous question bank is still in use.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun displayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0)
            }
        return null
    }

    private fun isServiceEnabled(): Boolean {
        val expected = ComponentName(this, AppBlockerAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        for (entry in splitter) {
            if (ComponentName.unflattenFromString(entry) == expected) return true
        }
        return false
    }

    private fun plural(count: Int, word: String) = if (count == 1) word else "${word}s"
}
