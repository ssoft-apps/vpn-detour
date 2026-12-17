package org.vpndetour.app

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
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
    private lateinit var save: Button
    private lateinit var grantCard: View
    private lateinit var grant: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        router = router()
        store = PreferenceStore(this)
        state = findViewById(R.id.state)
        routing = findViewById(R.id.routing)
        address = findViewById(R.id.address)
        port = findViewById(R.id.port)
        grantCard = findViewById(R.id.grant)
        grant = findViewById(R.id.grant_command)

        address.setText(store.endpoint?.host)
        port.setText(store.endpoint?.port?.toString())
        routing.setOnCheckedChangeListener { _, checked ->
            if (checked != router.state().isSwitchedOn()) {
                router.toggle()
                show()
            }
        }
        save = findViewById(R.id.save)
        save.setOnClickListener {
            val saved = router.save(address.text.toString(), port.text.toString())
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
            override fun afterTextChanged(s: Editable?) = showSave()
        }
        address.addTextChangedListener(watcher)
        port.addTextChangedListener(watcher)
        if (Build.VERSION.SDK_INT >= 33 && !store.notificationsAsked) {
            store.notificationsAsked = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    private fun show() {
        val current = router.state()
        state.setText(
            when (current) {
                RoutingState.NOT_READY -> R.string.state_not_ready
                RoutingState.OFF -> R.string.state_off
                RoutingState.ON -> R.string.state_on
                RoutingState.WAITING -> R.string.state_waiting
            },
        )
        routing.isEnabled = current != RoutingState.NOT_READY
        routing.isChecked = current.isSwitchedOn()
        state.setTextColor(getColor(if (current == RoutingState.ON) R.color.state_on else R.color.state_other))
        showSave()
        grantCard.visibility = if (hasSecureSettingsPermission()) View.GONE else View.VISIBLE
        grant.text = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    }

    private fun showSave() {
        val saved = store.endpoint
        save.isEnabled = address.text.toString().trim() != saved?.host.orEmpty() ||
            port.text.toString().trim() != saved?.port?.toString().orEmpty()
    }

    private fun RoutingState.isSwitchedOn() = this == RoutingState.ON || this == RoutingState.WAITING
}
