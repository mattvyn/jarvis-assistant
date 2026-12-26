package com.jarvis.assistant.activities;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.widget.AdapterView;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.jarvis.assistant.R;
import com.jarvis.assistant.ai.GeminiManager;
import com.jarvis.assistant.memory.MemoryCandidate;
import com.jarvis.assistant.memory.MemoryCategory;
import com.jarvis.assistant.memory.MemoryItem;
import com.jarvis.assistant.memory.MemoryRepository;

import java.util.ArrayList;
import java.util.List;

public class MemoryActivity extends AppCompatActivity {
    private static final int MAX_MEMORY_KEY_LENGTH = 80;
    private static final int MAX_MEMORY_VALUE_LENGTH = 2000;
    private static final int DEBOUNCE_MILLIS = 250;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MemoryRepository repository;
    private TextInputEditText keyInput;
    private TextInputEditText valueInput;
    private TextInputEditText searchInput;
    private Spinner categoryInput;
    private Spinner importanceInput;
    private Spinner filterCategory;
    private LinearLayout memoryList;
    private TextView emptyState;
    private MaterialButton addButton;
    private Runnable pendingSearch;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_memory);

        repository = MemoryRepository.getInstance(getApplicationContext());
        keyInput = findViewById(R.id.memoryKeyInput);
        valueInput = findViewById(R.id.memoryValueInput);
        searchInput = findViewById(R.id.memorySearchInput);
        categoryInput = findViewById(R.id.memoryCategoryInput);
        importanceInput = findViewById(R.id.memoryImportanceInput);
        filterCategory = findViewById(R.id.memoryFilterCategory);
        memoryList = findViewById(R.id.memoryList);
        emptyState = findViewById(R.id.memoryEmptyState);
        addButton = findViewById(R.id.addMemoryButton);

        categoryInput.setAdapter(createAdapter(categoryLabels()));
        importanceInput.setAdapter(createAdapter(importanceLabels()));

        ArrayList<String> filterLabels = new ArrayList<>();
        filterLabels.add(getString(R.string.memory_filter_all));
        filterLabels.addAll(categoryLabels());
        filterCategory.setAdapter(createAdapter(filterLabels));
        filterCategory.setOnItemSelectedListener(new SimpleSelectionListener(this::loadMemories));

        addButton.setOnClickListener(view -> addMemory());
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (pendingSearch != null) {
                    mainHandler.removeCallbacks(pendingSearch);
                }
                pendingSearch = MemoryActivity.this::loadMemories;
                mainHandler.postDelayed(pendingSearch, DEBOUNCE_MILLIS);
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });
        loadMemories();
    }

    private void addMemory() {
        String key = textOf(keyInput);
        String value = textOf(valueInput);
        if (key.isEmpty() || value.isEmpty()) {
            Toast.makeText(this, R.string.memory_invalid_input, Toast.LENGTH_LONG).show();
            return;
        }

        MemoryCandidate candidate = new MemoryCandidate(
                MemoryCategory.values()[categoryInput.getSelectedItemPosition()],
                key,
                value,
                importanceInput.getSelectedItemPosition() + 1,
                MemoryCandidate.SOURCE_MANUAL
        );
        addButton.setEnabled(false);
        repository.saveApprovedMemory(candidate, new MemoryRepository.ResultCallback<Long>() {
            @Override
            public void onSuccess(Long id) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                GeminiManager.clearHistoryAfterMemoryChange();
                keyInput.setText("");
                valueInput.setText("");
                addButton.setEnabled(true);
                Toast.makeText(MemoryActivity.this, R.string.memory_saved, Toast.LENGTH_SHORT).show();
                loadMemories();
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (!isFinishing() && !isDestroyed()) {
                    addButton.setEnabled(true);
                    Toast.makeText(
                            MemoryActivity.this,
                            R.string.memory_save_error,
                            Toast.LENGTH_LONG
                    ).show();
                }
            }
        });
    }

    private void loadMemories() {
        String query = textOf(searchInput);
        int filterPosition = filterCategory.getSelectedItemPosition();
        MemoryCategory category = filterPosition <= 0
                ? null
                : MemoryCategory.values()[filterPosition - 1];
        repository.loadMemories(query, category, new MemoryRepository.ResultCallback<List<MemoryItem>>() {
            @Override
            public void onSuccess(List<MemoryItem> memories) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                memoryList.removeAllViews();
                emptyState.setVisibility(memories.isEmpty() ? View.VISIBLE : View.GONE);
                for (MemoryItem memory : memories) {
                    memoryList.addView(createMemoryCard(memory));
                }
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(
                            MemoryActivity.this,
                            R.string.memory_retrieval_error,
                            Toast.LENGTH_LONG
                    ).show();
                }
            }
        });
    }

    @NonNull
    private View createMemoryCard(@NonNull MemoryItem memory) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = dp(12);
        card.setLayoutParams(cardParams);
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.jarvis_surface));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.jarvis_surface_variant));
        card.setStrokeWidth(dp(1));
        card.setRadius(dp(12));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(14), dp(14), dp(10));
        card.addView(content);

        TextView label = new TextView(this);
        label.setText(R.string.memory_edit_heading);
        label.setTextColor(ContextCompat.getColor(this, R.color.jarvis_cyan));
        label.setTextSize(14);
        content.addView(label);

        Spinner category = new Spinner(this);
        category.setAdapter(createAdapter(categoryLabels()));
        category.setSelection(memory.getCategory().ordinal());
        content.addView(category, matchWrapParams());

        EditText key = createEditField(
                getString(R.string.memory_key_hint),
                memory.getMemoryKey(),
                1,
                MAX_MEMORY_KEY_LENGTH
        );
        content.addView(key, matchWrapParams());

        EditText value = createEditField(
                getString(R.string.memory_value_hint),
                memory.getMemoryValue(),
                2,
                MAX_MEMORY_VALUE_LENGTH
        );
        content.addView(value, matchWrapParams());

        Spinner importance = new Spinner(this);
        importance.setAdapter(createAdapter(importanceLabels()));
        importance.setSelection(memory.getImportance() - 1);
        content.addView(importance, matchWrapParams());

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END);
        MaterialButton deleteButton = new MaterialButton(this);
        deleteButton.setText(R.string.memory_delete);
        MaterialButton saveButton = new MaterialButton(this);
        saveButton.setText(R.string.memory_edit_save);
        actions.addView(deleteButton);
        actions.addView(saveButton);
        content.addView(actions);

        saveButton.setOnClickListener(view -> {
            MemoryCandidate updated = new MemoryCandidate(
                    MemoryCategory.values()[category.getSelectedItemPosition()],
                    textOf(key),
                    textOf(value),
                    importance.getSelectedItemPosition() + 1,
                    memory.getSource()
            );
            saveButton.setEnabled(false);
            repository.updateMemory(memory.getId(), updated,
                    new MemoryRepository.ResultCallback<Void>() {
                        @Override
                        public void onSuccess(Void ignored) {
                            if (!isFinishing() && !isDestroyed()) {
                                GeminiManager.clearHistoryAfterMemoryChange();
                                Toast.makeText(
                                        MemoryActivity.this,
                                        R.string.memory_updated,
                                        Toast.LENGTH_SHORT
                                ).show();
                                loadMemories();
                            }
                        }

                        @Override
                        public void onError(@NonNull Exception error) {
                            if (!isFinishing() && !isDestroyed()) {
                                saveButton.setEnabled(true);
                                Toast.makeText(
                                        MemoryActivity.this,
                                        R.string.memory_update_error,
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                    });
        });

        deleteButton.setOnClickListener(view -> new AlertDialog.Builder(this)
                .setTitle(R.string.memory_delete_title)
                .setMessage(R.string.memory_delete_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.memory_delete, (dialog, which) -> {
                    deleteButton.setEnabled(false);
                    repository.deleteMemory(
                            memory.getId(),
                            new MemoryRepository.ResultCallback<Void>() {
                                @Override
                                public void onSuccess(Void ignored) {
                                    if (!isFinishing() && !isDestroyed()) {
                                        GeminiManager.clearHistoryAfterMemoryChange();
                                        Toast.makeText(
                                                MemoryActivity.this,
                                                R.string.memory_deleted,
                                                Toast.LENGTH_SHORT
                                        ).show();
                                        loadMemories();
                                    }
                                }

                                @Override
                                public void onError(@NonNull Exception error) {
                                    if (!isFinishing() && !isDestroyed()) {
                                        deleteButton.setEnabled(true);
                                        Toast.makeText(
                                                MemoryActivity.this,
                                                R.string.memory_delete_error,
                                                Toast.LENGTH_LONG
                                        ).show();
                                    }
                                }
                            }
                    );
                })
                .show());

        return card;
    }

    @NonNull
    private EditText createEditField(
            @NonNull String hint,
            @NonNull String value,
            int minLines,
            int maxLength
    ) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(value);
        field.setTextColor(ContextCompat.getColor(this, R.color.jarvis_text));
        field.setHintTextColor(ContextCompat.getColor(this, R.color.jarvis_muted));
        field.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.jarvis_cyan))
        );
        field.setMinLines(minLines);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        return field;
    }

    @NonNull
    private ArrayList<String> categoryLabels() {
        ArrayList<String> labels = new ArrayList<>();
        for (MemoryCategory category : MemoryCategory.values()) {
            labels.add(getString(category.getLabelResource()));
        }
        return labels;
    }

    @NonNull
    private ArrayList<String> importanceLabels() {
        return new ArrayList<>(java.util.Arrays.asList(
                getResources().getStringArray(R.array.memory_importance_levels)
        ));
    }

    @NonNull
    private ArrayAdapter<String> createAdapter(@NonNull List<String> labels) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                labels
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    @NonNull
    private LinearLayout.LayoutParams matchWrapParams() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @NonNull
    private static String textOf(@Nullable android.widget.TextView view) {
        return view == null || view.getText() == null
                ? ""
                : view.getText().toString().trim();
    }

    private static final class SimpleSelectionListener
            implements AdapterView.OnItemSelectedListener {
        private final Runnable onSelection;

        private SimpleSelectionListener(@NonNull Runnable onSelection) {
            this.onSelection = onSelection;
        }

        @Override
        public void onItemSelected(
                AdapterView<?> parent,
                View view,
                int position,
                long id
        ) {
            onSelection.run();
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }

    @Override
    protected void onDestroy() {
        if (pendingSearch != null) {
            mainHandler.removeCallbacks(pendingSearch);
        }
        super.onDestroy();
    }
}
