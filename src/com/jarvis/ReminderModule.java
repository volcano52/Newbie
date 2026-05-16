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

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public class ReminderModule {

    private final Jarvis  app;
    private final Preferences prefs;
    private final List<Reminder> reminders = new ArrayList<>();
    private Timeline poller;

    record Reminder(String task, LocalDateTime when, boolean[] fired) {
        Reminder(String task, LocalDateTime when) { this(task, when, new boolean[]{false}); }
        @Override public String toString() {
            return task + "  @  " + when.format(DateTimeFormatter.ofPattern("EEE hh:mm a"));
        }
    }

    public ReminderModule(Jarvis app) {
        this.app   = app;
        this.prefs = app.getPrefs();
        loadReminders();
    }

    // ── Persistence ───────────────────────────────────────────────────────────

    private void loadReminders() {
        int n = prefs.getInt("rem.count", 0);
        for (int i = 0; i < n; i++) {
            String raw = prefs.get("rem." + i, null);
            if (raw == null) continue;
            String[] p = raw.split("\\|", 2);
            if (p.length < 2) continue;
            try {
                reminders.add(new Reminder(p[0], LocalDateTime.parse(p[1])));
            } catch (Exception ignored) {}
        }
    }

    private void saveReminders() {
        prefs.putInt("rem.count", reminders.size());
        for (int i = 0; i < reminders.size(); i++) {
            Reminder r = reminders.get(i);
            prefs.put("rem." + i, r.task() + "|" + r.when().toString());
        }
    }

    // ── Polling ───────────────────────────────────────────────────────────────

    public void startPolling() {
        poller = new Timeline(new KeyFrame(Duration.seconds(20), e -> checkReminders()));
        poller.setCycleCount(Timeline.INDEFINITE);
        poller.play();
    }

    private void checkReminders() {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        for (Reminder r : reminders) {
            LocalDateTime when = r.when().withSecond(0).withNano(0);
            if (!r.fired()[0] && (when.equals(now) || when.isBefore(now))) {
                r.fired()[0] = true;
                Platform.runLater(() -> {
                    app.respond("[REMINDER] REMINDER: " + r.task());
                    app.getSpeech().speak("Reminder: " + r.task());
                    app.showToast("[REMINDER] " + r.task(), Jarvis.SUCCESS);
                });
            }
        }
        // Clean fired reminders older than 1 hour
        reminders.removeIf(r -> r.fired()[0] && r.when().isBefore(LocalDateTime.now().minusHours(1)));
        saveReminders();
    }

    // ── Command Handling ──────────────────────────────────────────────────────

    public void handleCommand(String cmd, String raw) {
        if (cmd.contains("show") || cmd.equals("reminders")) {
            showReminders();
        } else if (cmd.contains("clear all") || cmd.contains("delete all")) {
            reminders.clear();
            saveReminders();
            app.respond("[OK] All reminders cleared.");
            app.getSpeech().speak("All reminders cleared.");
            app.switchPanel("reminders");
        } else {
            addReminder(cmd, raw);
        }
    }

    private void addReminder(String cmd, String raw) {
        // "remind me to [task] at [time]" / "reminder: [task] at [time]"
        String task = extractTask(cmd);
        LocalDateTime when = parseWhen(cmd);

        if (task.isBlank()) { app.respond("What should I remind you about?"); return; }
        if (when == null)   { when = LocalDateTime.now().plusHours(1); }

        Reminder r = new Reminder(task, when);
        reminders.add(r);
        saveReminders();
        String msg = "Reminder set: [" + task + "] at " + when.format(DateTimeFormatter.ofPattern("hh:mm a"));
        app.respond("[OK] " + msg);
        app.getSpeech().speak("Reminder set for " + task);
        app.switchPanel("reminders");
    }

    private void showReminders() {
        if (reminders.isEmpty()) { app.respond("No reminders pending."); return; }
        app.respond("You have " + reminders.size() + " reminder(s):");
        reminders.forEach(r -> app.respond("  • " + r));
        app.switchPanel("reminders");
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[REMINDER] Reminders"));
        if (reminders.isEmpty()) {
            panel.getChildren().add(mutedLabel("No reminders pending"));
        } else {
            for (int i = 0; i < reminders.size(); i++) {
                Reminder r = reminders.get(i);
                int idx    = i;
                HBox row = new HBox(8);
                row.setStyle("-fx-background-color:" + Jarvis.BG_CARD + "; -fx-background-radius:6; -fx-padding:8 10;");
                VBox info = new VBox(2);
                Label tsk = new Label(r.task()); tsk.setStyle("-fx-text-fill:" + Jarvis.TEXT_PRI + "; -fx-font-size:12;");
                Label tm  = new Label(r.when().format(DateTimeFormatter.ofPattern("EEE d MMM  hh:mm a")));
                tm.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:11;");
                info.getChildren().addAll(tsk, tm);
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                Button del = smallBtn("✕", Jarvis.DANGER);
                del.setOnAction(e -> { reminders.remove(idx); saveReminders(); app.switchPanel("reminders"); });
                row.getChildren().addAll(info, sp, del);
                panel.getChildren().add(row);
            }
        }
    }

    public int count() { return reminders.size(); }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String extractTask(String cmd) {
        // "remind me to X at ..." → extract X
        String t = cmd.replaceAll(".*remind(?:er)?\\s*(?:me)?\\s*(?:to|about|:)?\\s*(.+?)(?:\\s+at\\s+.+)?$", "$1").trim();
        // Strip trailing time phrase
        t = t.replaceAll("\\s+(?:at|in|by)\\s+.*$", "").trim();
        return t.equals(cmd) ? "" : t;
    }

    private LocalDateTime parseWhen(String cmd) {
        // "in X minutes/hours"
        var inMin = cmd.replaceAll(".*\\bin\\s+(\\d+)\\s+min.*", "$1");
        if (!inMin.equals(cmd)) {
            try { return LocalDateTime.now().plusMinutes(Long.parseLong(inMin.trim())); } catch (Exception ignored) {}
        }
        var inHr = cmd.replaceAll(".*\\bin\\s+(\\d+)\\s+hour.*", "$1");
        if (!inHr.equals(cmd)) {
            try { return LocalDateTime.now().plusHours(Long.parseLong(inHr.trim())); } catch (Exception ignored) {}
        }

        // "at HH:MM" / "at 9 PM"
        String[] patterns = {"h:mm a", "hh:mm a", "h a", "H:mm", "HH:mm"};
        for (String pat : patterns) {
            try {
                String tok = cmd.replaceAll(".*\\bat\\s+(\\d{1,2}(?::\\d{2})?\\s*(?:[aApP][mM])?).*", "$1").trim();
                LocalTime lt = LocalTime.parse(tok.toUpperCase(),
                    DateTimeFormatter.ofPattern(pat).withLocale(java.util.Locale.US));
                LocalDateTime ldt = LocalDateTime.now().withHour(lt.getHour()).withMinute(lt.getMinute()).withSecond(0);
                if (ldt.isBefore(LocalDateTime.now())) ldt = ldt.plusDays(1);
                return ldt;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private Label mutedLabel(String text) {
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
