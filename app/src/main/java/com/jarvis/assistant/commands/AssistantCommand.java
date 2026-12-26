package com.jarvis.assistant.commands;

public final class AssistantCommand {
    public enum Type {
        OPEN_APP,
        SET_FLASHLIGHT,
        READ_BATTERY,
        ADJUST_VOLUME,
        OPEN_SETTINGS,
        UNSUPPORTED
    }

    public enum Target {
        NONE,
        YOUTUBE,
        CHROME,
        MAPS,
        WIFI_SETTINGS,
        SOUND_SETTINGS,
        DISPLAY_SETTINGS,
        GENERAL_SETTINGS
    }

    private final Type type;
    private final Target target;
    private final boolean enabled;
    private final int volumeAdjustment;

    private AssistantCommand(
            Type type,
            Target target,
            boolean enabled,
            int volumeAdjustment
    ) {
        this.type = type;
        this.target = target;
        this.enabled = enabled;
        this.volumeAdjustment = volumeAdjustment;
    }

    static AssistantCommand openApp(Target app) {
        return new AssistantCommand(Type.OPEN_APP, app, false, 0);
    }

    static AssistantCommand setFlashlight(boolean enabled) {
        return new AssistantCommand(Type.SET_FLASHLIGHT, Target.NONE, enabled, 0);
    }

    static AssistantCommand readBattery() {
        return new AssistantCommand(Type.READ_BATTERY, Target.NONE, false, 0);
    }

    static AssistantCommand adjustVolume(int adjustment) {
        return new AssistantCommand(Type.ADJUST_VOLUME, Target.NONE, false, adjustment);
    }

    static AssistantCommand openSettings(Target settings) {
        return new AssistantCommand(Type.OPEN_SETTINGS, settings, false, 0);
    }

    static AssistantCommand unsupported() {
        return new AssistantCommand(Type.UNSUPPORTED, Target.NONE, false, 0);
    }

    public Type getType() {
        return type;
    }

    public Target getTarget() {
        return target;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getVolumeAdjustment() {
        return volumeAdjustment;
    }

    public boolean isSupported() {
        return type != Type.UNSUPPORTED;
    }

    public boolean requiresConfirmation() {
        return type == Type.SET_FLASHLIGHT || type == Type.ADJUST_VOLUME;
    }

    public String getConfirmationDescription() {
        if (type == Type.SET_FLASHLIGHT) {
            return enabled ? "turn on the flashlight" : "turn off the flashlight";
        }
        if (type == Type.ADJUST_VOLUME) {
            return volumeAdjustment > 0 ? "increase media volume" : "decrease media volume";
        }
        return "";
    }
}
