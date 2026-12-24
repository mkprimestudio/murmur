package app.murmur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.murmur.ui.FamilyTheme
import app.murmur.ui.MurmurApp

/** Murmur's accent: a warm clay, one of the family's accents. */
val MurmurAccent = androidx.compose.ui.graphics.Color(0xFF9C5A3C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            FamilyTheme(accent = MurmurAccent) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MurmurApp(accent = MurmurAccent)
                }
            }
        }
    }
}
