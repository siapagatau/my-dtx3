package com.kendang.realpads

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Palet warna sama persis dengan versi web (flat, no green)
val BgColor = Color(0xFF111113)
val PanelColor = Color(0xFF3C3C3F)
val PadColor = Color(0xFF4D4D50)
val PadLineColor = Color(0xFF232325)
val PadTextColor = Color(0xFFA9A9AD)
val AccentColor = Color(0xFFC97A5F)
val AccentTextColor = Color(0xFF201512)
val CtrlPanelColor = Color(0xFF1C1C1E)
val TextDim = Color(0xFF8C8C90)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Fullscreen immersive: sembunyiin status bar & nav bar biar pad benar-benar full-screen
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        AudioEngine.nativeInit()
        setContent {
            MaterialTheme {
                PadScreen()
            }
        }
    }

    override fun onDestroy() {
        AudioEngine.nativeShutdown()
        super.onDestroy()
    }
}

@Composable
fun PadScreen() {
    var currentPreset by remember { mutableIntStateOf(1) }
    var selectedPad by remember { mutableStateOf<Int?>(null) }
    var flashingPad by remember { mutableStateOf<Int?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current

    // Sekali pas layar pertama kali muncul: balikin semua suara yang udah pernah
    // di-set sebelumnya (tersimpan di internal storage) ke native engine, biar
    // gak ilang walau apk sempet ditutup total.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            PresetStorage.loadAllIntoEngine(context)
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && selectedPad != null) {
            val pad = selectedPad!!
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            val wav = bytes?.let { WavLoader.parse(it) }
            if (wav != null && bytes != null) {
                // simpen dulu ke disk supaya persist, baru load ke engine
                PresetStorage.saveSample(context, currentPreset, pad, bytes)
                AudioEngine.nativeLoadSample(currentPreset, pad, wav.pcm, wav.channels)
            } else {
                Toast.makeText(context, "File WAV gak valid", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            val count = context.contentResolver.openOutputStream(uri)?.use { out ->
                PresetStorage.exportPreset(context, currentPreset, out)
            } ?: 0
            val msg = if (count > 0) "Preset P$currentPreset di-export ($count pad)" else "Preset P$currentPreset masih kosong"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val count = context.contentResolver.openInputStream(uri)?.use { input ->
                PresetStorage.importPreset(context, currentPreset, input)
            } ?: 0
            val msg = if (count > 0) "Preset P$currentPreset di-load ($count pad)" else "Gak ada pad valid di file ini"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(flashingPad) {
        if (flashingPad != null) {
            delay(90)
            flashingPad = null
        }
    }

    fun onPadDown(id: Int) {
        // Trigger duluan sebelum apa-apa lagi -> ini yang bikin gak ada delay terasa
        AudioEngine.nativeTrigger(currentPreset, id)
        flashingPad = id
        selectedPad = id
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgColor)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            PadGrid(
                currentPreset = currentPreset,
                flashingPad = flashingPad,
                selectedPad = selectedPad,
                onPadDown = { onPadDown(it) },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            // strip kontrol tipis di bawah, gak makan banyak ruang dari pad
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CtrlPanelColor)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetRow(currentPreset, Modifier.weight(1f)) { currentPreset = it }

                Spacer(Modifier.width(6.dp))

                Button(
                    onClick = {
                        if (selectedPad != null) filePicker.launch(arrayOf("audio/wav", "audio/x-wav"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentColor, contentColor = AccentTextColor),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text(
                        if (selectedPad != null) "SET SUARA - PAD $selectedPad" else "PILIH PAD DULU",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.width(6.dp))

                Button(
                    onClick = { exportLauncher.launch("preset_p$currentPreset.zip") },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColor, contentColor = PadTextColor),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(0.65f)
                ) {
                    Text("EXPORT", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1)
                }

                Spacer(Modifier.width(6.dp))

                Button(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColor, contentColor = PadTextColor),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(0.65f)
                ) {
                    Text("LOAD", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun PadGrid(
    currentPreset: Int,
    flashingPad: Int?,
    selectedPad: Int?,
    onPadDown: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 3 kolom x 4 baris: pipih, besar, besar, pipih -> sama seperti layout DTX-Multi 12
    // full-bleed: gak ada margin luar, cuma garis tipis (seam) antar pad
    val rowWeights = listOf(0.85f, 2f, 2f, 0.85f)
    var padId = 1

    Column(
        modifier = modifier
            .background(PadLineColor)
            .padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        rowWeights.forEach { weight ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(weight),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(3) {
                    val id = padId++
                    Pad(
                        id = id,
                        flashing = flashingPad == id,
                        selected = selectedPad == id,
                        onDown = onPadDown,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
fun Pad(id: Int, flashing: Boolean, selected: Boolean, onDown: (Int) -> Unit, modifier: Modifier = Modifier) {
    val bg = if (flashing) AccentColor else PadColor
    val fg = if (flashing) AccentTextColor else PadTextColor

    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(3.dp))
            .then(
                if (selected) Modifier.border(2.dp, AccentColor, RoundedCornerShape(3.dp)) else Modifier
            )
            .pointerInput(id) {
                // deteksi ACTION_DOWN langsung, jangan nunggu ACTION_UP kayak onClick biasa
                detectTapGestures(onPress = { onDown(id) })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(text = "$id", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun PresetRow(current: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        (1..4).forEach { p ->
            val active = current == p
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (active) AccentColor else CtrlPanelColor, RoundedCornerShape(4.dp))
                    .padding(vertical = 9.dp)
                    .pointerInput(p) {
                        detectTapGestures(onPress = { onSelect(p) })
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "P$p",
                    color = if (active) AccentTextColor else TextDim,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp
                )
            }
        }
    }
}
