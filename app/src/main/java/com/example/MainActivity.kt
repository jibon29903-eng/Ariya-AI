package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.AppContainer
import com.example.security.configureAppCheck
import com.example.service.AriyaFloatingBubbleService
import com.example.ui.AriyaApp
import com.example.ui.FloatingLaunchPayload
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private val launchPayloadState = MutableStateFlow<FloatingLaunchPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        appContainer = AppContainer(applicationContext)
        extractFloatingLaunchPayload(intent)

        enableEdgeToEdge()
        setContent {
            val payload = launchPayloadState.collectAsStateWithLifecycle().value
            AriyaApp(
                container = appContainer,
                launchPayload = payload,
                onConsumeLaunchPayload = { launchPayloadState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractFloatingLaunchPayload(intent)
    }

    private fun extractFloatingLaunchPayload(intent: Intent?) {
        intent ?: return
        val route = intent.getStringExtra(AriyaFloatingBubbleService.EXTRA_NAV_ROUTE)
        val autoListen = intent.getBooleanExtra(AriyaFloatingBubbleService.EXTRA_AUTO_LISTEN, false)
        val quickCommand = intent.getStringExtra(AriyaFloatingBubbleService.EXTRA_QUICK_COMMAND)
        if (!route.isNullOrBlank() || autoListen || !quickCommand.isNullOrBlank()) {
            launchPayloadState.value = FloatingLaunchPayload(
                route = route,
                autoListen = autoListen,
                quickCommand = quickCommand,
                nonce = System.nanoTime()
            )
        }
    }

    override fun onDestroy() {
        if (::appContainer.isInitialized) {
            appContainer.speechManager.destroy()
        }
        super.onDestroy()
    }
}
