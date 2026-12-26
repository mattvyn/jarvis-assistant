package com.jarvis.assistant.memory;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MemorySuggestionParser {
    private static final Pattern SUGGESTION_BLOCK = Pattern.compile(
            "<jarvis_memory_suggestion>\\s*(\\{.*?\\})\\s*</jarvis_memory_suggestion>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );
    private static final int MAX_KEY_LENGTH = 80;
    private static final int MAX_VALUE_LENGTH = 500;

    private MemorySuggestionParser() {
    }

    @NonNull
    public static Result parse(@NonNull String response, @NonNull String latestUserMessage) {
        Matcher matcher = SUGGESTION_BLOCK.matcher(response);
        StringBuffer visibleResponse = new StringBuffer();
        MemoryCandidate candidate = null;
        while (matcher.find()) {
            if (candidate == null) {
                candidate = parseCandidate(matcher.group(1), latestUserMessage);
            }
            matcher.appendReplacement(visibleResponse, "");
        }
        matcher.appendTail(visibleResponse);
        return new Result(visibleResponse.toString().trim(), candidate);
    }

    @Nullable
    private static MemoryCandidate parseCandidate(String jsonText, String userMessage) {
        try {
            JSONObject json = new JSONObject(jsonText);
            MemoryCategory category = MemoryCategory.fromStorageValue(
                    json.optString("category", null)
            );
            String key = json.optString("memory_key", "").trim();
            String value = json.optString("memory_value", "").trim();
            if (category == null || key.isEmpty() || key.length() > MAX_KEY_LENGTH
                    || value.isEmpty() || value.length() > MAX_VALUE_LENGTH
                    || !isVerbatimUserText(value, userMessage)) {
                return null;
            }
            return new MemoryCandidate(
                    category,
                    key,
                    value,
                    3,
                    MemoryCandidate.SOURCE_AI_SUGGESTION
            );
        } catch (JSONException | RuntimeException error) {
            return null;
        }
    }

    private static boolean isVerbatimUserText(String candidate, String userMessage) {
        return normalize(candidate).length() >= 3
                && normalize(userMessage).contains(normalize(candidate));
    }

    @NonNull
    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    public static final class Result {
        private final String visibleResponse;
        @Nullable
        private final MemoryCandidate suggestion;

        private Result(@NonNull String visibleResponse, @Nullable MemoryCandidate suggestion) {
            this.visibleResponse = visibleResponse;
            this.suggestion = suggestion;
        }

        @NonNull
        public String getVisibleResponse() {
            return visibleResponse;
        }

        @Nullable
        public MemoryCandidate getSuggestion() {
            return suggestion;
        }
    }
}
