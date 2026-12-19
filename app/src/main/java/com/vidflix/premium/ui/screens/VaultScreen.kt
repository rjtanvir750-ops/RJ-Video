package com.vidflix.premium.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.VaultAccessLogEntity
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.data.prefs.SettingsStore
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val logs by app.database.vaultLogDao().observeAll().collectAsState(initial = emptyList())

    val vaultDir = remember { File(context.filesDir, "private_vault").apply { mkdirs() } }
    var isUnlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val vaultFiles = remember(refreshTick, isUnlocked) {
        if (!isUnlocked) emptyList() else (vaultDir.listFiles()?.toList() ?: emptyList())
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val name = "vault_${System.currentTimeMillis()}_${uri.lastPathSegment?.substringAfterLast('/') ?: "file"}"
                    val dst = File(vaultDir, name.replace(Regex("[^a-zA-Z0-9._-]"), "_"))
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dst.outputStream().use { out -> input.copyTo(out) }
                    }
                    app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "Imported ${dst.name}", success = true))
                    refreshTick++
                    Toast.makeText(context, "Added to Private Vault", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchBiometric() {
        val activity = context as? FragmentActivity ?: return
        val bm = BiometricManager.from(context)
        if (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) != BiometricManager.BIOMETRIC_SUCCESS) {
            Toast.makeText(context, "Biometric not available on this device", Toast.LENGTH_SHORT).show()
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isUnlocked = true
                    scope.launch { app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "Biometric Unlock", success = true)) }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock RJFlix Private Vault")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Private Vault") },
                actions = {
                    if (isUnlocked) {
                        IconButton(onClick = { isUnlocked = false }) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock Vault")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isUnlocked) {
                val hasPin = settings.vaultPinHash.isNotBlank()
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(if (hasPin) "Enter Vault PIN" else "Create a Vault PIN (4+ digits)", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it },
                            label = { Text("PIN / Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (failedAttempts > 0) {
                            Text("Incorrect PIN ($failedAttempts failed attempts)", color = MaterialTheme.colorScheme.error)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (!hasPin) {
                                    if (pinInput.length >= 4) {
                                        scope.launch {
                                            app.settingsStore.setVaultPin(pinInput)
                                            app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "PIN Created", success = true))
                                            pinInput = ""
                                            isUnlocked = true
                                        }
                                    } else {
                                        Toast.makeText(context, "Use at least 4 characters", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    if (SettingsStore.hashPin(pinInput) == settings.vaultPinHash) {
                                        pinInput = ""
                                        failedAttempts = 0
                                        isUnlocked = true
                                        scope.launch { app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "PIN Unlock", success = true)) }
                                    } else {
                                        failedAttempts++
                                        scope.launch { app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "Failed PIN Unlock", success = false)) }
                                    }
                                }
                            }) {
                                Text(if (hasPin) "Unlock" else "Set PIN & Enter")
                            }
                            if (hasPin) {
                                OutlinedButton(onClick = { launchBiometric() }) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Biometric")
                                }
                            }
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add File to Vault")
                    }
                    OutlinedButton(onClick = {
                        isUnlocked = false
                    }) { Text("Lock Now") }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item { Text("Vault Files (${vaultFiles.size})", style = MaterialTheme.typography.titleMedium) }
                    items(vaultFiles, key = { it.absolutePath }) { f ->
                        ListItem(
                            headlineContent = { Text(f.name) },
                            supportingContent = { Text("${Formatters.formatBytes(f.length())} • ${Formatters.formatDate(f.lastModified())}") },
                            leadingContent = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                            trailingContent = {
                                IconButton(onClick = {
                                    f.delete()
                                    refreshTick++
                                    scope.launch { app.database.vaultLogDao().insert(VaultAccessLogEntity(action = "Deleted ${f.name}", success = true)) }
                                }) { Icon(Icons.Default.Delete, contentDescription = "Remove") }
                            }
                        )
                    }
                    item { Text("Recent Vault Access Logs", style = MaterialTheme.typography.titleMedium) }
                    items(logs.take(15)) { log ->
                        Text(
                            "${Formatters.formatDate(log.timestamp)} — ${log.action} (${if (log.success) "OK" else "FAILED"})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
