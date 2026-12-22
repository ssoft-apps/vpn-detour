package org.vpndetour.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var router: Router
    private lateinit var store: PreferenceStore
    private lateinit var state: TextView
    private lateinit var routing: Switch
    private lateinit var address: EditText
    private lateinit var port: EditText
    private lateinit var clientHint: TextView
    private lateinit var save: Button
    private lateinit var grantCard: View
    private lateinit var grant: TextView
    private lateinit var panelSetting: PanelSetting
    private lateinit var panel: Switch
    private lateinit var panelMessage: TextView
    private lateinit var statusBar: Switch
    private lateinit var setup: Setup
    private lateinit var setupButton: Button
    private lateinit var setupMessage: TextView
    private lateinit var leftOn: TextView
    private var notAdded = false
    private var permissionRequestRuns = false
    private var offer: AlertDialog? = null
    private var hint: AlertDialog? = null
    private val addingListener: (AddingResult) -> Unit = ::onAdded
    private val setupListener: () -> Unit = ::show
    private val handler = Handler(Looper.getMainLooper())
    private val proxyWatch = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            syncWatch()
            show()
        }
    }
    private val storeWatch = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> show() }
    private val grantWatch = object : Runnable {
        override fun run() {
            if (!panelSetting.resumeWaiting() && panelSetting.waits) handler.postDelayed(this, GRANT_CHECK_MILLIS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        router = router()
        store = PreferenceStore(this)
        state = findViewById(R.id.state)
        routing = findViewById(R.id.routing)
        address = findViewById(R.id.address)
        port = findViewById(R.id.port)
        clientHint = findViewById(R.id.client_hint)
        grantCard = findViewById(R.id.grant)
        grant = findViewById(R.id.grant_command)
        panelSetting = panelSetting()
        panel = findViewById(R.id.panel)
        panelMessage = findViewById(R.id.panel_message)
        panel.setOnCheckedChangeListener { _, checked ->
            if (checked != panelShownOn()) {
                if (checked) switchPanelOn() else switchPanelOff()
            }
        }

        statusBar = findViewById(R.id.status_bar)
        statusBar.setOnCheckedChangeListener { _, checked ->
            if (checked != stateNotificationShown()) {
                statusBar.isChecked = !checked
                openStateNotificationSettings()
            }
        }

        setup = setup()
        setupMessage = findViewById(R.id.setup_message)
        leftOn = findViewById(R.id.left_on)
        setupButton = findViewById(R.id.setup)
        setupButton.setOnClickListener {
            // The same button starts and cancels, so a double tap would undo itself.
            setupButton.isEnabled = false
            handler.postDelayed({ setupButton.isEnabled = true }, SETUP_TAP_MILLIS)
            if (setup.running) cancelSetup() else startSetup()
        }

        address.setText(store.endpoint?.host ?: THIS_DEVICE)
        port.setText(store.endpoint?.port?.toString())
        routing.setOnCheckedChangeListener { _, checked ->
            if (checked != router.state().isWatched()) {
                router.toggle()
                syncWatch()
                show()
            }
        }
        save = findViewById(R.id.save)
        save.setOnClickListener {
            val saved = router.save(address.text.toString(), port.text.toString())
            syncWatch()
            Toast.makeText(this, if (saved) R.string.message_saved else R.string.message_invalid, Toast.LENGTH_LONG).show()
            if (saved) {
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(save.windowToken, 0)
                address.clearFocus()
                port.clearFocus()
            }
            show()
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = showClient()
        }
        address.addTextChangedListener(watcher)
        port.addTextChangedListener(watcher)
        permissionRequestRuns = savedInstanceState?.getBoolean(KEY_PERMISSION_REQUEST_RUNS) ?: false
        if (savedInstanceState?.getBoolean(KEY_HINT_SHOWN) == true) showHint()
        if (Build.VERSION.SDK_INT >= 33 && !store.notificationsAsked) {
            store.notificationsAsked = true
            permissionRequestRuns = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    override fun onStart() {
        super.onStart()
        notAdded = false
        panelSetting.listener = addingListener
        if (panelSetting.waits) handler.postDelayed(grantWatch, GRANT_CHECK_MILLIS)
        contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.HTTP_PROXY), false, proxyWatch)
        store.follow(storeWatch)
        setup.listener = setupListener
    }

    override fun onResume() {
        super.onResume()
        panelSetting.resumeWaiting()
        syncWatch()
        show()
        offerPanel()
    }

    override fun onStop() {
        handler.removeCallbacks(grantWatch)
        contentResolver.unregisterContentObserver(proxyWatch)
        store.unfollow(storeWatch)
        if (setup.listener === setupListener) setup.listener = null
        if (panelSetting.listener === addingListener) panelSetting.listener = null
        super.onStop()
    }

    override fun onDestroy() {
        offer?.dismiss()
        hint?.dismiss()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PERMISSION_REQUEST_RUNS, permissionRequestRuns)
        outState.putBoolean(KEY_HINT_SHOWN, hint?.isShowing == true)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        permissionRequestRuns = false
        if (requestCode == REQUEST_SETUP && grantResults.isNotEmpty()) beginSetup() else offerPanel()
    }

    private fun startSetup() {
        val missing = missingSetupPermissions()
        if (missing.isEmpty()) return beginSetup()
        permissionRequestRuns = true
        requestPermissions(missing.toTypedArray(), REQUEST_SETUP)
    }

    private fun beginSetup() {
        getSystemService(NotificationManager::class.java).cancel(SetupService.END_NOTIFICATION_ID)
        if (setup.start()) {
            try {
                startForegroundService(Intent(this, SetupService::class.java))
                stepSettings(setup.step())?.let(::startActivity)
            } catch (e: IllegalStateException) {
                setup.fail(SetupFailure.STOPPED)
            }
        }
        show()
    }

    private fun cancelSetup() {
        setup.cancel()
        stopService(Intent(this, SetupService::class.java))
        show()
    }

    private fun offerPanel() {
        if (store.offerAnswered || offer != null || permissionRequestRuns) return
        offer = AlertDialog.Builder(this)
            .setMessage(R.string.dialog_panel_offer)
            .setPositiveButton(R.string.button_add) { _, _ ->
                store.offerAnswered = true
                switchPanelOn()
            }
            .setNegativeButton(R.string.button_not_now) { _, _ -> store.offerAnswered = true }
            .setOnCancelListener { store.offerAnswered = true }
            .create()
            .apply {
                setCanceledOnTouchOutside(true)
                show()
            }
    }

    private fun switchPanelOn() {
        notAdded = false
        panelSetting.switchOn()
        if (panelSetting.waits) {
            handler.removeCallbacks(grantWatch)
            handler.postDelayed(grantWatch, GRANT_CHECK_MILLIS)
        }
        show()
    }

    private fun switchPanelOff() {
        notAdded = false
        handler.removeCallbacks(grantWatch)
        panelSetting.switchOff()
        showHint()
        show()
    }

    private fun showHint() {
        hint = AlertDialog.Builder(this)
            .setMessage(R.string.dialog_panel_hint)
            .setPositiveButton(R.string.button_ok, null)
            .show()
    }

    private fun onAdded(result: AddingResult) {
        notAdded = result == AddingResult.NOT_ADDED
        show()
    }

    private fun panelShownOn() = panelSetting.isOn || panelSetting.adding

    private fun show() {
        val current = router.state()
        state.setText(
            when (current) {
                RoutingState.NOT_READY -> R.string.state_not_ready
                RoutingState.OFF -> if (router.refused()) R.string.state_refused else R.string.state_off
                RoutingState.ON -> R.string.state_on
                RoutingState.WAITING -> R.string.state_waiting
            },
        )
        routing.isEnabled = current != RoutingState.NOT_READY
        routing.isChecked = current.isWatched()
        state.setTextColor(getColor(if (current == RoutingState.ON) R.color.state_on else R.color.state_other))
        showClient()
        grantCard.visibility = if (hasSecureSettingsPermission()) View.GONE else View.VISIBLE
        grant.text = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
        showSetup()
        statusBar.isChecked = stateNotificationShown()
        panel.isChecked = panelShownOn()
        panel.isEnabled = !panelSetting.adding
        val message = when {
            notAdded -> R.string.message_panel_not_added
            panelSetting.waits -> R.string.message_panel_waiting
            else -> null
        }
        panelMessage.visibility = if (message == null) View.GONE else View.VISIBLE
        if (message != null) panelMessage.setText(message)
    }

    private fun showSetup() {
        val failure = setup.failure
        setupButton.visibility = if (setupPossible()) View.VISIBLE else View.GONE
        setupButton.setText(if (setup.running) R.string.button_cancel_setup else R.string.button_setup)
        setupMessage.showText(
            when {
                !setupPossible() -> getString(R.string.message_setup_impossible)
                failure != null -> getString(R.string.setup_failed, getString(failure.text))
                else -> null
            },
        )
        val names = setup.leftOn().joinToString { getString(it.text) }
        leftOn.showText(if (names.isEmpty()) null else getString(R.string.message_left_on, names))
    }

    private fun TextView.showText(value: String?) {
        visibility = if (value == null) View.GONE else View.VISIBLE
        text = value
    }

    private fun showClient() {
        val saved = store.endpoint
        clientHint.visibility = if (saved == null) View.VISIBLE else View.GONE
        save.isEnabled = address.text.toString().trim() != saved?.host.orEmpty() ||
            port.text.toString().trim() != saved?.port?.toString().orEmpty()
    }

    private companion object {
        const val REQUEST_SETUP = 1
        const val SETUP_TAP_MILLIS = 1000L
        const val GRANT_CHECK_MILLIS = 1000L
        const val KEY_PERMISSION_REQUEST_RUNS = "permission_request_runs"
        const val KEY_HINT_SHOWN = "hint_shown"
    }
}
