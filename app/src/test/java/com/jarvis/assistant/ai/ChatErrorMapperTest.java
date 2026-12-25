package com.jarvis.assistant.ai;

import org.junit.Test;

import java.io.IOException;
import java.net.UnknownHostException;

import static org.junit.Assert.assertTrue;

public class ChatErrorMapperTest {
    @Test
    public void mapsQuotaErrorsToRetryGuidance() {
        String message = ChatErrorMapper.toUserMessage(
                new IllegalStateException("RESOURCE_EXHAUSTED: quota exceeded")
        );

        assertTrue(message.contains("free-tier request limit"));
    }

    @Test
    public void mapsNetworkErrorsWithoutInventingAResponse() {
        String message = ChatErrorMapper.toUserMessage(
                new IOException("Request failed", new UnknownHostException("host unavailable"))
        );

        assertTrue(message.contains("Check your internet connection"));
    }

    @Test
    public void mapsAppCheckErrorsToSetupGuidance() {
        String message = ChatErrorMapper.toUserMessage(
                new IllegalStateException("App Check token rejected")
        );

        assertTrue(message.contains("App Check configuration"));
    }

    @Test
    public void mapsUnknownErrorsToGenericFailure() {
        String message = ChatErrorMapper.toUserMessage(new IllegalStateException("unexpected"));

        assertTrue(message.contains("couldn't get a response"));
    }
}
