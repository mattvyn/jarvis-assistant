package com.jarvis.assistant.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.jarvis.assistant.R;

public abstract class PlaceholderActivity extends AppCompatActivity {
    public static final String EXTRA_TITLE = "extra_title";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_placeholder);

        TextView title = findViewById(R.id.placeholderTitle);
        String activityTitle = getIntent().getStringExtra(EXTRA_TITLE);
        if (activityTitle == null || activityTitle.trim().isEmpty()) {
            activityTitle = getDefaultTitle();
        }
        title.setText(activityTitle);
        setTitle(activityTitle);
    }

    protected abstract String getDefaultTitle();
}
