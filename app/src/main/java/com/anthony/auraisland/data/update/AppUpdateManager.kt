package com.anthony.auraisland.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.anthony.auraisland.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val changelog: String = "",
    val apkUrl: String,
    val sha256: String,
    val mandatory: Boolean = false
)

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val manifest: UpdateManifest) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadResult {
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadResult
    data class SecurityError(val message: String) : UpdateDownloadResult
    data class Error(val message: String) : UpdateDownloadResult
}

class AppUpdateManager(context: Context) {

    private val appContext = context.applicationContext

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addNetworkInterceptor { chain ->
            val req = chain.request()
            if (!req.url.isHttps) {
                throw IOException("Conexión insegura bloqueada: solo se permite HTTPS.")
            }
            chain.proceed(req)
        }
        .build()

    suspend fun checkForUpdate(manifestUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanUrl = manifestUrl.trim()
        if (cleanUrl.isBlank()) return@withContext UpdateCheckResult.NotConfigured

        val parsedUrl = cleanUrl.toHttpUrlOrNull()
        if (parsedUrl == null || !parsedUrl.isHttps) {
            return@withContext UpdateCheckResult.Error("La URL de actualización debe ser HTTPS válida.")
        }

        val request = Request.Builder()
            .url(parsedUrl)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (!response.request.url.isHttps) {
                    return@withContext UpdateCheckResult.Error("Redirección insegura bloqueada (no HTTPS).")
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        "No se pudo consultar actualizaciones (HTTP ${response.code})."
                    )
                }

                val body = response.body?.string().orEmpty()
                if (body.length > MAX_MANIFEST_BYTES) {
                    return@withContext UpdateCheckResult.Error("El manifiesto remoto excede el tamaño seguro.")
                }

                val manifest = json.decodeFromString<UpdateManifest>(body)

                val apkHttpUrl = manifest.apkUrl.trim().toHttpUrlOrNull()
                if (apkHttpUrl == null || !apkHttpUrl.isHttps) {
                    return@withContext UpdateCheckResult.Error("El manifiesto contiene una URL de APK inválida o no HTTPS.")
                }
                if (!SHA256_REGEX.matches(manifest.sha256.trim())) {
                    return@withContext UpdateCheckResult.Error("El manifiesto no incluye un hash SHA-256 válido.")
                }

                if (manifest.versionCode > BuildConfig.VERSION_CODE) {
                    UpdateCheckResult.UpdateAvailable(
                        manifest.copy(
                            versionName = manifest.versionName.trim().take(32),
                            changelog = manifest.changelog.trim().take(800),
                            apkUrl = manifest.apkUrl.trim(),
                            sha256 = manifest.sha256.trim().lowercase()
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate
                }
            }
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("Sin conexión a internet para buscar actualizaciones.")
        } catch (e: IOException) {
            UpdateCheckResult.Error("Error de red al buscar actualizaciones: ${e.localizedMessage ?: "revisa tu conexión"}")
        } catch (_: Exception) {
            UpdateCheckResult.Error("Formato de version.json inválido.")
        }
    }

    suspend fun downloadAndVerifyApk(
        manifest: UpdateManifest,
        onProgress: (Float) -> Unit
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        val apkUrl = manifest.apkUrl.toHttpUrlOrNull()
        if (apkUrl == null || !apkUrl.isHttps) {
            return@withContext UpdateDownloadResult.SecurityError("URL de descarga bloqueada (no es HTTPS).")
        }

        val expectedSha256 = manifest.sha256.trim().lowercase()
        if (!SHA256_REGEX.matches(expectedSha256)) {
            return@withContext UpdateDownloadResult.SecurityError("Hash SHA-256 faltante o malformado.")
        }

        val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        // Limpiar descargas previas
        updatesDir.listFiles()?.forEach { it.delete() }
        val targetFile = File(updatesDir, "aura-island-${manifest.versionCode}.apk")

        val request = Request.Builder()
            .url(apkUrl)
            .get()
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (!response.request.url.isHttps) {
                    return@withContext UpdateDownloadResult.SecurityError("Redirección no segura bloqueada.")
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateDownloadResult.Error("Error al descargar el APK (HTTP ${response.code}).")
                }

                val body = response.body ?: return@withContext UpdateDownloadResult.Error("Respuesta vacía del servidor.")
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) {
                    return@withContext UpdateDownloadResult.SecurityError("El archivo excede el tamaño máximo permitido (120 MB).")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var downloadedBytes = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloadedBytes += read
                            if (downloadedBytes > MAX_APK_BYTES) {
                                output.close()
                                targetFile.delete()
                                return@withContext UpdateDownloadResult.SecurityError("Descarga abortada: tamaño excedido.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                onProgress((downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }

                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    targetFile.delete()
                    return@withContext UpdateDownloadResult.SecurityError(
                        "Verificación SHA-256 fallida. El APK fue descartado por seguridad."
                    )
                }

                onProgress(1f)
                UpdateDownloadResult.ReadyToInstall(targetFile)
            }
        } catch (_: UnknownHostException) {
            targetFile.delete()
            UpdateDownloadResult.Error("Se perdió la conexión durante la descarga.")
        } catch (e: IOException) {
            targetFile.delete()
            UpdateDownloadResult.Error("Error al descargar el APK: ${e.localizedMessage ?: "red interrumpida"}")
        } catch (_: Exception) {
            targetFile.delete()
            UpdateDownloadResult.Error("Error inesperado al verificar la actualización.")
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return appContext.packageManager.canRequestPackageInstalls()
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MAX_MANIFEST_BYTES = 32 * 1024 // 32 KB
        private const val MAX_APK_BYTES = 120L * 1024 * 1024 // 120 MB
        private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    }
}
