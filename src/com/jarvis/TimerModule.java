package com.jarvis;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Map;

public class TimerModule {

    private final Jarvis app;

    // Named countdown timers
    private final Map<String, Timer> timers     = new LinkedHashMap<>();
    // Stopwatch
    private long   stopwatchStart  = 0;
    private boolean stopwatchRunning = false;
    private Timeline stopwatchLine;

    record Timer(String name, long endMs, Timeline tl, Label display) {}

    public TimerModule(Jarvis app) { this.app = app; }

    // ── Command Handling ──────────────────────────────────────────────────────

    public void handleCommand(String cmd, String raw) {
        if (cmd.contains("stopwatch")) {
            if (cmd.contains("start")) startStopwatch();
            else                       stopStopwatch();
        } else if (cmd.contains("stop") || cmd.contains("cancel")) {
            stopTimer(cmd);
        } else {
            startTimer(cmd);
        }
    }

    // ── Timer Logic ───────────────────────────────────────────────────────────

    private void startTimer(String cmd) {
        long ms = parseDurationMs(cmd);
        if (ms <= 0) { app.respond("I couldn't understand that duration. Try 'start timer 25 minutes'."); return; }

        String name = extractName(cmd);
        if (name.isBlank()) name = "Timer " + (timers.size() + 1);

        Label display = new Label(formatMs(ms));
        display.setStyle("-fx-text-fill:" + Jarvis.ACCENT2 + "; -fx-font-size:13; -fx-font-family:'Courier New';");

        long[] remaining = {ms};
        String finalName = name;
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(500), e -> {
            remaining[0] -= 500;
            Platform.runLater(() -> display.setText(formatMs(Math.max(0, remaining[0]))));
            if (remaining[0] <= 0) {
                Platform.runLater(() -> {
                    app.respond("[TIMER] Timer '" + finalName + "' finished!");
                    app.getSpeech().speak(finalName + " timer done.");
                    app.showToast("[TIMER] " + finalName + " done!", Jarvis.ACCENT);
                    timers.remove(finalName);
                    app.switchPanel("timers");
                });
            }
        }));
        tl.setCycleCount(Timeline.INDEFINITE);
        tl.play();

        timers.put(name, new Timer(name, System.currentTimeMillis() + ms, tl, display));

        String msg = "Timer '" + name + "' started for " + formatMs(ms) + ".";
        app.respond("[OK] " + msg);
        app.getSpeech().speak(name + " timer started.");
        app.switchPanel("timers");
    }

    private void stopTimer(String cmd) {
        String name = extractName(cmd);
        if (!name.isBlank() && timers.containsKey(name)) {
            timers.get(name).tl().stop();
            timers.remove(name);
            app.respond("[OK] Timer '" + name + "' stopped.");
        } else if (!timers.isEmpty()) {
            // Stop most recently added
            String last = timers.keySet().stream().reduce((a, b) -> b).orElse("");
            timers.get(last).tl().stop();
            timers.remove(last);
            app.respond("[OK] Timer '" + last + "' stopped.");
        } else {
            app.respond("No running timers found.");
        }
        app.switchPanel("timers");
    }

    // ── Stopwatch ─────────────────────────────────────────────────────────────

    private void startStopwatch() {
        if (stopwatchRunning) { app.respond("Stopwatch is already running."); return; }
        stopwatchStart   = System.currentTimeMillis();
        stopwatchRunning = true;
        app.respond("[OK] Stopwatch started.");
        app.getSpeech().speak("Stopwatch started.");
        app.switchPanel("timers");
    }

    private void stopStopwatch() {
        if (!stopwatchRunning) { app.respond("Stopwatch is not running."); return; }
        long elapsed = System.currentTimeMillis() - stopwatchStart;
        stopwatchRunning = false;
        String t = formatMs(elapsed);
        app.respond("[TIMER] Stopwatch stopped at " + t + ".");
        app.getSpeech().speak("Stopwatch stopped at " + t);
        app.switchPanel("timers");
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[TIMER] Timers"));

        if (stopwatchRunning) {
            panel.getChildren().add(Jarvis.summaryCard("[WATCH] Stopwatch", "Running...", Jarvis.SUCCESS));
        }

        if (timers.isEmpty() && !stopwatchRunning) {
            Label l = new Label("No active timers");
            l.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:12; -fx-padding:6 0;");
            panel.getChildren().add(l);
        }

        for (var entry : timers.entrySet()) {
            Timer t  = entry.getValue();
            HBox row = new HBox(8);
            row.setStyle("-fx-background-color:" + Jarvis.BG_CARD + "; -fx-background-radius:6; -fx-padding:8 10;");
            VBox info = new VBox(2);
            Label name = new Label(t.name()); name.setStyle("-fx-text-fill:" + Jarvis.TEXT_PRI + "; -fx-font-size:12;");
            info.getChildren().addAll(name, t.display());
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Button stop = smallBtn("■ Stop", Jarvis.DANGER);
            stop.setOnAction(e -> { t.tl().stop(); timers.remove(t.name()); app.switchPanel("timers"); });
            row.getChildren().addAll(info, sp, stop);
            panel.getChildren().add(row);
        }
    }

    public int countRunning() { return timers.size() + (stopwatchRunning ? 1 : 0); }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private long parseDurationMs(String cmd) {
        long total = 0;
        var hrs  = cmd.replaceAll(".*?(\\d+)\\s*hour.*",   "$1");
        var mins = cmd.replaceAll(".*?(\\d+)\\s*min.*",    "$1");
        var secs = cmd.replaceAll(".*?(\\d+)\\s*sec.*",    "$1");
        if (!hrs.equals(cmd))  try { total += Long.parseLong(hrs.trim())  * 3600_000L; } catch (Exception ignored) {}
        if (!mins.equals(cmd)) try { total += Long.parseLong(mins.trim()) *   60_000L; } catch (Exception ignored) {}
        if (!secs.equals(cmd)) try { total += Long.parseLong(secs.trim()) *    1_000L; } catch (Exception ignored) {}
        // plain number → assume minutes
        if (total == 0) {
            var plain = cmd.replaceAll(".*?\\btimer\\b\\s+(\\d+).*", "$1");
            if (!plain.equals(cmd)) try { total = Long.parseLong(plain.trim()) * 60_000L; } catch (Exception ignored) {}
        }
        return total;
    }

    private String extractName(String cmd) {
        // "start [name] timer ..." 
        var m = cmd.replaceAll(".*?(?:start|set)\\s+(.+?)\\s+timer.*", "$1");
        if (!m.equals(cmd) && !m.matches("\\d+.*") && !m.isBlank()) return m.trim();
        m = cmd.replaceAll(".*?(?:stop|cancel)\\s+(.+?)\\s+timer.*", "$1");
        if (!m.equals(cmd) && !m.isBlank()) return m.trim();
        return "";
    }

    private String formatMs(long ms) {
        long secs  = ms / 1000;
        long h = secs / 3600, m = (secs % 3600) / 60, s = secs % 60;
        if (h > 0) return String.format("%02d:%02d:%02d", h, m, s);
        return String.format("%02d:%02d", m, s);
    }

    private Button smallBtn(String text, String color) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color:transparent; -fx-text-fill:" + color + "; -fx-font-size:11; -fx-cursor:hand; -fx-padding:2 6;");
        return b;
    }
}
