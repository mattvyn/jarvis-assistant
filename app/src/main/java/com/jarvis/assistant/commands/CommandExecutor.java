package com.jarvis.assistant.commands;

import android.content.Context;

import androidx.annotation.NonNull;

import com.jarvis.assistant.R;

public final class CommandExecutor {
    private final Context context;
    private final DeviceControlManager deviceControlManager;

    public CommandExecutor(
            @NonNull Context context,
            @NonNull DeviceControlManager deviceControlManager
    ) {
        this.context = context.getApplicationContext();
        this.deviceControlManager = deviceControlManager;
    }

    public void execute(
            @NonNull AssistantCommand command,
            @NonNull Callback callback
    ) {
        if (!command.isSupported()) {
            callback.onComplete(false, context.getString(R.string.device_action_unsupported));
            return;
        }
        deviceControlManager.execute(command, callback::onComplete);
    }

    public interface Callback {
        void onComplete(boolean success, @NonNull String message);
    }
}
