package com.jarvis.assistant.memory;

import androidx.annotation.NonNull;

public final class MemoryItem {
    private final long id;
    private final MemoryCategory category;
    private final String memoryKey;
    private final String memoryValue;
    private final int importance;
    private final long createdAt;
    private final long updatedAt;
    private final String source;
    private final String consentStatus;
    private final long consentAt;

    public MemoryItem(
            long id,
            @NonNull MemoryCategory category,
            @NonNull String memoryKey,
            @NonNull String memoryValue,
            int importance,
            long createdAt,
            long updatedAt,
            @NonNull String source,
            @NonNull String consentStatus,
            long consentAt
    ) {
        this.id = id;
        this.category = category;
        this.memoryKey = memoryKey;
        this.memoryValue = memoryValue;
        this.importance = importance;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.source = source;
        this.consentStatus = consentStatus;
        this.consentAt = consentAt;
    }

    public long getId() {
        return id;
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

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    @NonNull
    public String getSource() {
        return source;
    }

    @NonNull
    public String getConsentStatus() {
        return consentStatus;
    }

    public long getConsentAt() {
        return consentAt;
    }
}
