package com.jarvis.assistant;

import android.app.Application;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

public final class DebugJarvisApplication extends Application {
    private static final String TAG = "JarvisAppCheck";

    @Override
    public void onCreate() {
        super.onCreate();

        Log.i(TAG, "Debug application started; initializing Firebase and App Check.");
        FirebaseApp firebaseApp = FirebaseApp.initializeApp(this);
        if (firebaseApp == null) {
            Log.e(TAG, "Firebase initialization failed: no Firebase options were found.");
            return;
        }

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
        );
        Log.i(TAG, "App Check debug provider installed.");
    }
}
