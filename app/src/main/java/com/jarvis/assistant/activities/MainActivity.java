package com.jarvis.assistant.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.jarvis.assistant.R;
import com.jarvis.assistant.utils.AppState;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView statusText = findViewById(R.id.statusText);
        statusText.setText(AppState.getInstance().getStatusMessage());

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
            Toast.makeText(this, "Gemini conversation is scheduled for Phase 2.",
                    Toast.LENGTH_SHORT).show();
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

    private void openPlaceholderActivity(@NonNull Class<?> activityClass, @NonNull String title) {
        Intent intent = new Intent(this, activityClass);
        intent.putExtra(PlaceholderActivity.EXTRA_TITLE, title);
        startActivity(intent);
    }
}
