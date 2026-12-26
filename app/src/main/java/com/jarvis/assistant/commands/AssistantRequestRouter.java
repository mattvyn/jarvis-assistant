package com.jarvis.assistant.commands;

import androidx.annotation.NonNull;

public final class AssistantRequestRouter {
    private AssistantRequestRouter() {
    }

    public static void dispatch(
            @NonNull String message,
            @NonNull DeviceCommandHandler deviceCommandHandler,
            @NonNull ChatMessageHandler chatMessageHandler
    ) {
        AssistantCommand command = CommandParser.parse(message);
        if (command != null) {
            deviceCommandHandler.onDeviceCommand(command);
            return;
        }
        chatMessageHandler.onChatMessage(message);
    }

    public interface DeviceCommandHandler {
        void onDeviceCommand(@NonNull AssistantCommand command);
    }

    public interface ChatMessageHandler {
        void onChatMessage(@NonNull String message);
    }
}
