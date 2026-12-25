package com.jarvis.assistant.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.jarvis.assistant.R;
import com.jarvis.assistant.utils.PermissionExplanationManager;

public class SettingsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        setTitle(R.string.nav_settings);

        MaterialButton microphoneButton = findViewById(R.id.microphoneExplanationButton);
        microphoneButton.setOnClickListener(view -> showExplanation(
                "Microphone",
                PermissionExplanationManager.microphoneExplanation()
        ));

        MaterialButton messageMemoryButton = findViewById(R.id.messageMemoryButton);
        messageMemoryButton.setOnClickListener(view -> {
            showExplanation(
                    "Notification Access",
                    PermissionExplanationManager.notificationAccessExplanation()
            );
            Intent intent = new Intent(this, MessageMemoryActivity.class);
            intent.putExtra(PlaceholderActivity.EXTRA_TITLE, getString(R.string.message_memory));
            startActivity(intent);
        });

        MaterialButton gmailButton = findViewById(R.id.gmailButton);
        gmailButton.setOnClickListener(view -> {
            showExplanation("Gmail", PermissionExplanationManager.gmailExplanation());
            Intent intent = new Intent(this, EmailActivity.class);
            intent.putExtra(PlaceholderActivity.EXTRA_TITLE, getString(R.string.gmail));
            startActivity(intent);
        });

        MaterialButton aboutButton = findViewById(R.id.aboutButton);
        aboutButton.setOnClickListener(view -> {
            Intent intent = new Intent(this, AboutActivity.class);
            intent.putExtra(PlaceholderActivity.EXTRA_TITLE, getString(R.string.about));
            startActivity(intent);
        });
    }

    private void showExplanation(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    public void showNotificationExplanation(android.view.View view) {
        showExplanation("Notification Access",
                PermissionExplanationManager.notificationAccessExplanation());
    }

    public void showGmailExplanation(android.view.View view) {
        showExplanation("Gmail",
                PermissionExplanationManager.gmailExplanation());
    }
}
