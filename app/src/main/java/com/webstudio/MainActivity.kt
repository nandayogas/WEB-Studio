package com.webstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.webstudio.ui.WebStudioNavHost
import com.webstudio.ui.theme.WebStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WebStudioTheme { WebStudioNavHost() }
        }
    }
}
