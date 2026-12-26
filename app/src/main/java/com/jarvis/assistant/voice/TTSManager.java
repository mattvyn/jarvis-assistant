package com.jarvis.assistant.voice;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.UUID;

public final class TTSManager {
    private static final String TAG = "JarvisTTS";

    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextToSpeech textToSpeech;
    private boolean initialized;
    private boolean initializationFailed;
    private boolean speaking;
    private String pendingText;
    private String activeUtteranceId;

    public TTSManager(@NonNull Context context, @NonNull Listener listener) {
        this.listener = listener;
        try {
            textToSpeech = new TextToSpeech(
                    context.getApplicationContext(),
                    status -> mainHandler.post(() -> onInitialized(status))
            );
        } catch (RuntimeException error) {
            initializationFailed = true;
            Log.w(TAG, "Text-to-speech engine could not be created.", error);
        }
    }

    public boolean isSpeaking() {
        return speaking || pendingText != null;
    }

    public boolean speak(@NonNull String text) {
        if (textToSpeech == null || initializationFailed) {
            return false;
        }
        pendingText = text;
        speaking = true;
        if (initialized) {
            speakPendingText();
        }
        return true;
    }

    public boolean stop() {
        pendingText = null;
        activeUtteranceId = null;
        boolean wasSpeaking = speaking;
        speaking = false;
        if (textToSpeech != null) {
            try {
                textToSpeech.stop();
            } catch (RuntimeException error) {
                Log.w(TAG, "Text-to-speech could not stop cleanly.", error);
                listener.onError();
                return false;
            }
        }
        if (wasSpeaking) {
            listener.onStopped();
        }
        return true;
    }

    public void shutdown() {
        stop();
        if (textToSpeech != null) {
            try {
                textToSpeech.shutdown();
            } catch (RuntimeException error) {
                Log.w(TAG, "Text-to-speech could not shut down cleanly.", error);
            }
            textToSpeech = null;
        }
        initialized = false;
        initializationFailed = true;
    }

    private void onInitialized(int status) {
        if (status != TextToSpeech.SUCCESS || textToSpeech == null) {
            failInitialization();
            return;
        }

        int languageStatus;
        try {
            languageStatus = textToSpeech.setLanguage(Locale.getDefault());
        } catch (RuntimeException error) {
            Log.w(TAG, "Text-to-speech language selection failed.", error);
            failInitialization();
            return;
        }
        if (languageStatus == TextToSpeech.LANG_MISSING_DATA
                || languageStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
            failInitialization();
            return;
        }

        try {
            textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                    mainHandler.post(() -> {
                        if (isActiveUtterance(utteranceId)) {
                            listener.onStarted();
                        }
                    });
                }

                @Override
                public void onDone(String utteranceId) {
                    mainHandler.post(() -> {
                        if (isActiveUtterance(utteranceId)) {
                            activeUtteranceId = null;
                            speaking = false;
                            listener.onFinished();
                        }
                    });
                }

                @Override
                public void onError(String utteranceId) {
                    mainHandler.post(() -> {
                        if (isActiveUtterance(utteranceId)) {
                            activeUtteranceId = null;
                            speaking = false;
                            listener.onError();
                        }
                    });
                }

                @Override
                public void onStop(String utteranceId, boolean interrupted) {
                    mainHandler.post(() -> {
                        if (isActiveUtterance(utteranceId)) {
                            activeUtteranceId = null;
                            speaking = false;
                            listener.onStopped();
                        }
                    });
                }
            });
        } catch (RuntimeException error) {
            Log.w(TAG, "Text-to-speech progress listener could not be installed.", error);
            failInitialization();
            return;
        }
        initialized = true;
        speakPendingText();
    }

    private boolean isActiveUtterance(@Nullable String utteranceId) {
        return utteranceId != null && utteranceId.equals(activeUtteranceId);
    }

    private void speakPendingText() {
        if (!initialized || textToSpeech == null || pendingText == null) {
            return;
        }
        String text = pendingText;
        pendingText = null;
        activeUtteranceId = UUID.randomUUID().toString();
        try {
            int result = textToSpeech.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    activeUtteranceId
            );
            if (result != TextToSpeech.ERROR) {
                return;
            }
        } catch (RuntimeException error) {
            Log.w(TAG, "Text-to-speech could not start the response.", error);
        }
        if (activeUtteranceId != null) {
            activeUtteranceId = null;
            speaking = false;
            listener.onError();
        }
    }

    private void failInitialization() {
        boolean speechWasRequested = speaking || pendingText != null;
        initializationFailed = true;
        initialized = false;
        speaking = false;
        pendingText = null;
        Log.w(TAG, "Text-to-speech initialization or language selection failed.");
        if (speechWasRequested) {
            listener.onError();
        }
    }

    public interface Listener {
        void onStarted();

        void onFinished();

        void onStopped();

        void onError();
    }
}
