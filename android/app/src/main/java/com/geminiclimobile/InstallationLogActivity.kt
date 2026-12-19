
package com.geminiclimobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class InstallationLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPreferences.applyTo(this)
        val app = application as GeminiMobileApp
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var immersiveFullscreen by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(UiPreferences.isImmersiveEnabled(this@InstallationLogActivity))
                }
                val scrollState = rememberScrollState()
                val logText = app.terminalExecutionLog
                LaunchedEffect(logText.length) {
                    scrollState.animateScrollTo(scrollState.maxValue)
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Execução do Terminal em Tempo Real",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    app.setupCurrentStep,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { finish() }) { Text("Voltar") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text("Tela cheia", style = MaterialTheme.typography.labelMedium)
                                Switch(
                                    checked = immersiveFullscreen,
                                    onCheckedChange = { enabled ->
                                        immersiveFullscreen = enabled
                                        UiPreferences.setImmersiveEnabled(this@InstallationLogActivity, enabled)
                                        UiPreferences.applyTo(this@InstallationLogActivity)
                                    }
                                )
                            }
                            Text(
                                if (app.setupIsRunning) "Em execução"
                                else if (app.setupError.isNotBlank()) "Interrompido"
                                else "Estado da execução",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text("${app.setupPercent}%", fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { app.setupPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = logText.ifBlank {
                                    "Nenhum comando foi executado nesta sessão. Inicie a preparação pela tela inicial para acompanhar a saída aqui."
                                },
                                modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(12.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UiPreferences.applyTo(this)
    }
}
