package com.jarvis;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public class AlarmModule {

    private final Jarvis app;
    private final List<Alarm> alarms = new ArrayList<>();
    private Timeline poller;
    private final Preferences prefs;

    record Alarm(LocalTime time, String label, boolean[] fired) {
        Alarm(LocalTime t, String l) { this(t, l, new boolean[]{false}); }
        @Override public String toString() { return time.format(DateTimeFormatter.ofPattern("hh:mm a")) + (label.isBlank() ? "" : " – " + label); }
    }

    public AlarmModule(Jarvis app) {
        this.app   = app;
        this.prefs = app.getPrefs();
        loadAlarms();
    }

    // ── Persistence ───────────────────────────────────────────────────────────

    private void loadAlarms() {
        int n = prefs.getInt("alarm.count", 0);
        for (int i = 0; i < n; i++) {
            String raw = prefs.get("alarm." + i, null);
            if (raw == null) continue;
            String[] p = raw.split("\\|", 2);
            try {
                LocalTime t = LocalTime.parse(p[0]);
                String lbl  = p.length > 1 ? p[1] : "";
                alarms.add(new Alarm(t, lbl));
            } catch (DateTimeParseException ignored) {}
        }
    }

    private void saveAlarms() {
        prefs.putInt("alarm.count", alarms.size());
        for (int i = 0; i < alarms.size(); i++) {
            prefs.put("alarm." + i, alarms.get(i).time() + "|" + alarms.get(i).label());
        }
    }

    // ── Polling ───────────────────────────────────────────────────────────────

    public void startPolling() {
        poller = new Timeline(new KeyFrame(Duration.seconds(15), e -> checkAlarms()));
        poller.setCycleCount(Timeline.INDEFINITE);
        poller.play();
    }

    private void checkAlarms() {
        LocalTime now = LocalTime.now().withSecond(0).withNano(0);
        for (Alarm a : alarms) {
            if (!a.fired()[0] && a.time().withSecond(0).withNano(0).equals(now)) {
                a.fired()[0] = true;
                Platform.runLater(() -> {
                    app.respond("[ALARM] ALARM: " + a);
                    app.getSpeech().speak("Alarm! " + (a.label().isBlank() ? "Your alarm is going off." : a.label()));
                    app.showToast("[ALARM] " + a.toString(), Jarvis.WARNING);
                });
            }
        }
        // Reset fired flag after the minute passes
        alarms.forEach(a -> {
            if (a.fired()[0] && !a.time().withSecond(0).withNano(0).equals(now))
                a.fired()[0] = false;
        });
    }

    // ── Command Handling ──────────────────────────────────────────────────────

    public void handleCommand(String cmd, String raw) {
        if (cmd.contains("cancel") || cmd.contains("delete") || cmd.contains("remove")) {
            cancelAlarm(cmd);
        } else if (cmd.contains("show") || cmd.equals("alarms")) {
            showAlarms();
        } else {
            setAlarm(cmd);
        }
    }

    private void setAlarm(String cmd) {
        // "set alarm for 7:30 AM" / "set alarm in 2 hours" / "alarm at 9 PM"
        LocalTime target = parseTime(cmd);
        if (target == null) {
            app.respond("I couldn't understand that time. Try 'set alarm for 7:30 AM' or 'set alarm in 2 hours'.");
            return;
        }

        String label = extractLabel(cmd);
        Alarm alarm  = new Alarm(target, label);
        alarms.add(alarm);
        saveAlarms();
        String msg = "Alarm set for " + alarm + ".";
        app.respond("[OK] " + msg);
        app.getSpeech().speak(msg);
        app.switchPanel("alarms");
    }

    private void cancelAlarm(String cmd) {
        LocalTime target = parseTime(cmd);
        if (target != null) {
            boolean removed = alarms.removeIf(a -> a.time().getHour() == target.getHour() && a.time().getMinute() == target.getMinute());
            if (removed) { saveAlarms(); app.respond("[OK] Alarm cancelled."); app.getSpeech().speak("Alarm cancelled."); }
            else          { app.respond("I couldn't find an alarm at that time."); }
        } else if (!alarms.isEmpty()) {
            alarms.clear();
            saveAlarms();
            app.respond("[OK] All alarms cleared.");
            app.getSpeech().speak("All alarms cleared.");
        } else {
            app.respond("No alarms to cancel.");
        }
        app.switchPanel("alarms");
    }

    private void showAlarms() {
        if (alarms.isEmpty()) { app.respond("No alarms set."); return; }
        app.respond("You have " + alarms.size() + " alarm(s):");
        alarms.forEach(a -> app.respond("  • " + a));
        app.switchPanel("alarms");
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[ALARM] Alarms"));
        if (alarms.isEmpty()) {
            panel.getChildren().add(emptyLabel("No alarms set"));
        } else {
            for (int i = 0; i < alarms.size(); i++) {
                Alarm a  = alarms.get(i);
                int   idx = i;
                HBox row = new HBox(8);
                row.setStyle("-fx-background-color:" + Jarvis.BG_CARD + "; -fx-background-radius:6; -fx-padding:8 10;");
                Label lbl = new Label(a.toString());
                lbl.setStyle("-fx-text-fill:" + Jarvis.TEXT_PRI + "; -fx-font-size:12;");
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                Button del = smallBtn("✕", Jarvis.DANGER);
                del.setOnAction(e -> { alarms.remove(idx); saveAlarms(); app.switchPanel("alarms"); });
                row.getChildren().addAll(lbl, sp, del);
                panel.getChildren().add(row);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    public int count() { return alarms.size(); }

    private LocalTime parseTime(String cmd) {
        // "in X hours" / "in X minutes"
        var inMatch = cmd.replaceAll(".*\\bin\\s+(\\d+)\\s+hour.*", "$1");
        if (!inMatch.equals(cmd)) {
            try { return LocalTime.now().plusHours(Integer.parseInt(inMatch.trim())); } catch (Exception ignored) {}
        }
        var inMin = cmd.replaceAll(".*\\bin\\s+(\\d+)\\s+min.*", "$1");
        if (!inMin.equals(cmd)) {
            try { return LocalTime.now().plusMinutes(Integer.parseInt(inMin.trim())); } catch (Exception ignored) {}
        }

        // "7:30 AM" / "9 PM" / "07:30"
        String[] patterns = {"h:mm a", "h:mma", "hh:mm a", "h a", "ha", "H:mm", "HH:mm"};
        for (String pat : patterns) {
            try {
                // Extract token that looks like a time
                String cleaned = cmd.replaceAll(".*(\\d{1,2}:\\d{2}\\s*[aApP][mM]).*", "$1")
                                    .replaceAll(".*(\\d{1,2}\\s*[aApP][mM]).*",        "$1")
                                    .replaceAll(".*(\\d{1,2}:\\d{2}).*",               "$1").trim();
                return LocalTime.parse(cleaned.toUpperCase(),
                    java.time.format.DateTimeFormatter.ofPattern(pat).withLocale(java.util.Locale.US));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private String extractLabel(String cmd) {
        // Anything after "named" or "called" or "for"
        var m = cmd.replaceAll(".*(?:named|called|labelled?)\\s+(.+)", "$1");
        return m.equals(cmd) ? "" : m.trim();
    }

    private Label emptyLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:12; -fx-padding:6 0;");
        return l;
    }

    private Button smallBtn(String text, String color) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color:transparent; -fx-text-fill:" + color + "; -fx-font-size:12; -fx-cursor:hand; -fx-padding:2 6;");
        return b;
    }
}
