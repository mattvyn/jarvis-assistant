package com.jarvis.assistant.ai;

import org.junit.Test;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChatErrorMapperTest {
    @Test
    public void mapsQuotaErrorsToRetryGuidance() {
        IllegalStateException error =
                new IllegalStateException("RESOURCE_EXHAUSTED: quota exceeded");
        String message = ChatErrorMapper.toUserMessage(error);

        assertTrue(message.contains("free-tier request limit"));
        assertTrue(ChatErrorMapper.isQuotaError(error));
    }

    @Test
    public void mapsNetworkErrorsWithoutInventingAResponse() {
        IOException error = new IOException(
                "Request failed",
                new UnknownHostException("host unavailable")
        );
        String message = ChatErrorMapper.toUserMessage(error);

        assertTrue(message.contains("Check your internet connection"));
        assertFalse(ChatErrorMapper.isQuotaError(error));
    }

    @Test
    public void mapsGeminiRequestTimeoutToNetworkGuidance() {
        String message = ChatErrorMapper.toUserMessage(
                new TimeoutException("Gemini request timed out")
        );

        assertTrue(message.contains("Check your internet connection"));
        assertFalse(ChatErrorMapper.isQuotaError(
                new TimeoutException("Gemini request timed out")
        ));
    }

    @Test
    public void recognizesHttp429AsAQuotaError() {
        assertTrue(ChatErrorMapper.isQuotaError(
                new IllegalStateException("HTTP 429 Too Many Requests")
        ));
    }

    @Test
    public void doesNotTreatAppCheckErrorsAsQuotaErrors() {
        assertFalse(ChatErrorMapper.isQuotaError(
                new IllegalStateException("App Check token rejected")
        ));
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
