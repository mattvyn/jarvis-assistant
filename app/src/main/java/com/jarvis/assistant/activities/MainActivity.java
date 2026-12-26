package com.jarvis.assistant.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.jarvis.assistant.BuildConfig;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.jarvis.assistant.R;
import com.jarvis.assistant.ai.ChatErrorMapper;
import com.jarvis.assistant.ai.GeminiManager;
import com.jarvis.assistant.utils.AppState;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "JarvisGemini";

    private TextView statusText;
    private TextView conversationText;
    private NestedScrollView conversationScroll;
    private StringBuilder conversationTranscript;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        statusText.setText(AppState.getInstance().getStatusMessage());
        conversationText = findViewById(R.id.conversationText);
        conversationScroll = findViewById(R.id.conversationScroll);
        conversationTranscript = new StringBuilder();

        ImageView micButton = findViewById(R.id.micButton);
        micButton.setEnabled(false);
        micButton.setAlpha(0.55f);
        micButton.setOnClickListener(view -> Toast.makeText(
                this,
                "Voice input will be enabled in Phase 3.",
                Toast.LENGTH_SHORT
        ).show());

        MaterialButton historyButton = findViewById(R.id.historyButton);
        historyButton.setOnClickListener(view ->
                openPlaceholderActivity(HistoryActivity.class, getString(R.string.history)));

        MaterialButton notesTasksButton = findViewById(R.id.notesTasksButton);
        notesTasksButton.setOnClickListener(view ->
                openPlaceholderActivity(PersonalAssistantActivity.class,
                        getString(R.string.notes_tasks)));

        TextInputEditText messageInput = findViewById(R.id.messageInput);
        MaterialButton sendButton = findViewById(R.id.sendButton);
        sendButton.setOnClickListener(view -> {
            String message = messageInput.getText() == null
                    ? ""
                    : messageInput.getText().toString().trim();
            if (message.isEmpty()) {
                Toast.makeText(this, "Enter a request.", Toast.LENGTH_SHORT).show();
                return;
            }

            appendConversationLine(getString(R.string.chat_user_prefix), message);
            messageInput.setText("");
            sendButton.setEnabled(false);
            setAssistantStatus(AppState.AssistantStatus.PROCESSING,
                    getString(R.string.chat_processing));

            try {
                GeminiManager.getInstance().sendMessage(message, new GeminiManager.Callback() {
                    @Override
                    public void onSuccess(@NonNull String response) {
                        setAssistantStatus(AppState.AssistantStatus.IDLE,
                                getString(R.string.status_ready));
                        sendButton.setEnabled(true);
                        appendConversationLine(getString(R.string.chat_assistant_prefix), response);
                    }

                    @Override
                    public void onFailure(@NonNull String userMessage) {
                        showChatFailure(sendButton, userMessage);
                    }

                    @Override
                    public void onBusy() {
                        sendButton.setEnabled(true);
                        appendConversationLine(
                                getString(R.string.chat_assistant_prefix),
                                "A request is already in progress. Please wait for it to finish."
                        );
                    }
                });
            } catch (RuntimeException | ExceptionInInitializerError error) {
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Firebase AI Logic initialization failed", error);
                }
                showChatFailure(sendButton, ChatErrorMapper.toUserMessage(error));
            }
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
    }

    private void showChatFailure(@NonNull MaterialButton sendButton, @NonNull String message) {
        setAssistantStatus(AppState.AssistantStatus.ERROR, message);
        sendButton.setEnabled(true);
        appendConversationLine(getString(R.string.chat_assistant_prefix), message);
    }

    private void openPlaceholderActivity(@NonNull Class<?> activityClass, @NonNull String title) {
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(PlaceholderActivity.EXTRA_TITLE, title);
        startActivity(intent);
    }
}
