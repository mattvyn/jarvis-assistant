package com.jarvis.assistant.memory;

import androidx.annotation.Nullable;

import com.jarvis.assistant.R;

public enum MemoryCategory {
    PERSONAL_CONTEXT("personal_context", R.string.memory_category_personal_context),
    PREFERENCES("preferences", R.string.memory_category_preferences),
    EDUCATION("education", R.string.memory_category_education),
    PROJECTS("projects", R.string.memory_category_projects),
    BEHAVIORAL_PREFERENCES(
            "behavioral_preferences",
            R.string.memory_category_behavioral_preferences
    ),
    TASKS_GOALS("tasks_goals", R.string.memory_category_tasks_goals),
    IMPORTANT_EVENTS("important_events", R.string.memory_category_important_events);

    private final String storageValue;
    private final int labelResource;

    MemoryCategory(String storageValue, int labelResource) {
        this.storageValue = storageValue;
        this.labelResource = labelResource;
    }

    public String getStorageValue() {
        return storageValue;
    }

    public int getLabelResource() {
        return labelResource;
    }

    @Nullable
    public static MemoryCategory fromStorageValue(String value) {
        if (value == null) {
            return null;
        }
        for (MemoryCategory category : values()) {
            if (category.storageValue.equalsIgnoreCase(value.trim())) {
                return category;
            }
        }
        return null;
    }
}
