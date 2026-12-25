package com.nayze.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nayze.studio.preview.PreviewScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NayzeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PreviewScreen()
                }
            }
        }
    }
}

@Composable
private fun NayzeTheme(content: @Composable () -> Unit) {
    // Palet sementara. PRD belum menentukan warna, jadi ini belum final.
    MaterialTheme(colorScheme = darkColorScheme(), content = content)
}
