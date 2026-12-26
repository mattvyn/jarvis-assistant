package com.jarvis.assistant.ai;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeoutException;

public final class ChatErrorMapper {
    private ChatErrorMapper() {
    }

    public static boolean isQuotaError(@NonNull Throwable error) {
        StringBuilder details = new StringBuilder();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = error;
        while (current != null && seen.add(current)) {
            if (current.getMessage() != null) {
                details.append(' ').append(current.getMessage());
            }
            current = current.getCause();
        }
        String normalized = details.toString().toLowerCase(Locale.ROOT);
        return containsAny(normalized, "429", "resource_exhausted", "quota", "rate limit");
    }

    public static boolean isTimeoutError(@NonNull Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = error;
        while (current != null && seen.add(current)) {
            if (current instanceof TimeoutException || current instanceof SocketTimeoutException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase(Locale.ROOT);
                if (containsAny(normalized, "timeout", "timed out", "time out")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    @NonNull
    public static String allFreeTierModelsRateLimitedMessage() {
        return "All free-tier Gemini models are currently rate-limited or out of quota. "
                + "Please wait a little and try again.";
    }

    @NonNull
    public static String allFreeTierModelsUnavailableMessage() {
        return "All free-tier Gemini models are currently unavailable or timing out. "
                + "Please wait a little and try again.";
    }

    @NonNull
    public static String toUserMessage(@NonNull Throwable error) {
        StringBuilder details = new StringBuilder();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = error;
        boolean networkFailure = false;
        while (current != null && seen.add(current)) {
            if (current instanceof IOException
                    || current instanceof UnknownHostException
                    || current instanceof SocketTimeoutException
                    || current instanceof ConnectException
                    || current instanceof TimeoutException) {
                networkFailure = true;
            }
            if (current.getMessage() != null) {
                details.append(' ').append(current.getMessage());
            }
            current = current.getCause();
        }

        String normalized = details.toString().toLowerCase(Locale.ROOT);
        if (isQuotaError(error)) {
            return "Gemini is busy or the free-tier request limit has been reached. "
                    + "Please wait a little and try again.";
        }
        if (networkFailure) {
            return "JARVIS can't reach Gemini right now. Check your internet connection and try again.";
        }
        if (containsAny(normalized, "unknownhost", "unable to resolve host", "sockettimeout",
                "timeout", "failed to connect", "network is unreachable", "no internet",
                "host unavailable")) {
            return "JARVIS can't reach Gemini right now. Check your internet connection and try again.";
        }
        if (containsAny(normalized, "401", "403", "unauthenticated", "permission denied",
                "permission_denied", "app check", "appcheck", "app_check", "attestation",
                "api key not valid")) {
            return "JARVIS couldn't access Gemini. Check Firebase AI Logic setup and App Check configuration.";
        }
        return "JARVIS couldn't get a response from Gemini. Please try again later.";
    }

    private static boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }
        return false;
    }
}
