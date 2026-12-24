package app.murmur

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.murmur.ui.FamilyTheme
import app.murmur.ui.MurmurScreen
import app.murmur.ui.MurmurState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    private fun voice(): WavFile {
        val rate = 16000
        val frames = rate * 7
        val samples = FloatArray(frames)
        for (i in 0 until frames) {
            val t = i.toDouble() / rate
            val envelope = when {
                t < 0.4 -> 0.05
                t < 2.2 -> 0.35 + 0.25 * sin(2 * PI * 3 * t)
                t < 2.6 -> 0.02
                t < 5.4 -> 0.5 + 0.3 * sin(2 * PI * 2.2 * t)
                else -> 0.04
            }
            samples[i] = (envelope * sin(2 * PI * 180 * t)).toFloat()
        }
        return WavFile.parse(WavFile.toWav16(samples, rate, 1))
    }

    @Test
    fun trimScreenRenders() {
        val wav = voice()
        render("/tmp/murmur.png", MurmurState(fileName = "voice-note.wav", wav = wav,
            startFrame = (wav.frames() * 0.10).toInt(), endFrame = (wav.frames() * 0.62).toInt()))
    }

    @Test
    fun emptyScreenRenders() {
        render("/tmp/murmur-empty.png", MurmurState())
    }

    private fun render(path: String, state: MurmurState) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        activity.actionBar?.hide()
        activity.setContent {
            FamilyTheme(accent = MurmurAccent) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MurmurScreen(state = state, accent = MurmurAccent, onPickFile = {}, onRange = { _, _ -> }, onSave = {})
                }
            }
        }
        ShadowLooper.idleMainLooper()
        val root: View = activity.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2100, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1080, 2100)
        val bitmap = Bitmap.createBitmap(1080, 2100, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        FileOutputStream(path).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(1080, bitmap.width)
    }
}
