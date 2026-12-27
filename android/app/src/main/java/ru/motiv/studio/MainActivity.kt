package ru.motiv.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.motiv.studio.ui.MotivApp
import ru.motiv.studio.ui.theme.MotivTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MotivTheme {
                MotivApp()
            }
        }
    }
}
