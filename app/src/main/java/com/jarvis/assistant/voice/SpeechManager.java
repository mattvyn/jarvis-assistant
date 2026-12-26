package com.jarvis.assistant.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Locale;

public final class SpeechManager {
    private final Context context;
    private final Listener listener;
    private SpeechRecognizer speechRecognizer;
    private boolean listening;

    public SpeechManager(@NonNull Context context, @NonNull Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public boolean isRecognitionAvailable() {
        try {
            return SpeechRecognizer.isRecognitionAvailable(context);
        } catch (RuntimeException error) {
            return false;
        }
    }

    public boolean isListening() {
        return listening;
    }

    public boolean startListening() {
        if (!isRecognitionAvailable()) {
            return false;
        }

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context);
            speechRecognizer.setRecognitionListener(new SpeechListener());

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );
            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    Locale.getDefault().toLanguageTag()
            );
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            listening = true;
            speechRecognizer.startListening(intent);
            return true;
        } catch (RuntimeException error) {
            releaseRecognizer();
            return false;
        }
    }

    public void cancel() {
        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
            } catch (RuntimeException ignored) {
                // The recognition service may already have stopped.
            }
        }
        listening = false;
        releaseRecognizer();
    }

    public void destroy() {
        cancel();
    }

    private void releaseRecognizer() {
        if (speechRecognizer != null) {
            try {
                speechRecognizer.destroy();
            } catch (RuntimeException ignored) {
                // Destruction is best-effort when a vendor recognition service has failed.
            }
            speechRecognizer = null;
        }
        listening = false;
    }

    private final class SpeechListener implements RecognitionListener {
        @Override
        public void onReadyForSpeech(Bundle params) {
            listener.onListening();
        }

        @Override
        public void onBeginningOfSpeech() {
            listener.onListening();
        }

        @Override
        public void onRmsChanged(float rmsdB) {
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onError(int error) {
            releaseRecognizer();
            listener.onError(error);
        }

        @Override
        public void onResults(Bundle results) {
            ArrayList<String> matches = results == null
                    ? null
                    : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            releaseRecognizer();
            String transcript = matches == null || matches.isEmpty()
                    ? null
                    : matches.get(0);
            listener.onResult(transcript);
        }

        @Override
        public void onPartialResults(Bundle partialResults) {
        }

        @Override
        public void onEvent(int eventType, Bundle params) {
        }
    }

    public interface Listener {
        void onListening();

        void onResult(@Nullable String transcript);

        void onError(int errorCode);
    }
}
