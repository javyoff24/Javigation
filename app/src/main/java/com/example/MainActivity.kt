package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.navigation.JavigationRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as JavigationApp).container
        setContent { JavigationRoot(container = appContainer) }
    }

    override fun onDestroy() {
        if (isFinishing) (application as JavigationApp).container.voiceNavigator.shutdown()
        super.onDestroy()
    }
}
