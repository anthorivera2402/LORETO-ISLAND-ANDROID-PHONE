package com.anthony.auraisland.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anthony.auraisland.BuildConfig
import com.anthony.auraisland.data.preferences.AppThemeMode
import com.anthony.auraisland.data.preferences.IslandSettings
import com.anthony.auraisland.ui.theme.AuraColors
import com.anthony.auraisland.ui.theme.GlassCard
import com.anthony.auraisland.ui.viewmodel.GeminiSettingsUiState
import com.anthony.auraisland.ui.viewmodel.UpdateUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(
    settings: IslandSettings,
    geminiState: GeminiSettingsUiState,
    updateState: UpdateUiState,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSelectModel: (String) -> Unit,
    onTestConnection: (String?) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSaveUpdateUrl: (String) -> Unit,
    onCheckUpdates: (String?) -> Unit,
    onDownloadAndInstallUpdate: () -> Unit
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var updateUrlDraft by remember(settings.updateManifestUrl) {
        mutableStateOf(settings.updateManifestUrl)
    }

    // Bloquear capturas de pantalla y vista previa en Apps Recientes mientras se gestiona la API Key
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Gemini IA y Ajustes",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Conecta tu API Key de Google AI Studio y personaliza el aspecto de la app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Tarjeta API Key segura
        item {
            GlassCard(accentBorder = true) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = AuraColors.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("API Key de Gemini", style = MaterialTheme.typography.titleMedium)
                        }

                        val badgeColor = if (geminiState.hasApiKey) AuraColors.Emerald else AuraColors.Amber
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (geminiState.hasApiKey) "Configurada" else "Sin configurar",
                                color = badgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (geminiState.hasApiKey) {
                        Text(
                            text = "Clave cifrada actual: ${geminiState.maskedKey}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraColors.Emerald
                        )
                    } else {
                        Text(
                            text = "Obtén una clave gratuita en aistudio.google.com/apikey y pégala aquí. Se guarda cifrada con Android Keystore (AES-256).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text(if (geminiState.hasApiKey) "Reemplazar API Key" else "Pega tu Gemini API Key") },
                        placeholder = { Text("AIzaSy...") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Mostrar u ocultar"
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveApiKey(apiKeyDraft)
                                apiKeyDraft = ""
                            },
                            enabled = apiKeyDraft.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Guardar Key", fontWeight = FontWeight.SemiBold)
                        }

                        if (geminiState.hasApiKey) {
                            OutlinedButton(
                                onClick = onClearApiKey,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onTestConnection(apiKeyDraft.takeIf { it.isNotBlank() }) },
                        enabled = !geminiState.isTestingConnection && (geminiState.hasApiKey || apiKeyDraft.isNotBlank()),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (geminiState.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Probando conexión...")
                        } else {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Probar conexión con Gemini")
                        }
                    }

                    geminiState.testResultMessage?.let { msg ->
                        val isOk = geminiState.testResultSuccess == true
                        val tint = if (isOk) AuraColors.Emerald else MaterialTheme.colorScheme.error
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(tint.copy(alpha = 0.12f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = msg, color = tint, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Selector de modelo Gemini
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AuraColors.Violet,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Modelo de Gemini", style = MaterialTheme.typography.titleMedium)
                    }

                    IslandSettings.AVAILABLE_MODELS.forEach { (modelId, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.geminiModel == modelId,
                                onClick = { onSelectModel(modelId) }
                            )
                            Column {
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = modelId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apariencia / Tema
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = AuraColors.Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tema visual", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.labelEs) }
                            )
                        }
                    }
                }
            }
        }

        // Actualizaciones en la nube (GitHub Releases + Verificación SHA-256)
        item {
            GlassCard(accentBorder = updateState.availableUpdate != null) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = AuraColors.Emerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Actualizaciones en la nube", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = updateUrlDraft,
                        onValueChange = { updateUrlDraft = it },
                        label = { Text("URL HTTPS de version.json (GitHub Releases)") },
                        placeholder = { Text("https://github.com/anthorivera2402/LORETO-ISLAND-ANDROID-PHONE/releases/latest/download/version.json") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveUpdateUrl(updateUrlDraft) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Guardar URL", fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = {
                                onSaveUpdateUrl(updateUrlDraft)
                                onCheckUpdates(updateUrlDraft)
                            },
                            enabled = !updateState.isChecking && !updateState.isDownloading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (updateState.isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buscando...", fontSize = 12.5.sp)
                            } else {
                                Text("Buscar", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    updateState.availableUpdate?.let { manifest ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AuraColors.Emerald.copy(alpha = 0.12f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Nueva versión disponible: v${manifest.versionName} (Build #${manifest.versionCode})",
                                color = AuraColors.Emerald,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            if (manifest.changelog.isNotBlank()) {
                                Text(
                                    text = manifest.changelog,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "SHA-256: ${manifest.sha256.take(16)}… (verificación automática)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (updateState.isDownloading) {
                                LinearProgressIndicator(
                                    progress = { updateState.downloadProgress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Descargando ${(updateState.downloadProgress * 100).toInt()}%...",
                                    fontSize = 11.5.sp,
                                    color = AuraColors.Cyan
                                )
                            }

                            Button(
                                onClick = onDownloadAndInstallUpdate,
                                enabled = !updateState.isDownloading,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (updateState.downloadedApk != null) {
                                        "Instalar APK verificado"
                                    } else {
                                        "Descargar e instalar v${manifest.versionName}"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    updateState.statusMessage?.let { msg ->
                        val tint = if (updateState.isError) MaterialTheme.colorScheme.error else AuraColors.Cyan
                        Text(
                            text = msg,
                            color = tint,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Privacidad y almacenamiento local
        item {
            GlassCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = AuraColors.Emerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Seguridad y Privacidad Activas", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "• API Key cifrada con Android Keystore AES-256 (sin fallback en texto plano).\n" +
                                "• Envío exclusivo por TLS + header HTTP x-goog-api-key.\n" +
                                "• Capturas bloqueadas en esta pantalla (FLAG_SECURE) y backups deshabilitados.\n" +
                                "• Notificaciones 2FA/OTP y pantalla bloqueada protegidas; las notificaciones nunca se envían a Gemini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
