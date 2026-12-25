package com.jarvis.assistant.utils;

public final class PermissionExplanationManager {
    private PermissionExplanationManager() {
    }

    public static String microphoneExplanation() {
        return "JARVIS will request microphone access only when manual voice input is enabled in a later phase. "
                + "No wake word or background listening will be used.";
    }

    public static String notificationAccessExplanation() {
        return "Notification access is optional. JARVIS will capture only new notifications from user-approved "
                + "messaging apps after this feature is enabled. It will not import old inbox messages.";
    }

    public static String gmailExplanation() {
        return "Gmail access is optional and read-only. JARVIS will request Google account authorization and "
                + "gmail.readonly only when you explicitly connect Gmail.";
    }
}
