package com.jarvis.assistant.ai;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.jarvis.assistant.BuildConfig;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.RequestOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

public final class GeminiManager {
    private static final String TAG = "JarvisGemini";
    private static final String MODEL_NAME = "gemini-4-hydrogen";
    private static final String SYSTEM_INSTRUCTION =
            "You are JARVIS, a capable, composed, and courteous personal AI assistant. "
                    + "Be clear, practical, and concise, with a subtle, professional wit when appropriate. "
                    + "Be honest about uncertainty and limitations. Never claim to have performed an action "
                    + "or accessed information unless it was actually provided or verified. In this phase, "
                    + "you only have the user's current conversation; you have no persistent memory, "
                    + "device-control tools, email access, or live internet search.";
    private static final int MAX_CONTEXT_MESSAGES = 20;

    private static final GeminiManager INSTANCE = new GeminiManager();

    private final Object lock = new Object();
    private final ArrayList<Content> successfulConversation = new ArrayList<>();
    private final Executor mainExecutor;
    private final GenerativeModelFutures model;
    private boolean requestInProgress;

    private GeminiManager() {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        mainExecutor = mainHandler::post;

        Content systemInstruction = new Content.Builder()
                .addText(SYSTEM_INSTRUCTION)
                .build();
        GenerativeModel generativeModel = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(
                        MODEL_NAME,
                        null,
                        null,
                        null,
                        null,
                        systemInstruction,
                        new RequestOptions()
                );
        model = GenerativeModelFutures.from(generativeModel);
    }

    @NonNull
    public static GeminiManager getInstance() {
        return INSTANCE;
    }

    public void sendMessage(@NonNull String text, @NonNull Callback callback) {
        String messageText = text.trim();
        if (messageText.isEmpty()) {
            throw new IllegalArgumentException("Message must not be empty");
        }

        List<Content> history;
        synchronized (lock) {
            if (requestInProgress) {
                mainExecutor.execute(callback::onBusy);
                return;
            }
            requestInProgress = true;
            history = new ArrayList<>(successfulConversation);
        }

        Content userMessage = new Content.Builder()
                .setRole("user")
                .addText(messageText)
                .build();

        try {
            ChatFutures chat = model.startChat(history);
            ListenableFuture<GenerateContentResponse> responseFuture = chat.sendMessage(userMessage);
            Futures.addCallback(responseFuture, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse response) {
                    String responseText = response.getText();
                    if (responseText == null || responseText.trim().isEmpty()) {
                        finishRequest();
                        callback.onFailure(
                                "Gemini returned no text response. Please try again."
                        );
                        return;
                    }

                    synchronized (lock) {
                        successfulConversation.add(userMessage);
                        successfulConversation.add(new Content.Builder()
                                .setRole("model")
                                .addText(responseText)
                                .build());
                        while (successfulConversation.size() > MAX_CONTEXT_MESSAGES) {
                            successfulConversation.remove(0);
                        }
                        requestInProgress = false;
                    }
                    callback.onSuccess(responseText);
                }

                @Override
                public void onFailure(@NonNull Throwable error) {
                    finishRequest();
                    logFailure(error);
                    callback.onFailure(ChatErrorMapper.toUserMessage(error));
                }
            }, mainExecutor);
        } catch (RuntimeException error) {
            finishRequest();
            logFailure(error);
            callback.onFailure(ChatErrorMapper.toUserMessage(error));
        }
    }

    private static void logFailure(@NonNull Throwable error) {
        if (BuildConfig.DEBUG) {
            Log.e(TAG, "Firebase AI Logic request failed", error);
        }
    }

    private void finishRequest() {
        synchronized (lock) {
            requestInProgress = false;
        }
    }

    public interface Callback {
        void onSuccess(@NonNull String response);

        void onFailure(@NonNull String userMessage);

        void onBusy();
    }
}
