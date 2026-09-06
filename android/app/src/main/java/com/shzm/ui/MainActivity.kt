package com.shzm.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shzm.ShzmApplication
import com.shzm.ui.theme.ShzmTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ShzmApplication

        setContent {
            ShzmTheme {
                AppNavigation(app = app)
            }
        }
    }
}
