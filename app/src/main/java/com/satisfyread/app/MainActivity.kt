package com.satisfyread.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.ui.theme.SatisfyReadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SatisfyReadApp).container
        setContent {
            SatisfyReadTheme {
                PhaseOneScreen(container)
            }
        }
    }
}

@Composable
private fun PhaseOneScreen(container: AppContainer) {
    val settings by container.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = ReaderSettings())
    val availableVideos by container.videoRepository.observeAvailableCount()
        .collectAsStateWithLifecycle(initialValue = 0)

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "SatisfyRead",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "像刷短视频一样，听本地小说",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(32.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Phase 1 · 工程骨架已就绪",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "TTS 语速 ${settings.ttsSpeed}x · 白噪音 ${(settings.whiteNoiseVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "未看视频池 $availableVideos / ${settings.poolTarget}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Room + DataStore 已接通，视频流与朗读在后续阶段接入",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
