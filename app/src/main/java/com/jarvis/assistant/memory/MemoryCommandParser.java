package com.jarvis.assistant.memory;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MemoryCommandParser {
    private static final Pattern SAVE_COMMAND = Pattern.compile(
            "^\\s*(?:please\\s+)?(?:remember|save)(?:\\s+(?:that|this))?\\s*"
                    + "(?::\\s*|-\\s*)?(.*)$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    private MemoryCommandParser() {
    }

    @NonNull
    public static Result parse(@NonNull String text) {
        Matcher matcher = SAVE_COMMAND.matcher(text);
        if (!matcher.matches()) {
            return new Result(false, "");
        }
        return new Result(true, matcher.group(1).trim());
    }

    @NonNull
    public static MemoryCandidate createCandidate(
            @NonNull String text,
            @NonNull String source
    ) {
        String value = text.trim();
        MemoryCategory category = classify(value);
        return new MemoryCandidate(category, keyFor(category), value, 3, source);
    }

    @NonNull
    private static MemoryCategory classify(String text) {
        String value = text.toLowerCase(Locale.ROOT);
        if (containsAny(value, "please call me", "respond", "answer in", "tone", "format",
                "explain things", "always use", "avoid using")) {
            return MemoryCategory.BEHAVIORAL_PREFERENCES;
        }
        if (containsAny(value, "study", "student", "school", "university", "degree",
                "course", "class", "learning")) {
            return MemoryCategory.EDUCATION;
        }
        if (containsAny(value, "project", "building", "developing", "working on")) {
            return MemoryCategory.PROJECTS;
        }
        if (containsAny(value, "goal", "want to", "plan to", "aim to", "task")) {
            return MemoryCategory.TASKS_GOALS;
        }
        if (containsAny(value, "birthday", "anniversary", "graduated", "moved to",
                "started on", "important event")) {
            return MemoryCategory.IMPORTANT_EVENTS;
        }
        if (containsAny(value, "prefer", "like", "love", "enjoy", "dislike", "favorite",
                "favourite")) {
            return MemoryCategory.PREFERENCES;
        }
        return MemoryCategory.PERSONAL_CONTEXT;
    }

    @NonNull
    private static String keyFor(@NonNull MemoryCategory category) {
        switch (category) {
            case PREFERENCES:
                return "preference";
            case EDUCATION:
                return "education";
            case PROJECTS:
                return "project";
            case BEHAVIORAL_PREFERENCES:
                return "response preference";
            case TASKS_GOALS:
                return "goal";
            case IMPORTANT_EVENTS:
                return "important event";
            case PERSONAL_CONTEXT:
            default:
                return "personal context";
        }
    }

    private static boolean containsAny(String text, String... terms) {
        for (String term : terms) {
            if (text.contains(term)) {
                return true;
            }
        }
        return false;
    }

    public static final class Result {
        private final boolean saveCommand;
        private final String content;

        private Result(boolean saveCommand, @NonNull String content) {
            this.saveCommand = saveCommand;
            this.content = content;
        }

        public boolean isSaveCommand() {
            return saveCommand;
        }

        @NonNull
        public String getContent() {
            return content;
        }
    }
}
