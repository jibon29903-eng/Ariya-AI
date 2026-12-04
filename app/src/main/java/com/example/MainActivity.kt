package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.di.AppContainer
import com.example.security.configureAppCheck
import com.example.ui.AriyaApp

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        appContainer = AppContainer(applicationContext)

        enableEdgeToEdge()
        setContent {
            AriyaApp(container = appContainer)
        }
    }

    override fun onDestroy() {
        if (::appContainer.isInitialized) {
            appContainer.speechManager.destroy()
        }
        super.onDestroy()
    }
}
