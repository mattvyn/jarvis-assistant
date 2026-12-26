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
import com.jarvis.assistant.commands.AssistantCommand;
import com.jarvis.assistant.commands.AssistantRequestRouter;
import com.jarvis.assistant.commands.CommandExecutor;
import com.jarvis.assistant.commands.DeviceControlManager;
import com.jarvis.assistant.memory.MemoryCandidate;
import com.jarvis.assistant.memory.MemoryCommandParser;
import com.jarvis.assistant.memory.MemoryItem;
import com.jarvis.assistant.memory.MemoryRepository;
import com.jarvis.assistant.utils.AppState;
import com.jarvis.assistant.voice.SpeechManager;
import com.jarvis.assistant.voice.TTSManager;

import java.util.List;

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
    private MemoryRepository memoryRepository;
    private DeviceControlManager deviceControlManager;
    private CommandExecutor commandExecutor;
    private boolean deviceCommandInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        audioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                this::onAudioPermissionResult
        );
        setContentView(R.layout.activity_main);
        memoryRepository = MemoryRepository.getInstance(getApplicationContext());
        deviceControlManager = new DeviceControlManager(getApplicationContext());
        commandExecutor = new CommandExecutor(getApplicationContext(), deviceControlManager);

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
        if (deviceCommandInProgress) {
            showVoiceError(getString(R.string.device_action_in_progress));
            return;
        }
        if (speechManager != null && speechManager.isListening()) {
            speechManager.cancel();
        }
        if (ttsManager != null && ttsManager.isSpeaking()) {
            ttsManager.stop();
        }

        appendConversationLine(getString(R.string.chat_user_prefix), message);
        messageInput.setText("");
        MemoryCommandParser.Result saveCommand = MemoryCommandParser.parse(message);
        if (saveCommand.isSaveCommand()) {
            sendButton.setEnabled(true);
            if (saveCommand.getContent().isEmpty()) {
                setAssistantStatus(AppState.AssistantStatus.IDLE,
                        getString(R.string.status_ready));
                Toast.makeText(this, R.string.memory_explicit_empty, Toast.LENGTH_LONG).show();
                return;
            }
            if (saveCommand.getContent().length() > 2000) {
                setAssistantStatus(AppState.AssistantStatus.ERROR,
                        getString(R.string.memory_save_error));
                Toast.makeText(this, R.string.memory_save_error, Toast.LENGTH_LONG).show();
                return;
            }
            MemoryCandidate candidate = MemoryCommandParser.createCandidate(
                    saveCommand.getContent(),
                    MemoryCandidate.SOURCE_EXPLICIT
            );
            showExplicitSaveConfirmation(candidate, speakResponse);
            return;
        }

        AssistantRequestRouter.dispatch(
                message,
                command -> handleDeviceCommand(command, speakResponse),
                chatMessage -> sendMessageToChat(chatMessage, speakResponse)
        );
    }

    private void sendMessageToChat(@NonNull String message, boolean speakResponse) {
        sendButton.setEnabled(false);
        stopSpeechButton.setEnabled(false);
        setAssistantStatus(AppState.AssistantStatus.PROCESSING,
                speakResponse
                        ? getString(R.string.voice_processing)
                        : getString(R.string.chat_processing));

        memoryRepository.findRelevantMemories(
                message,
                new MemoryRepository.ResultCallback<List<MemoryItem>>() {
                    @Override
                    public void onSuccess(List<MemoryItem> memories) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        String memoryContext = MemoryRepository.formatMemoryContext(memories);
                        sendMessageToGemini(message, memoryContext, speakResponse);
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (!isFinishing() && !isDestroyed()) {
                            showChatFailure(
                                    sendButton,
                                    getString(R.string.memory_retrieval_error)
                            );
                        }
                    }
                }
        );
    }

    private void handleDeviceCommand(
            @NonNull AssistantCommand command,
            boolean speakResponse
    ) {
        deviceCommandInProgress = true;
        sendButton.setEnabled(false);
        micButton.setEnabled(false);
        stopSpeechButton.setEnabled(false);
        setAssistantStatus(
                AppState.AssistantStatus.PROCESSING,
                getString(R.string.device_action_processing)
        );

        if (!command.isSupported()) {
            completeDeviceCommand(
                    false,
                    getString(R.string.device_action_unsupported),
                    speakResponse,
                    false
            );
            return;
        }
        if (!command.requiresConfirmation()) {
            executeDeviceCommand(command, speakResponse);
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.device_confirmation_title)
                .setMessage(getString(
                        R.string.device_confirmation_message,
                        command.getConfirmationDescription()
                ))
                .setNegativeButton(R.string.device_confirmation_cancel, (dialog, which) ->
                        completeDeviceCommand(
                                false,
                                getString(R.string.device_action_cancelled),
                                speakResponse,
                                true
                        ))
                .setPositiveButton(R.string.device_confirmation_allow, (dialog, which) ->
                        executeDeviceCommand(command, speakResponse))
                .setCancelable(false)
                .show();
    }

    private void executeDeviceCommand(
            @NonNull AssistantCommand command,
            boolean speakResponse
    ) {
        commandExecutor.execute(command, (success, message) ->
                completeDeviceCommand(success, message, speakResponse, false));
    }

    private void completeDeviceCommand(
            boolean success,
            @NonNull String message,
            boolean speakResponse,
            boolean cancelled
    ) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        deviceCommandInProgress = false;
        sendButton.setEnabled(true);
        micButton.setEnabled(true);
        stopSpeechButton.setEnabled(false);
        appendConversationLine(getString(R.string.chat_assistant_prefix), message);
        if (success || cancelled) {
            setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
        } else {
            setAssistantStatus(AppState.AssistantStatus.ERROR, message);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        }
        if (speakResponse) {
            speakResponse(message);
        }
    }

    private void sendMessageToGemini(
            @NonNull String message,
            @NonNull String memoryContext,
            boolean speakResponse
    ) {
        try {
            GeminiManager.getInstance().sendMessage(
                    message,
                    memoryContext,
                    new GeminiManager.Callback() {
                @Override
                public void onSuccess(
                        @NonNull String response,
                        @Nullable MemoryCandidate suggestion,
                        @NonNull String modelName
                ) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (!GeminiManager.PRIMARY_MODEL_NAME.equals(modelName)) {
                        Toast.makeText(
                                MainActivity.this,
                                getString(R.string.chat_fallback_model_used, modelName),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                    sendButton.setEnabled(true);
                    appendConversationLine(getString(R.string.chat_assistant_prefix), response);
                    if (suggestion != null) {
                        showMemorySuggestionConfirmation(suggestion);
                    }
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

    private void showExplicitSaveConfirmation(
            @NonNull MemoryCandidate candidate,
            boolean speakConfirmation
    ) {
        String details = getString(
                R.string.memory_explicit_save_message,
                getString(candidate.getCategory().getLabelResource()),
                candidate.getMemoryKey(),
                candidate.getMemoryValue()
        );
        setAssistantStatus(AppState.AssistantStatus.IDLE, getString(R.string.status_ready));
        new AlertDialog.Builder(this)
                .setTitle(R.string.memory_explicit_save_title)
                .setMessage(details)
                .setNegativeButton(R.string.memory_cancel_save, (dialog, which) ->
                        setAssistantStatus(AppState.AssistantStatus.IDLE,
                                getString(R.string.status_ready)))
                .setPositiveButton(R.string.memory_confirm_save, (dialog, which) ->
                        saveApprovedMemory(candidate, speakConfirmation))
                .show();
    }

    private void showMemorySuggestionConfirmation(@NonNull MemoryCandidate suggestion) {
        String details = getString(
                R.string.memory_suggestion_message,
                getString(suggestion.getCategory().getLabelResource()),
                suggestion.getMemoryKey(),
                suggestion.getMemoryValue()
        );
        new AlertDialog.Builder(this)
                .setTitle(R.string.memory_suggestion_title)
                .setMessage(details)
                .setNegativeButton(R.string.memory_cancel_save, null)
                .setPositiveButton(R.string.memory_confirm_save, (dialog, which) ->
                        saveApprovedMemory(suggestion, false))
                .show();
    }

    private void saveApprovedMemory(
            @NonNull MemoryCandidate candidate,
            boolean speakConfirmation
    ) {
        setAssistantStatus(AppState.AssistantStatus.PROCESSING,
                getString(R.string.memory_saving));
        memoryRepository.saveApprovedMemory(
                candidate,
                new MemoryRepository.ResultCallback<Long>() {
                    @Override
                    public void onSuccess(Long id) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        GeminiManager.clearHistoryAfterMemoryChange();
                        appendConversationLine(
                                getString(R.string.chat_assistant_prefix),
                                getString(R.string.memory_saved)
                        );
                        if (speakConfirmation && ttsManager != null) {
                            if (ttsManager.speak(getString(R.string.memory_saved))) {
                                stopSpeechButton.setEnabled(ttsManager.isSpeaking());
                            } else {
                                setAssistantStatus(AppState.AssistantStatus.IDLE,
                                        getString(R.string.status_ready));
                            }
                        } else {
                            setAssistantStatus(AppState.AssistantStatus.IDLE,
                                    getString(R.string.status_ready));
                        }
                        Toast.makeText(
                                MainActivity.this,
                                R.string.memory_saved,
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(@NonNull Exception error) {
                        if (!isFinishing() && !isDestroyed()) {
                            showVoiceError(getString(R.string.memory_save_error));
                        }
                    }
                }
        );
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
        if (deviceControlManager != null) {
            deviceControlManager.release();
            deviceControlManager = null;
        }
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
