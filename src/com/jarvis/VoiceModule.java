package com.jarvis;

import javafx.application.Platform;

/**
 * VoiceModule – voice input via microphone.
 *
 * A full implementation would use CMU Sphinx or the Google Speech API.
 * This stub shows the UI feedback and a placeholder for wiring in your
 * preferred STT library.
 */
public class VoiceModule {

    private final Jarvis  app;
    private boolean listening = false;

    public VoiceModule(Jarvis app) {
        this.app = app;
    }

    /** Toggle microphone on/off (called by F2 shortcut and mic button). */
    public void toggleListening() {
        if (listening) stopListening();
        else           startListening();
    }

    private void startListening() {
        listening = true;
        app.updateMicLabel(true);
        app.respond("[MIC] Listening... (voice input stub – wire in your STT library)");
        app.getSpeech().speak("I'm listening.");

        // ── Wire your STT library here ────────────────────────────────────────
        // Example with CMU Sphinx (pocketsphinx-java):
        //
        //   Configuration config = new Configuration();
        //   config.setAcousticModelPath("resource:/edu/cmu/sphinx/models/en-us/en-us");
        //   config.setDictionaryPath("resource:/edu/cmu/sphinx/models/en-us/cmudict-en-us.dict");
        //   config.setLanguageModelPath("resource:/edu/cmu/sphinx/models/en-us/en-us.lm.bin");
        //   LiveSpeechRecognizer recognizer = new LiveSpeechRecognizer(config);
        //   recognizer.startRecognition(true);
        //   String result = recognizer.getResult().getHypothesis();
        //   Platform.runLater(() -> app.handleCommand(result));
        // ─────────────────────────────────────────────────────────────────────
    }

    private void stopListening() {
        listening = false;
        app.updateMicLabel(false);
        app.respond("[MIC] Microphone off.");
    }

    public boolean isListening() { return listening; }
}
