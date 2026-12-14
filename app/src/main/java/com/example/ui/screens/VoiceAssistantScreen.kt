package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.VoiceChatMessage
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalBuyGreen
import com.example.ui.theme.SignalSellRed
import com.example.ui.theme.SignalWaitAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduNastaliqFontFamily
import com.example.voice.UrduTtsStatus
import com.example.voice.VoiceSettingsState

@Composable
fun VoiceAssistantScreen(
    ttsStatus: UrduTtsStatus,
    voiceSettings: VoiceSettingsState,
    chatMessages: List<VoiceChatMessage>,
    isChatStreaming: Boolean,
    streamingReply: String,
    onUpdateVoiceSettings: (enabled: Boolean, speed: Float, volume: Float) -> Unit,
    onSpeakCurrentSignal: () -> Unit,
    onExplainSlTp: () -> Unit,
    onExplainWhenNotToTrade: () -> Unit,
    onStopVoice: () -> Unit,
    onAskQuestion: (String) -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onAskQuestion(spoken)
            }
        }
    }

    val launchUrduSpeechRecognizer = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "بلال صاحب، اپنا سوال اردو میں پوچھیں...")
        }
        runCatching { speechLauncher.launch(intent) }.onFailure {
            micNotice = "Speech recognition service unavailable on this device. Please type your question below."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            launchUrduSpeechRecognizer()
        } else {
            micNotice = "Microphone permission denied. You can still type questions in Urdu or English."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            // Avatar + Voice Controls Card
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .border(
                                        2.dp,
                                        if (ttsStatus.isSpeaking) SignalBuyGreen else GoldPrimary,
                                        CircleShape
                                    )
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_voice_avatar_1797256254827),
                                    contentDescription = "Urdu Female Voice Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Pakistani Urdu Voice AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GoldBright
                                )
                                Text(
                                    text = if (ttsStatus.isSpeaking) "Speaking Urdu..." else ttsStatus.selectedVoiceLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = if (ttsStatus.urduVoiceFound) ElectricBlueSoft else SignalWaitAmber
                                )
                            }
                        }

                        Switch(
                            checked = voiceSettings.enabled,
                            onCheckedChange = { onUpdateVoiceSettings(it, voiceSettings.speed, voiceSettings.volume) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = SignalBuyGreen
                            ),
                            modifier = Modifier.testTag("voice_enabled_switch")
                        )
                    }

                    if (!ttsStatus.urduVoiceFound && ttsStatus.isReady) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                                }
                            }
                        ) {
                            Text("Install Urdu (ur-PK) TTS Voice Pack", color = GoldBright)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Speed & Volume sliders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Speed: ${"%.1fx".format(voiceSettings.speed)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = voiceSettings.speed,
                                onValueChange = { onUpdateVoiceSettings(voiceSettings.enabled, it, voiceSettings.volume) },
                                valueRange = 0.6f..1.5f,
                                colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Volume: ${(voiceSettings.volume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = voiceSettings.volume,
                                onValueChange = { onUpdateVoiceSettings(voiceSettings.enabled, voiceSettings.speed, it) },
                                valueRange = 0.0f..1.0f,
                                colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                            )
                        }
                    }

                    // Quick Urdu Action Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = onSpeakCurrentSignal,
                            leadingIcon = { Icon(Icons.Filled.PlayArrow, null, tint = SignalBuyGreen, modifier = Modifier.size(18.dp)) },
                            label = { Text("Speak Signal") },
                            colors = AssistChipDefaults.assistChipColors(containerColor = ObsidianSurface, labelColor = TextPrimary),
                            modifier = Modifier.height(44.dp)
                        )
                        AssistChip(
                            onClick = onExplainSlTp,
                            leadingIcon = { Icon(Icons.Filled.GraphicEq, null, tint = GoldBright, modifier = Modifier.size(18.dp)) },
                            label = { Text("Explain SL/TP") },
                            colors = AssistChipDefaults.assistChipColors(containerColor = ObsidianSurface, labelColor = TextPrimary),
                            modifier = Modifier.height(44.dp)
                        )
                        AssistChip(
                            onClick = onExplainWhenNotToTrade,
                            label = { Text("When NOT to Trade") },
                            colors = AssistChipDefaults.assistChipColors(containerColor = ObsidianSurface, labelColor = TextPrimary),
                            modifier = Modifier.height(44.dp)
                        )
                        if (ttsStatus.isSpeaking) {
                            AssistChip(
                                onClick = onStopVoice,
                                leadingIcon = { Icon(Icons.Filled.Stop, null, tint = SignalSellRed, modifier = Modifier.size(18.dp)) },
                                label = { Text("Stop Voice", color = SignalSellRed) },
                                colors = AssistChipDefaults.assistChipColors(containerColor = ObsidianSurface),
                                modifier = Modifier.height(44.dp)
                            )
                        }
                    }
                }
            }

            if (micNotice != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(micNotice!!, style = MaterialTheme.typography.bodyMedium, color = SignalWaitAmber)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Urdu Q&A Chat Messages
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    UrduChatBubble(text = msg.text, isUser = msg.isUser)
                }
                if (isChatStreaming) {
                    item {
                        if (streamingReply.isBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = GoldPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Thinking in Urdu...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        } else {
                            UrduChatBubble(text = streamingReply, isUser = false)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Question Input + Urdu Mic
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            launchUrduSpeechRecognizer()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(GoldContainer)
                        .border(1.dp, GoldPrimary, CircleShape)
                        .testTag("urdu_mic_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = "Speak Urdu Question", tint = GoldBright)
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask in Urdu or English...", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = ObsidianCard,
                        unfocusedContainerColor = ObsidianCard
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("urdu_question_input")
                )

                IconButton(
                    onClick = {
                        val q = inputText.trim()
                        if (q.isNotBlank()) {
                            onAskQuestion(q)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isChatStreaming,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(ElectricBlue)
                        .testTag("urdu_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Question", tint = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun UrduChatBubble(text: String, isUser: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) ElectricBlueContainer else ObsidianCard,
            border = BorderStroke(1.dp, if (isUser) ElectricBlue.copy(alpha = 0.6f) else GoldPrimary.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            val looksUrdu = text.any { it in '\u0600'..'\u06FF' }
            CompositionLocalProvider(
                LocalLayoutDirection provides if (looksUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = text,
                    style = if (looksUrdu) {
                        MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = 15.sp,
                            lineHeight = 30.sp
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
