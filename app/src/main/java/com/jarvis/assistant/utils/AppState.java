package com.jarvis.assistant.utils;

public final class AppState {
    public enum AssistantStatus {
        IDLE,
        LISTENING,
        PROCESSING,
        SPEAKING,
        ERROR
    }

    private static final AppState INSTANCE = new AppState();

    private AssistantStatus assistantStatus = AssistantStatus.IDLE;
    private String statusMessage = "System ready";

    private AppState() {
    }

    public static AppState getInstance() {
        return INSTANCE;
    }

    public AssistantStatus getAssistantStatus() {
        return assistantStatus;
    }

    public void setAssistantStatus(AssistantStatus status, String message) {
        if (status == null) {
            throw new IllegalArgumentException("status cannot be null");
        }
        assistantStatus = status;
        statusMessage = message == null ? "" : message;
    }

    public String getStatusMessage() {
        return statusMessage;
    }
}
