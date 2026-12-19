package org.vpndetour.app

import android.Manifest
import android.app.AlertDialog
import android.app.Application
import android.content.DialogInterface
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32, 33])
class PanelScreenTest {
    private val application = ApplicationProvider.getApplicationContext<DetourApp>()
    private val control = "custom(org.vpndetour.app/.PanelControl)"
    private val system = FakePanelSystem().apply { tiles = "wifi" }
    private val store = PreferenceStore(application)

    @Before
    fun useFakeSystem() {
        application.panelSetting = PanelSetting(system, store, application.packageName, PanelControl::class.java.name)
    }

    private fun open(): ActivityController<MainActivity> = Robolectric.buildActivity(MainActivity::class.java).setup()

    private fun openAnswered(): ActivityController<MainActivity> {
        store.offerAnswered = true
        return open()
    }

    private fun ActivityController<MainActivity>.panel() = get().findViewById<Switch>(R.id.panel)

    private fun ActivityController<MainActivity>.message(): String? =
        get().findViewById<TextView>(R.id.panel_message).takeIf { it.visibility == View.VISIBLE }?.text?.toString()

    private fun ActivityController<MainActivity>.endNotificationRequest() {
        if (Build.VERSION.SDK_INT >= 33) {
            get().onRequestPermissionsResult(0, arrayOf(Manifest.permission.POST_NOTIFICATIONS), intArrayOf(PackageManager.PERMISSION_DENIED))
        }
    }

    private fun latestDialog(): AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()

    private fun AlertDialog.text() = shadowOf(this).message.toString()

    @Test
    fun `S4 after installation the setting is off`() {
        assertFalse(openAnswered().panel().isChecked)
    }

    @Test
    fun `S3 the panel setting is below the routing switch`() {
        val screen = openAnswered()
        val routingRow = screen.get().findViewById<View>(R.id.routing).parent as View
        val panelRow = screen.panel().parent as View
        val card = routingRow.parent as ViewGroup
        assertEquals(card, panelRow.parent)
        assertTrue(card.indexOfChild(panelRow) > card.indexOfChild(routingRow))
    }

    @Test
    fun `S4 switching the setting on adds the control and shows the setting on`() {
        val screen = openAnswered()
        screen.panel().performClick()
        assertTrue(screen.panel().isChecked)
        assertEquals("wifi,$control", system.tiles)
        assertNull(screen.message())
    }

    @Test
    fun `S4 the setting keeps its state across a restart`() {
        openAnswered().panel().performClick()
        assertTrue(PreferenceStore(application).panelOn)
        assertTrue(open().panel().isChecked)
    }

    @Test
    fun `S4 the switch shows on until the request ends`() {
        system.sdk = 33
        val screen = openAnswered()
        screen.panel().performClick()
        assertTrue(screen.panel().isChecked)
        assertFalse(store.panelOn)
        system.requests.single()(true)
        assertTrue(screen.panel().isChecked)
        assertTrue(store.panelOn)
    }

    @Test
    fun `S4 an adding ending with the setting off shows the not-added message until the screen is next shown`() {
        system.sdk = 33
        val screen = openAnswered()
        screen.panel().performClick()
        system.requests.single()(false)
        assertFalse(screen.panel().isChecked)
        assertEquals("The control was not added to the panel", screen.message())
        screen.pause().stop().start().resume()
        assertNull(screen.message())
    }

    @Test
    fun `S4 a request ending after the screen is recreated shows its result on the new screen`() {
        system.sdk = 33
        val screen = openAnswered()
        screen.panel().performClick()
        screen.recreate()
        system.requests.single()(false)
        assertFalse(screen.panel().isChecked)
        assertTrue(screen.panel().isEnabled)
        assertEquals("The control was not added to the panel", screen.message())
    }

    @Test
    fun `S4 the not-added message stays until the setting is next switched`() {
        system.tiles = null
        val screen = openAnswered()
        screen.panel().performClick()
        assertEquals("The control was not added to the panel", screen.message())
        system.tiles = "wifi"
        screen.panel().performClick()
        assertNull(screen.message())
    }

    @Test
    fun `S4 while the adding waits the screen says so, and the grant adds the control within 5 seconds`() {
        system.permitted = false
        val screen = openAnswered()
        screen.panel().performClick()
        assertTrue(screen.panel().isChecked)
        assertEquals(
            "The control is added to the panel once the permission below is granted and this screen is shown",
            screen.message(),
        )
        system.permitted = true
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        assertEquals("wifi,$control", system.tiles)
        assertNull(screen.message())
    }

    @Test
    fun `S4 the waiting adding runs when the screen is shown with the grant present`() {
        system.permitted = false
        openAnswered().panel().performClick()
        system.permitted = true
        open()
        assertEquals("wifi,$control", system.tiles)
    }

    @Test
    fun `S4 switching the setting off withdraws the control and shows the hint with OK`() {
        val screen = openAnswered()
        screen.panel().performClick()
        screen.panel().performClick()
        assertFalse(screen.panel().isChecked)
        assertNull(screen.message())
        assertEquals("wifi", system.tiles)
        assertFalse(system.enabled)
        val hint = latestDialog()!!
        assertTrue(hint.isShowing)
        assertEquals("If the control is still in the pulled-down panel, take it out in the panel editor.", hint.text())
        assertEquals("OK", hint.getButton(DialogInterface.BUTTON_POSITIVE).text.toString())
        assertEquals(View.GONE, hint.getButton(DialogInterface.BUTTON_NEGATIVE).visibility)
    }

    @Test
    fun `S4 the hint stays shown when the screen is recreated`() {
        val screen = openAnswered()
        screen.panel().performClick()
        screen.panel().performClick()
        val first = latestDialog()!!
        screen.recreate()
        val hint = latestDialog()!!
        assertTrue(hint !== first)
        assertTrue(hint.isShowing)
        assertEquals("If the control is still in the pulled-down panel, take it out in the panel editor.", hint.text())
    }

    @Test
    fun `S4 the hint answered with OK is not shown again when the screen is recreated`() {
        val screen = openAnswered()
        screen.panel().performClick()
        screen.panel().performClick()
        val first = latestDialog()!!
        first.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        screen.recreate()
        assertTrue(latestDialog() === first)
    }

    @Test
    fun `S4 the hint is shown also without the grant`() {
        system.permitted = false
        val screen = openAnswered()
        screen.panel().performClick()
        screen.panel().performClick()
        assertEquals("If the control is still in the pulled-down panel, take it out in the panel editor.", latestDialog()!!.text())
    }

    @Test
    fun `S4 the first start offers the control with Add and Not now after the notification request`() {
        val screen = open()
        if (Build.VERSION.SDK_INT >= 33) {
            assertNull(latestDialog())
            screen.endNotificationRequest()
        }
        val offer = latestDialog()!!
        assertTrue(offer.isShowing)
        assertEquals("Add the VPN Detour control to the pulled-down panel? It switches routing without opening the app.", offer.text())
        assertEquals("Add", offer.getButton(DialogInterface.BUTTON_POSITIVE).text.toString())
        assertEquals("Not now", offer.getButton(DialogInterface.BUTTON_NEGATIVE).text.toString())
    }

    private fun answerOffer(answer: (AlertDialog) -> Unit): ActivityController<MainActivity> {
        val screen = open()
        screen.endNotificationRequest()
        answer(latestDialog()!!)
        shadowOf(Looper.getMainLooper()).idle()
        return screen
    }

    @Test
    fun `S4 Add switches the setting on`() {
        val screen = answerOffer { it.getButton(DialogInterface.BUTTON_POSITIVE).performClick() }
        assertTrue(screen.panel().isChecked)
        assertTrue(store.offerAnswered)
        assertEquals("wifi,$control", system.tiles)
    }

    @Test
    fun `S4 Not now leaves the setting off`() {
        val screen = answerOffer { it.getButton(DialogInterface.BUTTON_NEGATIVE).performClick() }
        assertFalse(screen.panel().isChecked)
        assertTrue(store.offerAnswered)
    }

    @Test
    fun `S4 Back leaves the setting off and answers the offer`() {
        val screen = answerOffer { it.onBackPressed() }
        assertFalse(screen.panel().isChecked)
        assertTrue(store.offerAnswered)
    }

    @Test
    fun `S4 a tap outside the offer leaves the setting off and answers the offer`() {
        val screen = answerOffer {
            assertTrue(shadowOf(it).isCancelableOnTouchOutside)
            it.cancel()
        }
        assertFalse(screen.panel().isChecked)
        assertTrue(store.offerAnswered)
    }

    @Test
    fun `S4 an answered offer is not shown again`() {
        answerOffer { it.getButton(DialogInterface.BUTTON_NEGATIVE).performClick() }
        ShadowAlertDialog.reset()
        open().endNotificationRequest()
        assertNull(latestDialog())
    }

    @Test
    fun `S4 an unanswered offer is shown each time the screen is shown`() {
        open().apply { endNotificationRequest() }.destroy()
        ShadowAlertDialog.reset()
        open().endNotificationRequest()
        assertTrue(latestDialog()!!.isShowing)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `S6 the panel texts are in Russian when the device is in Russian`() {
        system.tiles = null
        val screen = open()
        screen.endNotificationRequest()
        val texts = mutableListOf(latestDialog()!!.text())
        latestDialog()!!.cancel()
        screen.panel().performClick()
        texts += screen.message()!!
        system.tiles = "wifi"
        screen.panel().performClick()
        screen.panel().performClick()
        texts += latestDialog()!!.text()
        texts += latestDialog()!!.getButton(DialogInterface.BUTTON_POSITIVE).text.toString()
        system.permitted = false
        screen.panel().performClick()
        texts += screen.message()!!
        assertTrue(texts.toString(), texts.all { text -> text.any { it in 'а'..'я' || it in 'А'..'Я' } })
    }
}
