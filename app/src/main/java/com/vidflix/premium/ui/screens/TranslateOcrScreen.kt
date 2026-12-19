package com.vidflix.premium.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.TranslationHistoryEntity
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateOcrScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val history by app.database.translationHistoryDao().observeAll().collectAsState(initial = emptyList())

    var inputText by remember { mutableStateOf("") }
    var translatedText by remember { mutableStateOf("") }
    var detectedLang by remember { mutableStateOf("Auto") }
    var targetLang by remember { mutableStateOf(TranslateLanguage.BENGALI) }
    var isBusy by remember { mutableStateOf(false) }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) {}
        tts = engine
        onDispose { engine.shutdown() }
    }

    val ocrGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isBusy = true
            runCatching {
                val img = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(img)
                    .addOnSuccessListener { visionText ->
                        inputText = visionText.text
                        isBusy = false
                    }
                    .addOnFailureListener { e ->
                        isBusy = false
                        Toast.makeText(context, "OCR error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }.onFailure {
                isBusy = false
            }
        }
    }

    val sttLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) inputText = spoken
        }
    }

    fun runTranslate() {
        val src = inputText.trim()
        if (src.isEmpty()) return
        isBusy = true
        val langIdentifier = LanguageIdentification.getClient()
        langIdentifier.identifyLanguage(src)
            .addOnSuccessListener { langCode ->
                val srcLang = if (langCode == "und") TranslateLanguage.ENGLISH else (TranslateLanguage.fromLanguageTag(langCode) ?: TranslateLanguage.ENGLISH)
                detectedLang = srcLang.uppercase()
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(srcLang)
                    .setTargetLanguage(targetLang)
                    .build()
                val translator = Translation.getClient(options)
                translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                    .addOnSuccessListener {
                        translator.translate(src)
                            .addOnSuccessListener { result ->
                                translatedText = result
                                isBusy = false
                                scope.launch {
                                    app.database.translationHistoryDao().insert(
                                        TranslationHistoryEntity(
                                            sourceText = src,
                                            translatedText = result,
                                            sourceLang = detectedLang,
                                            targetLang = targetLang.uppercase()
                                        )
                                    )
                                }
                            }
                            .addOnFailureListener { e ->
                                isBusy = false
                                Toast.makeText(context, e.message, Toast.LENGTH_SHORT).show()
                            }
                    }
                    .addOnFailureListener { e ->
                        isBusy = false
                        Toast.makeText(context, "Model download error: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("OCR & Translator") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { ocrGalleryLauncher.launch("image/*") }) {
                    Icon(Icons.Default.ImageSearch, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Image OCR")
                }
                OutlinedButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    }
                    runCatching { sttLauncher.launch(intent) }
                }) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Speech")
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Source / Extracted Text (Detected: $detectedLang)") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TranslateLanguage.BENGALI to "Bengali",
                    TranslateLanguage.ENGLISH to "English",
                    TranslateLanguage.HINDI to "Hindi",
                    TranslateLanguage.ARABIC to "Arabic"
                ).forEach { (code, label) ->
                    FilterChip(selected = targetLang == code, onClick = { targetLang = code }, label = { Text(label) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { runTranslate() }) { Text("Translate") }
                OutlinedButton(onClick = { Formatters.copyToClipboard(context, "Text", inputText) }) { Text("Copy Input") }
                OutlinedButton(onClick = {
                    tts?.language = Locale.getDefault()
                    tts?.speak(translatedText.ifBlank { inputText }, TextToSpeech.QUEUE_FLUSH, null, "rjflix_tts")
                }) { Text("Speak") }
            }

            if (translatedText.isNotBlank()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Translation (${targetLang.uppercase()})", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(translatedText)
                        Row {
                            TextButton(onClick = { Formatters.copyToClipboard(context, "Translation", translatedText) }) { Text("Copy") }
                            TextButton(onClick = { Formatters.shareText(context, "RJFlix Translation", translatedText) }) { Text("Share") }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Translation History", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { scope.launch { app.database.translationHistoryDao().clearAll() } }) { Text("Clear") }
                }
                history.take(10).forEach { h ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${h.sourceLang} → ${h.targetLang}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(h.sourceText, maxLines = 1)
                            Text(h.translatedText, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
