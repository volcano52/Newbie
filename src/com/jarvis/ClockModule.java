package com.jarvis;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class ClockModule {

    private final Jarvis app;
    private boolean format24h = false;
    private Timeline clockTimeline;

    // Common city → zone-id mapping
    private static final Map<String, String> ZONES = Map.ofEntries(
        Map.entry("london",        "Europe/London"),
        Map.entry("paris",         "Europe/Paris"),
        Map.entry("berlin",        "Europe/Berlin"),
        Map.entry("tokyo",         "Asia/Tokyo"),
        Map.entry("beijing",       "Asia/Shanghai"),
        Map.entry("shanghai",      "Asia/Shanghai"),
        Map.entry("dubai",         "Asia/Dubai"),
        Map.entry("mumbai",        "Asia/Kolkata"),
        Map.entry("delhi",         "Asia/Kolkata"),
        Map.entry("sydney",        "Australia/Sydney"),
        Map.entry("melbourne",     "Australia/Melbourne"),
        Map.entry("auckland",      "Pacific/Auckland"),
        Map.entry("new york",      "America/New_York"),
        Map.entry("los angeles",   "America/Los_Angeles"),
        Map.entry("chicago",       "America/Chicago"),
        Map.entry("toronto",       "America/Toronto"),
        Map.entry("sao paulo",     "America/Sao_Paulo"),
        Map.entry("moscow",        "Europe/Moscow"),
        Map.entry("johannesburg",  "Africa/Johannesburg"),
        Map.entry("cairo",         "Africa/Cairo"),
        Map.entry("nairobi",       "Africa/Nairobi"),
        Map.entry("lagos",         "Africa/Lagos"),
        Map.entry("gaborone",      "Africa/Gaborone"),
        Map.entry("singapore",     "Asia/Singapore"),
        Map.entry("hong kong",     "Asia/Hong_Kong"),
        Map.entry("seoul",         "Asia/Seoul"),
        Map.entry("bangkok",       "Asia/Bangkok"),
        Map.entry("istanbul",      "Europe/Istanbul"),
        Map.entry("amsterdam",     "Europe/Amsterdam"),
        Map.entry("madrid",        "Europe/Madrid"),
        Map.entry("rome",          "Europe/Rome")
    );

    public ClockModule(Jarvis app) {
        this.app = app;
    }

    /** Start ticking the header clock labels. */
    public void startClock(Label clockLabel, Label dateLabel) {
        if (clockTimeline != null) clockTimeline.stop();
        clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            LocalTime  now  = LocalTime.now();
            LocalDate  date = LocalDate.now();
            String timeFmt  = format24h ? "HH:mm:ss" : "hh:mm:ss a";
            Platform.runLater(() -> {
                clockLabel.setText(now.format(DateTimeFormatter.ofPattern(timeFmt)));
                dateLabel.setText(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")));
            });
        }));
        clockTimeline.setCycleCount(Timeline.INDEFINITE);
        clockTimeline.play();
    }

    public void setFormat24h(boolean v) { this.format24h = v; }

    public void speakTime() {
        String timeFmt = format24h ? "HH:mm" : "hh:mm a";
        String t = LocalTime.now().format(DateTimeFormatter.ofPattern(timeFmt));
        app.respond("The current time is " + t + ".");
        app.getSpeech().speak("The time is " + t);
    }

    public void speakDate() {
        String d = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"));
        app.respond("Today is " + d + ".");
        app.getSpeech().speak("Today is " + d);
    }

    public void handleTimezone(String cmd) {
        for (var entry : ZONES.entrySet()) {
            if (cmd.contains(entry.getKey())) {
                ZoneId zone = ZoneId.of(entry.getValue());
                ZonedDateTime zdt = ZonedDateTime.now(zone);
                String timeFmt = format24h ? "HH:mm" : "hh:mm a";
                String t = zdt.format(DateTimeFormatter.ofPattern(timeFmt));
                String city = capitalize(entry.getKey());
                app.respond("It is currently " + t + " in " + city + ".");
                app.getSpeech().speak("In " + city + " it is " + t);
                return;
            }
        }
        app.respond("Sorry, I don't know that city's timezone. Try a major city name.");
    }

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[CLOCK] World Clock"));

        String timeFmt = format24h ? "HH:mm:ss" : "hh:mm:ss a";
        String dateFmt = "EEE, d MMM";

        String[][] cities = {
            {"Local",       ZoneId.systemDefault().getId()},
            {"London",      "Europe/London"},
            {"New York",    "America/New_York"},
            {"Dubai",       "Asia/Dubai"},
            {"Tokyo",       "Asia/Tokyo"},
            {"Sydney",      "Australia/Sydney"},
            {"Gaborone",    "Africa/Gaborone"}
        };

        for (String[] c : cities) {
            ZonedDateTime zdt = ZonedDateTime.now(ZoneId.of(c[1]));
            String time = zdt.format(DateTimeFormatter.ofPattern(timeFmt));
            String date = zdt.format(DateTimeFormatter.ofPattern(dateFmt));
            panel.getChildren().add(
                Jarvis.summaryCard(c[0] + "  (" + date + ")", time, Jarvis.ACCENT2)
            );
        }
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        String[] words = s.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
        return sb.toString().trim();
    }
}
