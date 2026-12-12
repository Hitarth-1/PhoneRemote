package com.example.phoneremote

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_ADVERTISE
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.Manifest.permission.POST_NOTIFICATIONS
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.phoneremote.ui.ConnectScreen
import com.example.phoneremote.ui.KeysScreen
import com.example.phoneremote.ui.MediaScreen
import com.example.phoneremote.ui.MouseScreen
import com.example.phoneremote.ui.NothingBottomBar
import com.example.phoneremote.ui.NothingColors
import com.example.phoneremote.ui.NothingTheme
import com.example.phoneremote.ui.NothingTopBar
import com.example.phoneremote.ui.PresenterScreen

class MainActivity : ComponentActivity() {

    private lateinit var hid: Hid
    private var currentTab = 0

    private val askPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hid.start()
    }

    private val askEnableBluetooth = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hid.start()
    }

    private val askDiscoverable = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hid.refreshBonded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        hid = Hid.getInstance(applicationContext)

        setContent {
            NothingTheme {
                PhoneRemoteRoot(
                    hid = hid,
                    onTabChanged = { currentTab = it },
                    onRequestPermissions = { requestNeededPermissions() },
                    onRequestDiscoverable = { launchDiscoverable() },
                    onRequestEnableBluetooth = { launchEnableBluetooth() }
                )
            }
        }

        requestNeededPermissions()
    }

    override fun onStart() {
        super.onStart()
        HidService.setAppInForeground(true)
    }

    override fun onResume() {
        super.onResume()
        HidService.setAppInForeground(true)
        hid.start()
    }

    override fun onStop() {
        HidService.setAppInForeground(false)
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing && hid.connectionState != ConnectionState.CONNECTED) {
            hid.stop()
        }
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (currentTab == 4 && hid.volumeSlideEnabled) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    hid.vibrateClick()
                    hid.key(0x4F) // Next slide
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    hid.vibrateClick()
                    hid.key(0x50) // Previous slide
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestNeededPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= 31) {
                add(BLUETOOTH_CONNECT)
                add(BLUETOOTH_SCAN)
                add(BLUETOOTH_ADVERTISE)
            } else {
                add(ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                add(POST_NOTIFICATIONS)
            }
        }
        HidCodec.safeRun {
            askPermissions.launch(perms.toTypedArray())
        }
    }

    private fun launchEnableBluetooth() {
        runCatching {
            askEnableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }

    private fun launchDiscoverable() {
        runCatching {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
            }
            askDiscoverable.launch(intent)
        }
    }
}

@Composable
internal fun PhoneRemoteRoot(
    hid: Hid,
    onTabChanged: (Int) -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestDiscoverable: () -> Unit,
    onRequestEnableBluetooth: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Black)
            .safeDrawingPadding()
    ) {
        NothingTopBar(
            connectionState = hid.connectionState,
            statusText = hid.status,
            onStatusClick = {
                tab = 0
                onTabChanged(0)
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (tab) {
                0 -> ConnectScreen(
                    hid = hid,
                    onRequestPermissions = onRequestPermissions,
                    onRequestDiscoverable = onRequestDiscoverable,
                    onRequestEnableBluetooth = onRequestEnableBluetooth
                )
                1 -> MouseScreen(hid)
                2 -> KeysScreen(hid)
                3 -> MediaScreen(hid)
                else -> PresenterScreen(hid)
            }
        }

        NothingBottomBar(
            selectedTab = tab,
            onSelect = {
                hid.vibrateClick()
                tab = it
                onTabChanged(it)
            }
        )
    }
}
