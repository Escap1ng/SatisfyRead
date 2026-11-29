package com.satisfyread.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.playback.tts.TtsPlaybackBus
import com.satisfyread.app.ui.navigation.SatisfyReadNavHost
import com.satisfyread.app.ui.theme.SatisfyReadTheme
import com.satisfyread.app.ui.tts.LocalTtsController
import com.satisfyread.app.ui.tts.rememberTtsController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container: AppContainer = (application as SatisfyReadApp).container
        setContent {
            SatisfyReadTheme {
                RequestNotificationPermission()
                val controller = rememberTtsController()
                CompositionLocalProvider(LocalTtsController provides controller) {
                    SatisfyReadNavHost(container)
                }
            }
        }
    }
}

@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val isPlaying by TtsPlaybackBus.state
        .map { it.isPlaying }
        .distinctUntilChanged()
        .collectAsStateWithLifecycle(initialValue = false)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
