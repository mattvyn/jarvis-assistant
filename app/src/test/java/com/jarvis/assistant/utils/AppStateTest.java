package com.jarvis.assistant.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class AppStateTest {
    @Test
    public void singletonHasIdleStatus() {
        AppState state = AppState.getInstance();
        assertNotNull(state);
        assertEquals(AppState.AssistantStatus.IDLE, state.getAssistantStatus());
    }

    @Test
    public void statusAndMessageUpdateTogether() {
        AppState state = AppState.getInstance();
        state.setAssistantStatus(AppState.AssistantStatus.ERROR, "Test error");

        assertEquals(AppState.AssistantStatus.ERROR, state.getAssistantStatus());
        assertEquals("Test error", state.getStatusMessage());

        state.setAssistantStatus(AppState.AssistantStatus.IDLE, "System ready");
    }
}
