package com.jarvis;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * SpeechModule – smooth native TTS voice output.
 *
 * Uses the host OS's built-in high-quality TTS engine:
 *   • macOS  : `say -r <rate> -v <voice>` (e.g. Samantha, Alex, Karen)
 *   • Windows: PowerShell SpeakText with rate/volume control
 *   • Linux  : espeak-ng or spd-say (install: sudo apt install espeak-ng)
 *
 * No external Java libraries needed. Speech runs on a dedicated single-thread
 * executor so calls never block the UI and sentences never overlap.
 */
public class SpeechModule {
7
    // ── Voice Settings ─────────────────────────────────────────────────────────
    private double  rate    = 1.0;   // 0.5 (slow) → 2.0 (fast); 1.0 = normal
    private double  volume  = 1.0;   // 0.0 → 1.0
    private boolean muted   = false;
    private String  osVoice = detectBestVoice();

    // Single-thread executor ensures sentences play sequentially, never overlap
    private final ExecutorService ttsExecutor =
        Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "jarvis-tts");
            t.setDaemon(true);
            return t;
        });

    // Currently running speech process (so we can cancel it on mute/stop)
    private Future<?> currentTask;

    public SpeechModule() {}

    // ── Public API ─────────────────────────────────────────────────────────────

    /** Speak text asynchronously. Interrupts any currently playing speech. */
    public void speak(String text) {
        if (muted || text == null || text.isBlank()) return;

        // Cancel previous sentence so the new one starts immediately
        if (currentTask != null && !currentTask.isDone()) {
            currentTask.cancel(true);
        }

        currentTask = ttsExecutor.submit(() -> {
            try {
                String cleaned = sanitize(text);
                String os = System.getProperty("os.name", "").toLowerCase();

                if (os.contains("mac")) {
                    speakMac(cleaned);
                } else if (os.contains("win")) {
                    speakWindows(cleaned);
                } else {
                    speakLinux(cleaned);
                }
            } catch (InterruptedException ignored) {
                // Speech was cancelled – that's fine
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                System.err.println("[JARVIS TTS ERROR] " + e.getMessage());
            }
        });
    }

    /** Stop any currently playing speech immediately. */
    public void stopSpeaking() {
        if (currentTask != null) currentTask.cancel(true);
    }

    // ── OS-specific speak methods ──────────────────────────────────────────────

    /**
     * macOS: `say` command with voice and words-per-minute rate.
     * Default 180 wpm × rate multiplier. High-quality neural voices available.
     * Try voices: Samantha, Alex, Karen, Daniel, Moira, Tessa, Fiona, Ava
     */
    private void speakMac(String text) throws Exception {
        int wpm = (int) (180 * rate);
        ProcessBuilder pb = new ProcessBuilder(
            "say",
            "-v", osVoice,
            "-r", String.valueOf(wpm),
            text
        );
        pb.inheritIO();
        Process p = pb.start();
        p.waitFor();
    }

    /**
     * Windows: PowerShell with SpeechSynthesizer.
     * Rate: -10 (slowest) to 10 (fastest). Volume: 0–100.
     * Uses the default Windows voice (e.g. Microsoft Zira, David, Cortana).
     */
    private void speakWindows(String text) throws Exception {
        // Convert 0.5–2.0 range → -5 to 10 PowerShell rate
        int psRate   = (int) ((rate - 1.0) * 10);
        int psVolume = (int) (volume * 100);
        String escaped = text.replace("'", "''").replace("\"", "\\\"");

        String psCommand = String.format(
            "Add-Type -AssemblyName System.Speech; " +
            "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
            "$s.Rate = %d; $s.Volume = %d; $s.Speak('%s');",
            psRate, psVolume, escaped
        );

        ProcessBuilder pb = new ProcessBuilder(
            "powershell", "-NoProfile", "-Command", psCommand
        );
        pb.inheritIO();
        Process p = pb.start();
        p.waitFor();
    }

    /**
     * Linux: espeak-ng (preferred) or spd-say fallback.
     * Install: sudo apt install espeak-ng
     * espeak-ng voices: en, en-us, en-gb, en+f3 (female), en+m3 (male)
     */
    private void speakLinux(String text) throws Exception {
        // Words-per-minute: espeak default ~175
        int wpm = (int) (175 * rate);
        int vol = (int) (volume * 200); // espeak volume 0–200

        ProcessBuilder pb;
        if (commandExists("espeak-ng")) {
            pb = new ProcessBuilder(
                "espeak-ng",
                "-v", osVoice,
                "-s", String.valueOf(wpm),
                "-a", String.valueOf(vol),
                text
            );
        } else if (commandExists("espeak")) {
            pb = new ProcessBuilder(
                "espeak",
                "-v", osVoice,
                "-s", String.valueOf(wpm),
                text
            );
        } else {
            // Last resort: spd-say
            pb = new ProcessBuilder("spd-say", text);
        }

        pb.inheritIO();
        Process p = pb.start();
        p.waitFor();
    }

    // ── Voice Detection ────────────────────────────────────────────────────────

    /**
     * Picks the best available voice for the current OS.
     * You can override this in Settings.
     */
    private static String detectBestVoice() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("mac")) {
            // Priority list — first installed one wins
            String[] preferred = {"Samantha", "Ava", "Karen", "Daniel", "Alex"};
            for (String v : preferred) {
                try {
                    Process p = new ProcessBuilder("say", "-v", v, "").start();
                    if (p.waitFor() == 0) return v;
                } catch (Exception ignored) {}
            }
            return "Samantha"; // macOS always has this
        } else if (os.contains("win")) {
            return ""; // Windows uses system default
        } else {
            return "en+f3"; // espeak-ng female voice, sounds cleaner
        }
    }

    /** Quick check if a command-line program exists on PATH. */
    private boolean commandExists(String cmd) {
        try {
            Process p = new ProcessBuilder("which", cmd).start();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ── Text Sanitization ──────────────────────────────────────────────────────

    /** Clean up text before handing to TTS: remove brackets, trim codes, etc. */
    private String sanitize(String text) {
        return text
            .replaceAll("\\[\\w+\\]", "")          // Remove [OK], [ALARM], etc.
            .replaceAll("[•→←↑↓]", "")             // Remove symbols
            .replaceAll("\\s{2,}", " ")             // Collapse extra spaces
            .replaceAll("[_*`#]", "")               // Remove markdown chars
            .trim();
    }

    // ── Getters / Setters ──────────────────────────────────────────────────────

    public double  getRate()              { return rate; }
    public void    setRate(double r)      { this.rate = Math.max(0.5, Math.min(2.0, r)); }

    public double  getVolume()            { return volume; }
    public void    setVolume(double v)    { this.volume = Math.max(0.0, Math.min(1.0, v)); }

    public boolean isMuted()              { return muted; }
    public void    setMuted(boolean m)    { this.muted = m; if (m) stopSpeaking(); }

    public String  getVoice()             { return osVoice; }
    public void    setVoice(String voice) { this.osVoice = voice; }

    /** Shutdown the TTS thread pool gracefully on app exit. */
    public void shutdown() {
        stopSpeaking();
        ttsExecutor.shutdownNow();
    }
}
