package com.jarvis.assistant.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.jarvis.assistant.BuildConfig;
import com.jarvis.assistant.R;
import com.jarvis.assistant.ai.ChatErrorMapper;
import com.jarvis.assistant.ai.GeminiManager;
import com.jarvis.assistant.utils.AppState;
import com.jarvis.assistant.voice.SpeechManager;
import com.jarvis.assistant.voice.TTSManager;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "JarvisGemini";

    private ActivityResultLauncher<String> audioPermissionLauncher;
    private TextView statusText;
    private TextView conversationText;
    private NestedScrollView conversationScroll;
    private StringBuilder conversationTranscript;
    private ImageView micButton;
    private MaterialButton sendButton;
    private MaterialButton stopSpeechButton;
    private TextInputEditText messageInput;
    private SpeechManager speechManager;
    private TTSManager ttsManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        audioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                this::onAudioPermissionResult
        );
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        statusText.setText(AppState.getInstance().getStatusMessage());
        conversationText = findViewById(R.id.conversationText);
        conversationScroll = findViewById(R.id.conversationScroll);
        conversationTranscript = new StringBuilder();

        micButton = findViewById(R.id.micButton);
        micButton.setOnClickListener(view -> onMicButtonTapped());
        stopSpeechButton = findViewById(R.id.stopSpeechButton);
        stopSpeechButton.setOnClickListener(view -> stopSpeaking());
        stopSpeechButton.setEnabled(false);

        ttsManager = new TTSManager(this, new TTSManager.Listener() {
            @Override
            public void onStarted() {
                if (!isFinishing() && !isDestroyed()) {
                    stopSpeechButton.setEnabled(true);
                    setAssistantStatus(AppState.AssistantStatus.SPEAKING,
                            getString(R.string.voice_speaking));
                }
            }

            @Override
            public void onFinished() {
                finishSpeaking();
            }

            @Override
            public void onStopped() {
                finishSpeaking();
            }

            @Override
            public void onError() {
                if (!isFinishing() && !isDestroyed()) {
                    stopSpeechButton.setEnabled(false);
                    setAssistantStatus(AppState.AssistantStatus.ERROR,
                            getString(R.string.voice_tts_unavailable));
                }
            }
        });

        MaterialButton historyButton = findViewById(R.id.historyButton);
        historyButton.setOnClickListener(view ->
                openPlaceholderActivity(HistoryActivity.class, getString(R.string.history)));

        MaterialButton notesTasksButton = findViewById(R.id.notesTasksButton);
        notesTasksButton.setOnClickListener(view ->
                openPlaceholderActivity(PersonalAssistantActivity.class,
                        getString(R.string.notes_tasks)));

        messageInput = findViewById(R.id.messageInput);
        sendButton = findViewById(R.id.sendButton);
        sendButton.setOnClickListener(view -> {
            String message = messageInput.getText() == null
                    ? ""
                    : messageInput.getText().toString().trim();
            if (message.isEmpty()) {
                Toast.makeText(this, "Enter a request.", Toast.LENGTH_SHORT).show();
                return;
            }
            submitMessage(message, false);
        });

        BottomNavigationView bottomNavigation = findViewById(R.id.bottomNavigation);
        bottomNavigation.setSelectedItemId(R.id.nav_home);
        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                return true;
            }
            if (itemId == R.id.nav_memory) {
                openPlaceholderActivity(MemoryActivity.class, getString(R.string.nav_memory));
                return true;
            }
            if (itemId == R.id.nav_settings) {
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            }
            return false;
        });
    }

    private void onMicButtonTapped() {
        if (speechManager != null && speechManager.isListening()) {
            speechManager.cancel();
            setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
            return;
        }
        if (ttsManager != null && ttsManager.isSpeaking()) {
            ttsManager.stop();
        }
        if (!isSpeechRecognitionAvailable()) {
            showVoiceError(getString(R.string.voice_recognition_unavailable));
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            showMicrophoneExplanation();
        }
    }

    private void showMicrophoneExplanation() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.voice_permission_title)
                .setMessage(R.string.voice_permission_explanation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.voice_permission_continue,
                        (dialog, which) -> audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO))
                .show();
    }

    private void onAudioPermissionResult(boolean granted) {
        if (granted) {
            startListening();
            return;
        }

        showVoiceError(getString(R.string.voice_permission_denied));
        if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            new AlertDialog.Builder(this)
                    .setMessage(R.string.voice_permission_denied)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.voice_settings, (dialog, which) -> openAppSettings())
                    .show();
        } else {
            Toast.makeText(this, R.string.voice_permission_denied, Toast.LENGTH_LONG).show();
        }
    }

    private void openAppSettings() {
        Intent intent = new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)
        );
        startActivity(intent);
    }

    private void startListening() {
        if (!isSpeechRecognitionAvailable()) {
            showVoiceError(getString(R.string.voice_recognition_unavailable));
            return;
        }

        if (speechManager != null) {
            speechManager.destroy();
        }
        speechManager = new SpeechManager(this, new SpeechManager.Listener() {
            @Override
            public void onListening() {
                if (!isFinishing() && !isDestroyed()) {
                    micButton.setContentDescription(getString(R.string.mic_cancel_content_description));
                    setAssistantStatus(AppState.AssistantStatus.LISTENING,
                            getString(R.string.voice_listening));
                }
            }

            @Override
            public void onResult(@Nullable String transcript) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                micButton.setContentDescription(getString(R.string.mic_content_description));
                if (transcript == null || transcript.trim().isEmpty()) {
                    showVoiceError(getString(R.string.voice_no_match));
                    return;
                }
                submitMessage(transcript.trim(), true);
            }

            @Override
            public void onError(int errorCode) {
                if (!isFinishing() && !isDestroyed()) {
                    micButton.setContentDescription(getString(R.string.mic_content_description));
                    showVoiceError(getSpeechErrorMessage(errorCode));
                }
            }
        });

        setAssistantStatus(AppState.AssistantStatus.LISTENING, getString(R.string.voice_listening));
        micButton.setContentDescription(getString(R.string.mic_cancel_content_description));
        if (!speechManager.startListening()) {
            micButton.setContentDescription(getString(R.string.mic_content_description));
            showVoiceError(getString(R.string.voice_service_error));
        }
    }

    private String getSpeechErrorMessage(int errorCode) {
        if (errorCode == SpeechRecognizer.ERROR_NO_MATCH
                || errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            return getString(R.string.voice_no_match);
        }
        if (errorCode == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            return getString(R.string.voice_permission_denied);
        }
        if (errorCode == SpeechRecognizer.ERROR_NETWORK
                || errorCode == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
            return getString(R.string.voice_network_error);
        }
        if (errorCode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
            return getString(R.string.voice_busy_error);
        }
        return getString(R.string.voice_service_error);
    }

    private boolean isSpeechRecognitionAvailable() {
        try {
            return SpeechRecognizer.isRecognitionAvailable(this);
        } catch (RuntimeException error) {
            return false;
        }
    }

    private void submitMessage(@NonNull String message, boolean speakResponse) {
        if (speechManager != null && speechManager.isListening()) {
            speechManager.cancel();
        }
        if (ttsManager != null && ttsManager.isSpeaking()) {
            ttsManager.stop();
        }

        appendConversationLine(getString(R.string.chat_user_prefix), message);
        messageInput.setText("");
        sendButton.setEnabled(false);
        stopSpeechButton.setEnabled(false);
        setAssistantStatus(AppState.AssistantStatus.PROCESSING,
                speakResponse
                        ? getString(R.string.voice_processing)
                        : getString(R.string.chat_processing));

        try {
            GeminiManager.getInstance().sendMessage(message, new GeminiManager.Callback() {
                @Override
                public void onSuccess(@NonNull String response) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    sendButton.setEnabled(true);
                    appendConversationLine(getString(R.string.chat_assistant_prefix), response);
                    if (speakResponse) {
                        speakResponse(response);
                    } else {
                        setAssistantStatus(AppState.AssistantStatus.IDLE,
                                getString(R.string.status_ready));
                    }
                }

                @Override
                public void onFailure(@NonNull String userMessage) {
                    if (!isFinishing() && !isDestroyed()) {
                        showChatFailure(sendButton, userMessage);
                    }
                }

                @Override
                public void onBusy() {
                    if (!isFinishing() && !isDestroyed()) {
                        sendButton.setEnabled(true);
                        showVoiceError(getString(R.string.chat_busy));
                    }
                }
            });
        } catch (RuntimeException | ExceptionInInitializerError error) {
            if (BuildConfig.DEBUG) {
                Log.e(TAG, "Firebase AI Logic initialization failed", error);
            }
            showChatFailure(sendButton, ChatErrorMapper.toUserMessage(error));
        }
    }

    private void speakResponse(@NonNull String response) {
        if (ttsManager != null && ttsManager.speak(response)) {
            stopSpeechButton.setEnabled(ttsManager.isSpeaking());
        } else {
            showVoiceError(getString(R.string.voice_tts_unavailable));
        }
    }

    private void stopSpeaking() {
        boolean stopped = true;
        if (ttsManager != null && ttsManager.isSpeaking()) {
            stopped = ttsManager.stop();
        }
        stopSpeechButton.setEnabled(false);
        if (!stopped) {
            return;
        }
        setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
    }

    private void finishSpeaking() {
        if (!isFinishing() && !isDestroyed()) {
            stopSpeechButton.setEnabled(false);
            setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
        }
    }

    private void showVoiceError(@NonNull String message) {
        setAssistantStatus(AppState.AssistantStatus.ERROR, message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void appendConversationLine(@NonNull String speaker, @NonNull String message) {
        if (conversationTranscript.length() > 0) {
            conversationTranscript.append("\n\n");
        }
        conversationTranscript.append(speaker).append('\n').append(message);
        conversationText.setText(conversationTranscript);
        conversationScroll.post(() -> conversationScroll.fullScroll(NestedScrollView.FOCUS_DOWN));
    }

    private void setAssistantStatus(
            @NonNull AppState.AssistantStatus status,
            @NonNull String message
    ) {
        AppState.getInstance().setAssistantStatus(status, message);
        statusText.setText(message);
        if (micButton != null && status != AppState.AssistantStatus.LISTENING) {
            micButton.setContentDescription(getString(R.string.mic_content_description));
        }
    }

    private void showChatFailure(@NonNull MaterialButton sendButton, @NonNull String message) {
        setAssistantStatus(AppState.AssistantStatus.ERROR, message);
        sendButton.setEnabled(true);
        stopSpeechButton.setEnabled(false);
        appendConversationLine(getString(R.string.chat_assistant_prefix), message);
    }

    @Override
    protected void onStop() {
        if (speechManager != null) {
            boolean wasListening = speechManager.isListening();
            speechManager.destroy();
            speechManager = null;
            if (wasListening && !isFinishing()) {
                setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
            }
        }
        if (ttsManager != null && ttsManager.isSpeaking()) {
            ttsManager.stop();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (speechManager != null) {
            speechManager.destroy();
            speechManager = null;
        }
        if (ttsManager != null) {
            ttsManager.shutdown();
            ttsManager = null;
        }
        super.onDestroy();
    }

    private void openPlaceholderActivity(@NonNull Class<?> activityClass, @NonNull String title) {
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(PlaceholderActivity.EXTRA_TITLE, title);
        startActivity(intent);
    }
}
