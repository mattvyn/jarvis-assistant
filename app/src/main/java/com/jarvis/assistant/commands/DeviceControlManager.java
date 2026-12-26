package com.jarvis.assistant.commands;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.jarvis.assistant.R;

import java.util.HashMap;
import java.util.Map;

public final class DeviceControlManager {
    private static final String TAG = "JarvisDeviceControl";
    private static final long TORCH_VERIFY_TIMEOUT_MILLIS = 3000L;

    private final Context context;
    private final PackageManager packageManager;
    @Nullable
    private final CameraManager cameraManager;
    @Nullable
    private final BatteryManager batteryManager;
    @Nullable
    private final AudioManager audioManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Boolean> torchStates = new HashMap<>();
    private PendingTorch pendingTorch;

    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(@NonNull String cameraId, boolean enabled) {
            torchStates.put(cameraId, enabled);
            PendingTorch pending = pendingTorch;
            if (pending != null
                    && pending.cameraId.equals(cameraId)
                    && pending.enabled == enabled) {
                String result = context.getString(enabled
                        ? R.string.device_flashlight_on
                        : R.string.device_flashlight_off);
                finishTorch(pending, true, result);
            }
        }

        @Override
        public void onTorchModeUnavailable(@NonNull String cameraId) {
            PendingTorch pending = pendingTorch;
            if (pending != null && pending.cameraId.equals(cameraId)) {
                finishTorch(
                        pending,
                        false,
                        context.getString(R.string.device_flashlight_unavailable)
                );
            }
        }
    };

    public DeviceControlManager(@NonNull Context context) {
        this.context = context.getApplicationContext();
        packageManager = this.context.getPackageManager();
        cameraManager = this.context.getSystemService(CameraManager.class);
        batteryManager = this.context.getSystemService(BatteryManager.class);
        audioManager = this.context.getSystemService(AudioManager.class);
        if (cameraManager != null) {
            cameraManager.registerTorchCallback(torchCallback, mainHandler);
        }
    }

    public void execute(
            @NonNull AssistantCommand command,
            @NonNull CommandExecutor.Callback callback
    ) {
        switch (command.getType()) {
            case OPEN_APP:
                openAllowedApp(command.getTarget(), callback);
                return;
            case SET_FLASHLIGHT:
                setFlashlight(command.isEnabled(), callback);
                return;
            case READ_BATTERY:
                readBattery(callback);
                return;
            case ADJUST_VOLUME:
                adjustMediaVolume(command.getVolumeAdjustment(), callback);
                return;
            case OPEN_SETTINGS:
                openSettings(command.getTarget(), callback);
                return;
            case UNSUPPORTED:
            default:
                callback.onComplete(
                        false,
                        context.getString(R.string.device_action_unsupported)
                );
        }
    }

    public void release() {
        if (cameraManager != null) {
            cameraManager.unregisterTorchCallback(torchCallback);
        }
        if (pendingTorch != null) {
            mainHandler.removeCallbacks(pendingTorch.timeout);
            pendingTorch = null;
        }
    }

    private void openAllowedApp(
            AssistantCommand.Target target,
            CommandExecutor.Callback callback
    ) {
        String packageName = packageNameFor(target);
        String appName = appNameFor(target);
        if (packageName == null || appName == null) {
            callback.onComplete(false, context.getString(R.string.device_action_unsupported));
            return;
        }

        Intent launchIntent = packageManager.getLaunchIntentForPackage(packageName);
        if (launchIntent == null
                || launchIntent.getComponent() == null
                || !packageName.equals(launchIntent.getComponent().getPackageName())) {
            callback.onComplete(
                    false,
                    context.getString(R.string.device_app_unavailable, appName)
            );
            return;
        }

        try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(launchIntent);
            callback.onComplete(
                    true,
                    context.getString(R.string.device_app_started, appName)
            );
        } catch (ActivityNotFoundException | SecurityException error) {
            Log.w(TAG, "Allowlisted app could not be launched: " + packageName, error);
            callback.onComplete(
                    false,
                    context.getString(R.string.device_app_unavailable, appName)
            );
        }
    }

    private void setFlashlight(boolean enabled, CommandExecutor.Callback callback) {
        if (cameraManager == null
                || !packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            callback.onComplete(
                    false,
                    context.getString(R.string.device_flashlight_unavailable)
            );
            return;
        }

        try {
            String cameraId = findFlashCameraId();
            if (cameraId == null) {
                callback.onComplete(
                        false,
                        context.getString(R.string.device_flashlight_unavailable)
                );
                return;
            }
            if (pendingTorch != null) {
                callback.onComplete(
                        false,
                        context.getString(R.string.device_action_in_progress)
                );
                return;
            }

            Boolean currentState = torchStates.get(cameraId);
            if (currentState != null && currentState == enabled) {
                callback.onComplete(
                        true,
                        context.getString(enabled
                                ? R.string.device_flashlight_already_on
                                : R.string.device_flashlight_already_off)
                );
                return;
            }

            PendingTorch pending = new PendingTorch(cameraId, enabled, callback);
            pending.timeout = () -> {
                if (pendingTorch != pending) {
                    return;
                }
                Boolean verifiedState = torchStates.get(cameraId);
                if (verifiedState != null && verifiedState == enabled) {
                    String message = context.getString(enabled
                            ? R.string.device_flashlight_on
                            : R.string.device_flashlight_off);
                    finishTorch(pending, true, message);
                } else {
                    finishTorch(
                            pending,
                            false,
                            context.getString(R.string.device_flashlight_verify_failed)
                    );
                }
            };
            pendingTorch = pending;
            cameraManager.setTorchMode(cameraId, enabled);
            mainHandler.postDelayed(pending.timeout, TORCH_VERIFY_TIMEOUT_MILLIS);
        } catch (CameraAccessException | IllegalArgumentException | SecurityException error) {
            Log.w(TAG, "Flashlight request failed.", error);
            PendingTorch pending = pendingTorch;
            String message = context.getString(R.string.device_flashlight_verify_failed);
            if (pending != null && pending.callback == callback) {
                finishTorch(pending, false, message);
            } else {
                callback.onComplete(false, message);
            }
        }
    }

    @Nullable
    private String findFlashCameraId() throws CameraAccessException {
        for (String cameraId : cameraManager.getCameraIdList()) {
            CameraCharacteristics characteristics =
                    cameraManager.getCameraCharacteristics(cameraId);
            Boolean flashAvailable =
                    characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            if (Boolean.TRUE.equals(flashAvailable)) {
                return cameraId;
            }
        }
        return null;
    }

    private void finishTorch(
            @NonNull PendingTorch pending,
            boolean success,
            @NonNull String message
    ) {
        if (pendingTorch != pending) {
            return;
        }
        pendingTorch = null;
        if (pending.timeout != null) {
            mainHandler.removeCallbacks(pending.timeout);
        }
        pending.callback.onComplete(success, message);
    }

    private void readBattery(CommandExecutor.Callback callback) {
        if (batteryManager == null) {
            callback.onComplete(
                    false,
                    context.getString(R.string.device_battery_unavailable)
            );
            return;
        }
        int level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if (level < 0 || level > 100) {
            callback.onComplete(
                    false,
                    context.getString(R.string.device_battery_unavailable)
            );
            return;
        }
        callback.onComplete(true, context.getString(R.string.device_battery_level, level));
    }

    private void adjustMediaVolume(int adjustment, CommandExecutor.Callback callback) {
        if (audioManager == null || (adjustment != -1 && adjustment != 1)) {
            callback.onComplete(false, context.getString(R.string.device_volume_failed));
            return;
        }

        try {
            int stream = AudioManager.STREAM_MUSIC;
            int current = audioManager.getStreamVolume(stream);
            int maximum = audioManager.getStreamMaxVolume(stream);
            int minimum = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? audioManager.getStreamMinVolume(stream)
                    : 0;
            int requested = Math.max(minimum, Math.min(maximum, current + adjustment));

            if (requested == current) {
                int messageResource = adjustment > 0
                        ? R.string.device_volume_already_max
                        : R.string.device_volume_already_min;
                callback.onComplete(
                        true,
                        context.getString(messageResource, current, maximum)
                );
                return;
            }

            audioManager.setStreamVolume(stream, requested, 0);
            int verified = audioManager.getStreamVolume(stream);
            if (verified != requested) {
                callback.onComplete(
                        false,
                        context.getString(R.string.device_volume_failed)
                );
                return;
            }
            callback.onComplete(
                    true,
                    context.getString(R.string.device_volume_level, verified, maximum)
            );
        } catch (IllegalArgumentException | SecurityException error) {
            Log.w(TAG, "Media volume adjustment failed.", error);
            callback.onComplete(false, context.getString(R.string.device_volume_failed));
        }
    }

    private void openSettings(
            AssistantCommand.Target target,
            CommandExecutor.Callback callback
    ) {
        String action = settingsActionFor(target);
        String label = settingsLabelFor(target);
        if (action == null || label == null) {
            callback.onComplete(false, context.getString(R.string.device_action_unsupported));
            return;
        }

        try {
            Intent intent = new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            callback.onComplete(
                    true,
                    context.getString(R.string.device_settings_opened, label)
            );
        } catch (ActivityNotFoundException | SecurityException error) {
            Log.w(TAG, "Allowlisted settings screen is unavailable: " + action, error);
            callback.onComplete(
                    false,
                    context.getString(R.string.device_settings_unavailable, label)
            );
        }
    }

    @Nullable
    private static String packageNameFor(AssistantCommand.Target target) {
        switch (target) {
            case YOUTUBE:
                return "com.google.android.youtube";
            case CHROME:
                return "com.android.chrome";
            case MAPS:
                return "com.google.android.apps.maps";
            default:
                return null;
        }
    }

    @Nullable
    private String appNameFor(AssistantCommand.Target target) {
        switch (target) {
            case YOUTUBE:
                return context.getString(R.string.device_app_youtube);
            case CHROME:
                return context.getString(R.string.device_app_chrome);
            case MAPS:
                return context.getString(R.string.device_app_maps);
            default:
                return null;
        }
    }

    @Nullable
    private static String settingsActionFor(AssistantCommand.Target target) {
        switch (target) {
            case WIFI_SETTINGS:
                return Settings.ACTION_WIFI_SETTINGS;
            case SOUND_SETTINGS:
                return Settings.ACTION_SOUND_SETTINGS;
            case DISPLAY_SETTINGS:
                return Settings.ACTION_DISPLAY_SETTINGS;
            case GENERAL_SETTINGS:
                return Settings.ACTION_SETTINGS;
            default:
                return null;
        }
    }

    @Nullable
    private String settingsLabelFor(AssistantCommand.Target target) {
        switch (target) {
            case WIFI_SETTINGS:
                return context.getString(R.string.device_settings_wifi);
            case SOUND_SETTINGS:
                return context.getString(R.string.device_settings_sound);
            case DISPLAY_SETTINGS:
                return context.getString(R.string.device_settings_display);
            case GENERAL_SETTINGS:
                return context.getString(R.string.device_settings_general);
            default:
                return null;
        }
    }

    private static final class PendingTorch {
        private final String cameraId;
        private final boolean enabled;
        private final CommandExecutor.Callback callback;
        @Nullable
        private Runnable timeout;

        private PendingTorch(
                @NonNull String cameraId,
                boolean enabled,
                @NonNull CommandExecutor.Callback callback
        ) {
            this.cameraId = cameraId;
            this.enabled = enabled;
            this.callback = callback;
        }
    }
}
