package app.murmur.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.murmur.WavFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

data class MurmurState(
    val fileName: String? = null,
    val wav: WavFile? = null,
    val startFrame: Int = 0,
    val endFrame: Int = 0,
    val message: String? = null,
    val error: String? = null
)

fun clock(seconds: Double): String {
    val total = seconds.coerceAtLeast(0.0)
    val minutes = (total / 60).toInt()
    val rest = total - minutes * 60
    return "%d:%04.1f".format(minutes, rest)
}

/** Peaks for the waveform: one value per bucket, 0..1. */
fun peaks(samples: FloatArray, channels: Int, buckets: Int): FloatArray {
    if (buckets <= 0) return FloatArray(0)
    val frames = if (channels > 0) samples.size / channels else 0
    if (frames == 0) return FloatArray(buckets)
    val out = FloatArray(buckets)
    for (b in 0 until buckets) {
        val from = (frames.toLong() * b / buckets).toInt()
        val to = (frames.toLong() * (b + 1) / buckets).toInt().coerceAtMost(frames)
        var peak = 0f
        var i = from
        while (i < to) {
            val v = abs(samples[i * channels])
            if (v > peak) peak = v
            i++
        }
        out[b] = peak.coerceIn(0f, 1f)
    }
    return out
}

@Composable
fun MurmurApp(accent: Color) {
    var state by remember { mutableStateOf(MurmurState()) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "audio.wav"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    name to WavFile.parse(bytes)
                }
            }
            state = loaded.fold(
                onSuccess = { (name, wav) ->
                    MurmurState(fileName = name, wav = wav, startFrame = 0, endFrame = wav.frames())
                },
                onFailure = { MurmurState(error = "That file is not a WAV this app can read.") }
            )
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val wav = state.wav
        if (uri == null || wav == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val slice = WavFile.slice(wav.samples, wav.channels, state.startFrame, state.endFrame)
                    val bytes = WavFile.toWav16(slice, wav.sampleRate, wav.channels)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    slice.size / wav.channels
                }
            }
            state = result.fold(
                onSuccess = { frames ->
                    state.copy(message = "Saved ${clock(frames.toDouble() / wav.sampleRate)} of audio.")
                },
                onFailure = { state.copy(error = "Could not save the trimmed file.") }
            )
        }
    }
    MurmurScreen(
        state = state,
        accent = accent,
        onPickFile = { picker.launch(arrayOf("audio/*", "audio/wav", "audio/x-wav")) },
        onRange = { s, e -> state = state.copy(startFrame = s, endFrame = e, message = null) },
        onSave = { saver.launch("murmur-trim.wav") }
    )
}

@Composable
fun MurmurScreen(
    state: MurmurState,
    accent: Color,
    onPickFile: () -> Unit,
    onRange: (Int, Int) -> Unit,
    onSave: () -> Unit
) {
    val wav = state.wav
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(12.dp))
            Text("Murmur", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Trim a WAV down to the part you want.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))

        FamilyCard(accentBar = accent) {
            SectionLabel("The file")
            Spacer(Modifier.height(8.dp))
            if (wav == null) {
                Text(
                    "Choose a .wav from your phone. It is read on the device — nothing is uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                FamilyButton("Choose a WAV", onPickFile)
            } else {
                Text(state.fileName ?: "audio.wav", style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${clock(wav.durationSeconds())} · ${wav.sampleRate / 1000} kHz · ${wav.channels} ch · ${wav.bitsPerSample}-bit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                FamilyButtonQuiet("Change file", onPickFile)
            }
            if (state.error != null) {
                Spacer(Modifier.height(12.dp))
                Text(state.error, style = MaterialTheme.typography.bodyMedium, color = accent)
            }
        }

        if (wav != null) {
            val frames = wav.frames()
            Spacer(Modifier.height(14.dp))
            FamilyCard {
                SectionLabel("Waveform")
                Spacer(Modifier.height(10.dp))
                Waveform(
                    samples = wav.samples,
                    channels = wav.channels,
                    startFrame = state.startFrame,
                    endFrame = state.endFrame,
                    accent = accent
                )
                Spacer(Modifier.height(14.dp))
                RangeSlider(
                    value = state.startFrame.toFloat()..state.endFrame.toFloat(),
                    onValueChange = { range ->
                        onRange(range.start.roundToInt(), range.endInclusive.roundToInt())
                    },
                    valueRange = 0f..frames.toFloat().coerceAtLeast(1f),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(clock(state.startFrame.toDouble() / wav.sampleRate), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(clock(state.endFrame.toDouble() / wav.sampleRate), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Keeping ${clock((state.endFrame - state.startFrame).toDouble() / wav.sampleRate)} of ${clock(wav.durationSeconds())}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(14.dp))
            FamilyButton("Save the trimmed WAV", onSave, Modifier.fillMaxWidth())
            if (state.message != null) {
                Spacer(Modifier.height(10.dp))
                Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "No internet permission. Your audio never leaves the phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun Waveform(
    samples: FloatArray,
    channels: Int,
    startFrame: Int,
    endFrame: Int,
    accent: Color,
    buckets: Int = 96,
    modifier: Modifier = Modifier
) {
    val values = remember(samples, channels, buckets) { peaks(samples, channels, buckets) }
    val frames = if (channels > 0) samples.size / channels else 0
    val faint = accent.copy(alpha = 0.22f)
    Canvas(modifier = modifier.fillMaxWidth().height(120.dp)) {
        val mid = size.height / 2
        val slot = size.width / buckets
        val barW = (slot * 0.6f).coerceAtLeast(1.5f)
        val startBucket = if (frames > 0) (startFrame.toFloat() / frames * buckets) else 0f
        val endBucket = if (frames > 0) (endFrame.toFloat() / frames * buckets) else buckets.toFloat()
        values.forEachIndexed { i, peak ->
            val h = (peak * (size.height * 0.9f)).coerceAtLeast(1.5f)
            val inside = i + 0.5f >= startBucket && i + 0.5f <= endBucket
            drawRoundRect(
                color = if (inside) accent else faint,
                topLeft = Offset(slot * i + (slot - barW) / 2f, mid - h / 2f),
                size = Size(barW, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
