package com.geminiclimobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class InstallationLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPreferences.applyTo(this)
        val app = application as GeminiMobileApp
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                val fullscreen = remember { mutableStateOf(UiPreferences.isImmersiveEnabled(this@InstallationLogActivity)) }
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
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Ambiente e ferramentas", fontWeight = FontWeight.SemiBold)
                                    Text("${app.setupPercent}%", fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { app.setupPercent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "${app.setupTasks.count { it.status == "completed" }} de ${app.setupTasks.size} etapas concluídas • faltam ${app.setupTasks.count { it.status != "completed" }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                app.setupTasks.forEach { task ->
                                    val marker = when (task.status) {
                                        "completed" -> "✓"
                                        "running" -> "●"
                                        "failed" -> "!"
                                        else -> "○"
                                    }
                                    Text(
                                        "$marker  ${task.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (task.status == "completed") MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (app.setupError.isNotBlank()) {
                                    Text(app.setupError, color = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = { scope.launch { prepareEnvironment(this@InstallationLogActivity, app) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !app.setupIsRunning && !app.environmentPrepared && app.bootstrapSucceeded
                                ) {
                                    Text(
                                        when {
                                            app.setupIsRunning -> "Instalação em andamento..."
                                            app.environmentPrepared -> "Ambiente já preparado"
                                            app.setupPercent > 0 -> "Continuar / reparar instalação"
                                            else -> "Preparar ambiente e instalar tudo"
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Tela cheia")
                                        Text(
                                            "Ocultar barras do Android nesta tela.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = fullscreen.value,
                                        onCheckedChange = { enabled ->
                                            fullscreen.value = enabled
                                            UiPreferences.setImmersiveEnabled(this@InstallationLogActivity, enabled)
                                            UiPreferences.applyTo(this@InstallationLogActivity)
                                        }
                                    )
                                }
                            }
                        }

                        Text("Saída do terminal", fontWeight = FontWeight.SemiBold)
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
                        ) {
                            Text(
                                text = logText.ifBlank {
                                    "Nenhum comando foi executado. Use o botão acima para instalar e acompanhar todas as etapas aqui."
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
