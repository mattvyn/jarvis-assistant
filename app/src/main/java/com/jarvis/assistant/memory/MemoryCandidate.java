package com.jarvis.assistant.memory;

import androidx.annotation.NonNull;

public final class MemoryCandidate {
    public static final String SOURCE_EXPLICIT = "explicit_save";
    public static final String SOURCE_AI_SUGGESTION = "ai_suggestion";
    public static final String SOURCE_MANUAL = "manual_entry";

    private final MemoryCategory category;
    private final String memoryKey;
    private final String memoryValue;
    private final int importance;
    private final String source;

    public MemoryCandidate(
            @NonNull MemoryCategory category,
            @NonNull String memoryKey,
            @NonNull String memoryValue,
            int importance,
            @NonNull String source
    ) {
        this.category = category;
        this.memoryKey = memoryKey;
        this.memoryValue = memoryValue;
        this.importance = importance;
        this.source = source;
    }

    @NonNull
    public MemoryCategory getCategory() {
        return category;
    }

    @NonNull
    public String getMemoryKey() {
        return memoryKey;
    }

    @NonNull
    public String getMemoryValue() {
        return memoryValue;
    }

    public int getImportance() {
        return importance;
    }

    @NonNull
    public String getSource() {
        return source;
    }
}
