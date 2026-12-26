package com.jarvis.assistant.commands;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CommandParser {
    private static final Pattern FLASHLIGHT_ON = Pattern.compile(
            "^(?:(?:turn|switch) on (?:the )?(?:flashlight|torch)|"
                    + "(?:turn|switch) (?:the )?(?:flashlight|torch) on|"
                    + "enable (?:the )?(?:flashlight|torch)|"
                    + "(?:flashlight|torch) on)$"
    );
    private static final Pattern FLASHLIGHT_OFF = Pattern.compile(
            "^(?:(?:turn|switch) off (?:the )?(?:flashlight|torch)|"
                    + "(?:turn|switch) (?:the )?(?:flashlight|torch) off|"
                    + "disable (?:the )?(?:flashlight|torch)|"
                    + "(?:flashlight|torch) off)$"
    );
    private static final Pattern BATTERY_QUERY = Pattern.compile(
            "^(?:battery(?: level| status| percentage)?|"
                    + "(?:what|whats|what is) (?:my |the )?battery"
                    + "(?: level| status| percentage)?|"
                    + "what percentage is (?:my |the )?battery|"
                    + "how much battery (?:do i have|is left|remains)|"
                    + "(?:check|get|read|show) (?:my |the )?battery"
                    + "(?: level| status| percentage)?)$"
    );
    private static final Pattern APP_LAUNCH = Pattern.compile(
            "^(?:open|launch|start) (?:the )?(?:app )?(.+)$"
    );

    private CommandParser() {
    }

    public static AssistantCommand parse(@NonNull String message) {
        String text = normalize(message);
        if (text.isEmpty()) {
            return null;
        }

        if (FLASHLIGHT_ON.matcher(text).matches()) {
            return AssistantCommand.setFlashlight(true);
        }
        if (FLASHLIGHT_OFF.matcher(text).matches()) {
            return AssistantCommand.setFlashlight(false);
        }
        if (BATTERY_QUERY.matcher(text).matches()) {
            return AssistantCommand.readBattery();
        }

        if (isVolumeIncrease(text)) {
            return AssistantCommand.adjustVolume(1);
        }
        if (isVolumeDecrease(text)) {
            return AssistantCommand.adjustVolume(-1);
        }

        AssistantCommand settingsCommand = parseSettings(text);
        if (settingsCommand != null) {
            return settingsCommand;
        }

        Matcher appMatcher = APP_LAUNCH.matcher(text);
        if (appMatcher.matches()) {
            return parseAllowedApp(appMatcher.group(1));
        }

        if (looksLikeUnsupportedDeviceRequest(text)) {
            return AssistantCommand.unsupported();
        }
        return null;
    }

    @NonNull
    private static String normalize(String message) {
        String text = message.toLowerCase(Locale.ROOT)
                .replace('\u2019', '\'')
                .replace("'", "")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
        boolean changed;
        do {
            changed = false;
            for (String prefix : new String[]{"jarvis ", "please ", "can you ",
                    "could you ", "would you "}) {
                if (text.startsWith(prefix)) {
                    text = text.substring(prefix.length()).trim();
                    changed = true;
                    break;
                }
            }
        } while (changed);
        if (text.endsWith(" please")) {
            text = text.substring(0, text.length() - " please".length()).trim();
        }
        return text;
    }

    private static boolean isVolumeIncrease(String text) {
        return matchesAny(text,
                "turn up volume",
                "turn up the volume",
                "turn volume up",
                "turn the volume up",
                "increase volume",
                "increase the volume",
                "raise volume",
                "raise the volume",
                "volume up",
                "make volume louder",
                "make the volume louder"
        );
    }

    private static boolean isVolumeDecrease(String text) {
        return matchesAny(text,
                "turn down volume",
                "turn down the volume",
                "turn volume down",
                "turn the volume down",
                "decrease volume",
                "decrease the volume",
                "lower volume",
                "lower the volume",
                "volume down",
                "make volume quieter",
                "make the volume quieter"
        );
    }

    private static AssistantCommand parseSettings(String text) {
        if (matchesAny(text, "open wifi settings", "open wi fi settings",
                "wifi settings", "wi fi settings", "open network settings")) {
            return AssistantCommand.openSettings(AssistantCommand.Target.WIFI_SETTINGS);
        }
        if (matchesAny(text, "open sound settings", "sound settings")) {
            return AssistantCommand.openSettings(AssistantCommand.Target.SOUND_SETTINGS);
        }
        if (matchesAny(text, "open display settings", "display settings")) {
            return AssistantCommand.openSettings(AssistantCommand.Target.DISPLAY_SETTINGS);
        }
        if (matchesAny(text, "open settings", "open android settings")) {
            return AssistantCommand.openSettings(AssistantCommand.Target.GENERAL_SETTINGS);
        }
        return null;
    }

    private static AssistantCommand parseAllowedApp(String appName) {
        String normalizedName = appName.endsWith(" app")
                ? appName.substring(0, appName.length() - " app".length()).trim()
                : appName;
        switch (normalizedName) {
            case "youtube":
            case "you tube":
                return AssistantCommand.openApp(AssistantCommand.Target.YOUTUBE);
            case "chrome":
            case "google chrome":
                return AssistantCommand.openApp(AssistantCommand.Target.CHROME);
            case "maps":
            case "google maps":
                return AssistantCommand.openApp(AssistantCommand.Target.MAPS);
            default:
                return AssistantCommand.unsupported();
        }
    }

    private static boolean looksLikeUnsupportedDeviceRequest(String text) {
        boolean deviceTarget = containsAnyPhrase(text,
                "flashlight", "torch", "battery", "volume", "wifi", "wi fi", "bluetooth",
                "airplane mode", "mobile data", "hotspot", "location", "brightness",
                "camera", "microphone", "settings", "ringer", "do not disturb",
                "screen rotation", "rotation", "nfc", "notifications"
        );
        if (!deviceTarget) {
            return false;
        }
        boolean actionRequest = containsAnyPhrase(text,
                "turn", "switch", "enable", "disable", "set", "change", "increase",
                "decrease", "raise", "lower", "adjust", "activate", "deactivate",
                "open", "launch", "start"
        );
        boolean deviceStatusQuery = containsAnyPhrase(text,
                "check", "read", "show", "get", "current", "status", "level",
                "what is my", "whats my", "what is the current", "whats the current"
        );
        return actionRequest || deviceStatusQuery;
    }

    private static boolean matchesAny(String text, String... options) {
        for (String option : options) {
            if (text.equals(option)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAnyPhrase(String text, String... phrases) {
        String paddedText = " " + text + " ";
        for (String phrase : phrases) {
            if (paddedText.contains(" " + phrase + " ")) {
                return true;
            }
        }
        return false;
    }
}
