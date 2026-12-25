package com.assistant.aivoice

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.assistant.aivoice.data.PreferencesManager
import com.assistant.aivoice.network.GeminiApiClient
import com.assistant.aivoice.service.AssistantAccessibilityService
import com.assistant.aivoice.voice.VoiceActionResult
import com.assistant.aivoice.voice.VoiceCommandManager
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PreferencesManager(this)
        val gemini = GeminiApiClient()

        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            MaterialTheme(
                colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()
            ) {
                AssistantApp(
                    prefs = prefs,
                    gemini = gemini,
                    themeMode = themeMode,
                    onThemeChange = {
                        themeMode = it
                        prefs.themeMode = it
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantApp(
    prefs: PreferencesManager,
    gemini: GeminiApiClient,
    themeMode: String,
    onThemeChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var transcript by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("तैयार हूँ — बोलने के लिए माइक दबाएँ") }
    var aiResponse by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val voiceManager = remember {
        VoiceCommandManager(
            context = context,
            onTranscript = { text ->
                transcript = text
                statusText = "कमांड प्राप्त हुआ"
            },
            onStatus = { status ->
                statusText = status
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    LaunchedEffect(transcript) {
        if (transcript.isNotBlank()) {
            when (val res = voiceManager.handleCommand(transcript)) {
                is VoiceActionResult.Handled -> {
                    aiResponse = res.message
                    voiceManager.speak(res.message, prefs.languageCode)
                }
                is VoiceActionResult.NeedsGemini -> {
                    isLoading = true
                    val result = gemini.generateText(prefs.geminiApiKey, res.query, prefs.selectedModel)
                    isLoading = false
                    aiResponse = result.getOrElse { it.message ?: "त्रुटि हुई" }
                    voiceManager.speak(aiResponse.take(240), prefs.languageCode)
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening(prefs.languageCode)
        } else {
            statusText = "माइक्रोफ़ोन अनुमति आवश्यक है।"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI वॉयस असिस्टेंट", fontWeight = FontWeight.Bold) }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "वॉयस") },
                    label = { Text("वॉयस") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "AI") },
                    label = { Text("AI") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Security, contentDescription = "सुरक्षा") },
                    label = { Text("सुरक्षा") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "सेटिंग्स") },
                    label = { Text("सेटिंग्स") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> VoiceHomeScreen(
                    statusText = statusText,
                    transcript = transcript,
                    aiResponse = aiResponse,
                    isLoading = isLoading,
                    onMicClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onCamera = { voiceManager.openCamera() },
                    onCalendar = { voiceManager.openCalendar() },
                    onCall = { voiceManager.openDialer() },
                    onSms = { voiceManager.openSms() }
                )
                1 -> AiCapabilitiesScreen(
                    prefs = prefs,
                    gemini = gemini,
                    onOpenAccessibility = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )
                2 -> SecurityVaultScreen(
                    prefs = prefs,
                    themeMode = themeMode,
                    onThemeChange = onThemeChange
                )
                3 -> SettingsScreen(prefs = prefs, gemini = gemini)
            }
        }
    }
}

@Composable
fun VoiceHomeScreen(
    statusText: String,
    transcript: String,
    aiResponse: String,
    isLoading: Boolean,
    onMicClick: () -> Unit,
    onCamera: () -> Unit,
    onCalendar: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(statusText, style = MaterialTheme.typography.titleMedium)

        Button(
            onClick = onMicClick,
            shape = CircleShape,
            modifier = Modifier.size(96.dp)
        ) {
            Icon(Icons.Default.Mic, contentDescription = "बोलिए", modifier = Modifier.size(40.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onCamera, label = { Text("कैमरा") })
            AssistChip(onClick = onCalendar, label = { Text("कैलेंडर") })
            AssistChip(onClick = onCall, label = { Text("कॉल") })
            AssistChip(onClick = onSms, label = { Text("SMS") })
        }

        if (transcript.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("आपने कहा:", fontWeight = FontWeight.Bold)
                    Text(transcript)
                }
            }
        }

        if (isLoading) {
            CircularProgressIndicator()
        } else if (aiResponse.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("जवाब:", fontWeight = FontWeight.Bold)
                    Text(aiResponse)
                }
            }
        }
    }
}

@Composable
fun AiCapabilitiesScreen(
    prefs: PreferencesManager,
    gemini: GeminiApiClient,
    onOpenAccessibility: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val active = AssistantAccessibilityService.isEnabled()
                Text(
                    "एक्सेसिबिलिटी कंट्रोल: ${if (active) "चालू है" else "बंद है"}",
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = onOpenAccessibility) {
                    Text("एक्सेसिबिलिटी सेटिंग खोलें")
                }
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("कोड या वीडियो स्क्रिप्ट प्रॉम्प्ट लिखें") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        output = gemini.generateCode(prefs.geminiApiKey, prompt, prefs.selectedModel)
                            .getOrElse { it.message ?: "त्रुटि" }
                        loading = false
                    }
                },
                enabled = prompt.isNotBlank() && !loading
            ) { Text("कोड लिखें") }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        loading = true
                        output = gemini.generateVideoScript(prefs.geminiApiKey, prompt, prefs.selectedModel)
                            .getOrElse { it.message ?: "त्रुटि" }
                        loading = false
                    }
                },
                enabled = prompt.isNotBlank() && !loading
            ) { Text("वीडियो स्क्रिप्ट") }
        }

        if (loading) CircularProgressIndicator()
        if (output.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(output, modifier = Modifier.padding(12.dp))
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("ऑटोमेटेड APK जनरेशन", fontWeight = FontWeight.Bold)
                Text("GitHub Actions वर्कफ़्लो `.github/workflows/build-apk.yml` इस प्रोजेक्ट में जोड़ दिया गया है।")
            }
        }
    }
}

@Composable
fun SecurityVaultScreen(
    prefs: PreferencesManager,
    themeMode: String,
    onThemeChange: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf(prefs.voicePassphrase) }
    var photoEnabled by remember { mutableStateOf(prefs.securityPhotoEnabled) }
    var vaultInput by remember { mutableStateOf("") }
    var vaultUnlocked by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("थीम कंट्रोल", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "सिस्टम", "light" to "लाइट", "dark" to "डार्क").forEach { (key, label) ->
                FilterChip(
                    selected = themeMode == key,
                    onClick = { onThemeChange(key) },
                    label = { Text(label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("सुरक्षा फोटो (गलत प्रयास पर)")
            Switch(
                checked = photoEnabled,
                onCheckedChange = {
                    photoEnabled = it
                    prefs.securityPhotoEnabled = it
                }
            )
        }

        OutlinedTextField(
            value = passphrase,
            onValueChange = {
                passphrase = it
                prefs.voicePassphrase = it
            },
            label = { Text("वॉयस ऑथेंटिकेशन पासफ़्रेज़") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = vaultInput,
            onValueChange = { vaultInput = it },
            label = { Text("गुप्त ऐप वॉल्ट खोलने के लिए पासफ़्रेज़ लिखें") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(onClick = {
            vaultUnlocked = vaultInput.trim().equals(prefs.voicePassphrase.trim(), ignoreCase = true)
        }) {
            Text("वॉल्ट खोलें")
        }

        if (vaultUnlocked) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("गुप्त वॉल्ट अनलॉक हो गया है!", modifier = Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
fun SettingsScreen(prefs: PreferencesManager, gemini: GeminiApiClient) {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(prefs.geminiApiKey) }
    var selectedModel by remember { mutableStateOf(prefs.selectedModel) }
    var language by remember { mutableStateOf(prefs.languageCode) }
    var savedMsg by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Gemini API इंटीग्रेशन", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Gemini API Key") },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Gemini मॉडल चुनें", fontWeight = FontWeight.Bold)
        GeminiApiClient.AVAILABLE_MODELS.forEach { model ->
            val label = if (model == "auto") "Auto (सबसे उपयुक्त मॉडल)" else model
            FilterChip(
                selected = selectedModel == model,
                onClick = {
                    selectedModel = model
                    prefs.selectedModel = model
                },
                label = { Text(label) }
            )
        }

        Text("भाषा (Language)", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = language == "hi-IN",
                onClick = {
                    language = "hi-IN"
                    prefs.languageCode = "hi-IN"
                },
                label = { Text("हिंदी (hi-IN)") }
            )
            FilterChip(
                selected = language == "en-IN",
                onClick = {
                    language = "en-IN"
                    prefs.languageCode = "en-IN"
                },
                label = { Text("English (en-IN)") }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                prefs.geminiApiKey = apiKey
                savedMsg = "सेटिंग्स सेव हो गई हैं।"
            }) {
                Text("सेव करें")
            }

            OutlinedButton(
                onClick = {
                    prefs.geminiApiKey = apiKey
                    scope.launch {
                        testing = true
                        testResult = ""
                        val res = gemini.generateText(apiKey.trim(), "Reply with: API OK", selectedModel)
                        testing = false
                        testResult = res.fold(
                            onSuccess = { "सफल! API Key सही है: $it" },
                            onFailure = { "त्रुटि: ${it.message}" }
                        )
                    }
                },
                enabled = apiKey.isNotBlank() && !testing
            ) {
                Text(if (testing) "जाँच रहा हूँ..." else "Test API Key")
            }
        }

        if (savedMsg.isNotBlank()) {
            Text(savedMsg, color = MaterialTheme.colorScheme.primary)
        }
        if (testResult.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(testResult, modifier = Modifier.padding(12.dp))
            }
        }
    }
}
