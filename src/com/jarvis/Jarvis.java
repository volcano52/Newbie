package com.jarvis;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.animation.*;
import javafx.util.Duration;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Glow;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.prefs.Preferences;

public class Jarvis extends Application {

    // ── Colour palette ────────────────────────────────────────────────────────
    static final String BG_DARK   = "#0b0f1a";
    static final String BG_PANEL  = "#111827";
    static final String BG_CARD   = "#1a2235";
    static final String ACCENT    = "#3b82f6";
    static final String ACCENT2   = "#60a5fa";
    static final String SUCCESS   = "#22c55e";
    static final String WARNING   = "#f59e0b";
    static final String DANGER    = "#ef4444";
    static final String TEXT_PRI  = "#f0f4ff";
    static final String TEXT_SEC  = "#94a3b8";
    static final String TEXT_MUT  = "#475569";
    static final String BORDER    = "#1e3a5f";

    // ── Modules ───────────────────────────────────────────────────────────────
    private AlarmModule    alarmModule;
    private ReminderModule reminderModule;
    private TimerModule    timerModule;
    private NotesModule    notesModule;
    private LauncherModule launcherModule;
    private VoiceModule    voiceModule;
    private SpeechModule   speechModule;
    private ClockModule    clockModule;
    private OllamaModule   ollamaModule;

    // ── UI state ──────────────────────────────────────────────────────────────
    private StackPane      rootStack;
    private BorderPane     mainLayout;
    private VBox           outputLog;
    private ScrollPane     outputScroll;
    private TextField      inputField;
    private Label          clockLabel;
    private Label          dateLabel;
    private Label          statusLabel;
    private Label          micLabel;
    private StackPane      orbPane;
    private VBox           rightPanel;
    private String         activePanel = "home";
    private Preferences    prefs       = Preferences.userNodeForPackage(Jarvis.class);

    @Override
    public void start(Stage stage) {
        // ── Init modules ──────────────────────────────────────────────────────
        speechModule   = new SpeechModule();
        alarmModule    = new AlarmModule(this);
        reminderModule = new ReminderModule(this);
        timerModule    = new TimerModule(this);
        notesModule    = new NotesModule(this);
        launcherModule = new LauncherModule(this);
        voiceModule    = new VoiceModule(this);
        clockModule    = new ClockModule(this);
        ollamaModule   = new OllamaModule(this);

        // Restore speech settings
        speechModule.setRate(prefs.getDouble("speechRate", 1.0));
        speechModule.setVolume(prefs.getDouble("speechVolume", 1.0));
        speechModule.setMuted(prefs.getBoolean("speechMuted", false));
        String savedVoice = prefs.get("speechVoice", null);
        if (savedVoice != null && !savedVoice.isBlank()) speechModule.setVoice(savedVoice);

        // ── Build UI ──────────────────────────────────────────────────────────
        rootStack  = new StackPane();
        mainLayout = buildMainLayout();
        rootStack.getChildren().add(mainLayout);

        Scene scene = new Scene(rootStack, 1100, 720);
        scene.setFill(Color.web(BG_DARK));
        var cssUrl = getClass().getResource("/jarvis.css");
        if (cssUrl != null) scene.getStylesheets().add(cssUrl.toExternalForm());

        stage.setTitle("J.A.R.V.I.S.");
        stage.setScene(scene);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();

        // ── Shutdown hook: stop TTS executor cleanly ──────────────────────────
        stage.setOnCloseRequest(e -> speechModule.shutdown());

        // ── Boot sequence ─────────────────────────────────────────────────────
        runBootSequence();

        // ── Global keyboard shortcuts ─────────────────────────────────────────
        scene.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER -> handleCommand(inputField.getText().trim());
                case F2    -> voiceModule.toggleListening();
                default    -> {}
            }
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  MAIN LAYOUT
    // ─────────────────────────────────────────────────────────────────────────

    private BorderPane buildMainLayout() {
        BorderPane bp = new BorderPane();
        bp.setStyle("-fx-background-color:" + BG_DARK + ";");
        bp.setTop(buildHeader());
        bp.setLeft(buildSidebar());
        bp.setCenter(buildCenter());
        bp.setRight(buildRightPanel());
        bp.setBottom(buildInputBar());
        return bp;
    }

    // ── Header ────────────────────────────────────────────────────────────────
    private HBox buildHeader() {
        HBox hdr = new HBox(20);
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.setPadding(new Insets(12, 20, 12, 20));
        hdr.setStyle("-fx-background-color:" + BG_PANEL + "; -fx-border-color:" + BORDER + "; -fx-border-width:0 0 1 0;");

        Label logo = new Label("J.A.R.V.I.S.");
        logo.setStyle("-fx-font-family:'Courier New'; -fx-font-size:18; -fx-font-weight:bold; -fx-text-fill:" + ACCENT + ";");
        addGlow(logo, ACCENT, 6);

        VBox clkBox = new VBox(0);
        clockLabel = new Label("00:00:00");
        clockLabel.setStyle("-fx-font-family:'Courier New'; -fx-font-size:22; -fx-font-weight:bold; -fx-text-fill:" + TEXT_PRI + ";");
        dateLabel = new Label("Loading...");
        dateLabel.setStyle("-fx-font-size:11; -fx-text-fill:" + TEXT_SEC + ";");
        clkBox.getChildren().addAll(clockLabel, dateLabel);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox dots = new HBox(10);
        dots.setAlignment(Pos.CENTER);
        statusLabel = styledLabel("* ONLINE", SUCCESS, 11);
        micLabel    = styledLabel("o MIC OFF", TEXT_MUT, 11);
        dots.getChildren().addAll(statusLabel, micLabel);

        Button micBtn = iconButton("[MIC] F2", ACCENT);
        micBtn.setOnAction(e -> voiceModule.toggleListening());

        Button settBtn = iconButton("[SET]", TEXT_SEC);
        settBtn.setOnAction(e -> showSettings());

        hdr.getChildren().addAll(logo, clkBox, spacer, dots, micBtn, settBtn);
        return hdr;
    }

    // ── Sidebar ───────────────────────────────────────────────────────────────
    private VBox buildSidebar() {
        VBox sb = new VBox(4);
        sb.setPadding(new Insets(12, 8, 12, 8));
        sb.setPrefWidth(62);
        sb.setStyle("-fx-background-color:" + BG_PANEL + "; -fx-border-color:" + BORDER + "; -fx-border-width:0 1 0 0;");

        record NavItem(String icon, String label, String panel) {}
        List<NavItem> items = List.of(
            new NavItem("[HOME]",     "Home",      "home"),
            new NavItem("[ALARM]",    "Alarms",    "alarms"),
            new NavItem("[REMINDER]", "Reminders", "reminders"),
            new NavItem("[TIMER]",    "Timers",    "timers"),
            new NavItem("[NOTES]",    "Notes",     "notes"),
            new NavItem("[LAUNCH]",   "Web",       "launcher"),
            new NavItem("[APPS]",     "Apps",      "apps"),       // ← NEW
            new NavItem("[CLOCK]",    "Clock",     "clock")
        );

        for (var item : items) {
            Button btn = new Button(item.icon);
            btn.setTooltip(new Tooltip(item.label));
            btn.setStyle("-fx-background-color:transparent; -fx-font-size:18; -fx-cursor:hand; -fx-padding:8;");
            btn.setPrefWidth(46);
            btn.setOnAction(e -> switchPanel(item.panel));
            btn.setOnMouseEntered(e -> btn.setStyle("-fx-background-color:" + BG_CARD + "; -fx-font-size:18; -fx-cursor:hand; -fx-background-radius:8; -fx-padding:8;"));
            btn.setOnMouseExited(e  -> btn.setStyle("-fx-background-color:transparent; -fx-font-size:18; -fx-cursor:hand; -fx-padding:8;"));
            sb.getChildren().add(btn);
        }
        return sb;
    }

    // ── Center ────────────────────────────────────────────────────────────────
    private VBox buildCenter() {
        VBox center = new VBox(0);
        center.setStyle("-fx-background-color:" + BG_DARK + ";");

        orbPane = buildOrb();
        orbPane.setPrefHeight(140);

        outputLog = new VBox(6);
        outputLog.setPadding(new Insets(12, 16, 12, 16));
        outputScroll = new ScrollPane(outputLog);
        outputScroll.setFitToWidth(true);
        outputScroll.setStyle("-fx-background-color:transparent; -fx-background:transparent;");
        VBox.setVgrow(outputScroll, Priority.ALWAYS);

        center.getChildren().addAll(orbPane, outputScroll);
        return center;
    }

    // ── Orb ───────────────────────────────────────────────────────────────────
    private StackPane buildOrb() {
        StackPane pane = new StackPane();
        pane.setStyle("-fx-background-color:" + BG_DARK + ";");

        for (int i = 3; i >= 1; i--) {
            Circle ring = new Circle(30 + i * 14);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(Color.web(ACCENT, 0.08 * i));
            ring.setStrokeWidth(1);
            ScaleTransition pulse = new ScaleTransition(Duration.seconds(2.5 + i * 0.4), ring);
            pulse.setFromX(1); pulse.setToX(1.06);
            pulse.setFromY(1); pulse.setToY(1.06);
            pulse.setAutoReverse(true);
            pulse.setCycleCount(Animation.INDEFINITE);
            pulse.play();
            pane.getChildren().add(ring);
        }

        Circle core = new Circle(28);
        core.setFill(Color.web(ACCENT, 0.15));
        core.setStroke(Color.web(ACCENT));
        core.setStrokeWidth(1.5);
        DropShadow glow = new DropShadow(14, Color.web(ACCENT));
        glow.setSpread(0.2);
        core.setEffect(glow);

        Arc arc = new Arc(0, 0, 28, 28, 0, 270);
        arc.setType(ArcType.OPEN);
        arc.setFill(Color.TRANSPARENT);
        arc.setStroke(Color.web(ACCENT2));
        arc.setStrokeWidth(2);
        RotateTransition spin = new RotateTransition(Duration.seconds(3), arc);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.play();

        Label jLabel = new Label("J");
        jLabel.setStyle("-fx-font-family:'Courier New'; -fx-font-size:18; -fx-font-weight:bold; -fx-text-fill:" + ACCENT + ";");

        pane.getChildren().addAll(core, arc, jLabel);
        return pane;
    }

    // ── Right Panel ───────────────────────────────────────────────────────────
    private VBox buildRightPanel() {
        rightPanel = new VBox(8);
        rightPanel.setPrefWidth(280);
        rightPanel.setPadding(new Insets(12));
        rightPanel.setStyle("-fx-background-color:" + BG_PANEL + "; -fx-border-color:" + BORDER + "; -fx-border-width:0 0 0 1;");
        showHomePanel();
        return rightPanel;
    }

    // ── Input Bar ─────────────────────────────────────────────────────────────
    private HBox buildInputBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER);
        bar.setPadding(new Insets(10, 16, 10, 16));
        bar.setStyle("-fx-background-color:" + BG_PANEL + "; -fx-border-color:" + BORDER + "; -fx-border-width:1 0 0 0;");

        inputField = new TextField();
        inputField.setPromptText("Type a command or press F2 to use voice...");
        inputField.setStyle("-fx-background-color:" + BG_CARD + "; -fx-text-fill:" + TEXT_PRI + "; -fx-prompt-text-fill:" + TEXT_MUT
            + "; -fx-border-color:" + BORDER + "; -fx-border-radius:6; -fx-background-radius:6; -fx-padding:8 12; -fx-font-size:13;");
        HBox.setHgrow(inputField, Priority.ALWAYS);
        inputField.setOnAction(e -> handleCommand(inputField.getText().trim()));

        Button sendBtn = new Button("▶");
        sendBtn.setStyle("-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-background-radius:6; -fx-font-size:14; -fx-padding:7 14; -fx-cursor:hand;");
        sendBtn.setOnAction(e -> handleCommand(inputField.getText().trim()));

        Button helpBtn = new Button("?");
        helpBtn.setStyle("-fx-background-color:" + BG_CARD + "; -fx-text-fill:" + TEXT_SEC + "; -fx-border-color:" + BORDER + "; -fx-background-radius:6; -fx-border-radius:6; -fx-font-size:13; -fx-padding:7 12; -fx-cursor:hand;");
        helpBtn.setOnAction(e -> showHelp());

        bar.getChildren().addAll(helpBtn, inputField, sendBtn);
        return bar;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  COMMAND ROUTING
    // ─────────────────────────────────────────────────────────────────────────

    public void handleCommand(String raw) {
        if (raw == null || raw.isBlank()) return;
        inputField.clear();
        appendUserMessage(raw);
        String cmd = raw.toLowerCase(Locale.ROOT).trim();

        // Strip wake phrase
        cmd = cmd.replaceFirst("^(hey\\s+)?jarvis[,.]?\\s*", "");

        // ── Alarm ──────────────────────────────────────────────────────────
        if (cmd.matches(".*\\bset\\b.*\\balarm\\b.*") || cmd.matches(".*\\balarm\\b.*"))
            alarmModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bcancel\\b.*\\balarm\\b.*"))
            alarmModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bshow\\b.*\\balarm.*") || cmd.equals("alarms"))
            switchPanel("alarms");

        // ── Reminder ───────────────────────────────────────────────────────
        else if (cmd.matches(".*\\bremind(er)?\\b.*") || cmd.matches(".*\\bremind me\\b.*"))
            reminderModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bshow\\b.*\\breminder.*") || cmd.equals("reminders"))
            switchPanel("reminders");

        // ── Timer ──────────────────────────────────────────────────────────
        else if (cmd.matches(".*\\b(start|set)\\b.*\\btimer\\b.*"))
            timerModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bstop\\b.*\\btimer\\b.*") || cmd.matches(".*\\bcancel\\b.*\\btimer\\b.*"))
            timerModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bstart\\b.*\\bstopwatch\\b.*") || cmd.matches(".*\\bstop\\b.*\\bstopwatch\\b.*"))
            timerModule.handleCommand(cmd, raw);
        else if (cmd.equals("timers"))
            switchPanel("timers");

        // ── Notes ──────────────────────────────────────────────────────────
        else if (cmd.matches(".*\\b(take|add|new)\\b.*\\bnote\\b.*") || cmd.startsWith("note:") || cmd.startsWith("note "))
            notesModule.handleCommand(cmd, raw);
        else if (cmd.matches(".*\\bread\\b.*\\bnote.*"))
            notesModule.handleCommand(cmd, raw);
        else if (cmd.equals("notes"))
            switchPanel("notes");

        // ── Desktop App Launcher (open/launch/run/start <app>) ─────────────
        // Checked BEFORE the web launcher so "open spotify" → desktop app
        else if (cmd.matches(".*\\b(open|launch|run|start)\\b\\s+\\S.*")) {
            // Try desktop app first; if no match, fall through to web launcher
            boolean handled = launcherModule.getAppLauncher().handleCommand(cmd);
            if (!handled) {
                launcherModule.handleCommand(cmd, raw);
            }
        }

        // ── Web search ─────────────────────────────────────────────────────
        else if (cmd.matches(".*\\bsearch\\b.*\\bfor\\b.*") || cmd.matches(".*\\bsearch\\b.*"))
            launcherModule.handleCommand(cmd, raw);

        // ── Clock ──────────────────────────────────────────────────────────
        else if (cmd.matches(".*\\bwhat.*time.*") || cmd.matches(".*\\btime\\b.*is it.*"))
            clockModule.speakTime();
        else if (cmd.matches(".*\\bwhat.*date.*") || cmd.matches(".*\\btoday.*date.*"))
            clockModule.speakDate();
        else if (cmd.matches(".*\\btime.*in\\b.*"))
            clockModule.handleTimezone(cmd);

        // ── Voice controls ─────────────────────────────────────────────────
        else if (cmd.matches(".*\\bmute\\b.*\\b(voice|speech)\\b.*")) {
            speechModule.setMuted(true);
            respond("[OK] Voice muted.");
        }
        else if (cmd.matches(".*\\bunmute\\b.*\\b(voice|speech)\\b.*") || cmd.matches(".*\\bvoice\\s+on\\b.*")) {
            speechModule.setMuted(false);
            respond("[OK] Voice enabled.");
            speechModule.speak("Voice restored.");
        }

        // ── Help ───────────────────────────────────────────────────────────
        else if (cmd.matches(".*\\bhelp\\b.*") || cmd.matches(".*\\bwhat can you do.*"))
            showHelp();

        // ── Settings ───────────────────────────────────────────────────────
        else if (cmd.matches(".*\\bsettings?\\b.*"))
            showSettings();

        // ── Home ───────────────────────────────────────────────────────────
        else if (cmd.matches(".*\\b(home|dashboard)\\b.*"))
            switchPanel("home");

        // ── Goodbye ────────────────────────────────────────────────────────
        else if (cmd.matches(".*(goodbye|good night|sleep|exit|quit).*")) {
            respond("Goodbye, " + getUserName() + ". All systems standing by.");
            speechModule.speak("Goodbye " + getUserName() + ". All systems standing by.");
        }

        // ── Unknown → Ollama ───────────────────────────────────────────────
        else {
            ollamaModule.ask(raw);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  OUTPUT HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    public void respond(String message) {
        Platform.runLater(() -> {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);

            Label avatar = new Label("J");
            avatar.setStyle("-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-font-weight:bold; -fx-font-size:11; -fx-background-radius:50; -fx-min-width:26; -fx-min-height:26; -fx-alignment:center;");

            Label msg = new Label("JARVIS  " + message);
            msg.setWrapText(true);
            msg.setMaxWidth(500);
            msg.setStyle("-fx-background-color:" + BG_CARD + "; -fx-text-fill:" + TEXT_PRI + "; -fx-padding:8 12; -fx-background-radius:0 8 8 8; -fx-font-size:13;");

            row.getChildren().addAll(avatar, msg);
            outputLog.getChildren().add(row);
            scrollToBottom();

            msg.setOpacity(0);
            FadeTransition ft = new FadeTransition(Duration.millis(300), msg);
            ft.setFromValue(0); ft.setToValue(1);
            ft.play();
        });
    }

    private void appendUserMessage(String text) {
        Platform.runLater(() -> {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_RIGHT);
            Label msg = new Label(text);
            msg.setWrapText(true);
            msg.setMaxWidth(480);
            msg.setStyle("-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-padding:8 12; -fx-background-radius:8 0 8 8; -fx-font-size:13;");
            row.getChildren().add(msg);
            outputLog.getChildren().add(row);
            scrollToBottom();
        });
    }

    public void showToast(String text, String color) {
        Platform.runLater(() -> {
            Label toast = new Label("  " + text + "  ");
            toast.setStyle("-fx-background-color:" + color + "; -fx-text-fill:white; -fx-padding:10 18; -fx-background-radius:8; -fx-font-size:13; -fx-font-weight:bold;");
            toast.setMaxWidth(400);
            StackPane.setAlignment(toast, Pos.TOP_CENTER);
            StackPane.setMargin(toast, new Insets(16, 0, 0, 0));
            rootStack.getChildren().add(toast);

            FadeTransition ftIn = new FadeTransition(Duration.millis(300), toast);
            ftIn.setFromValue(0); ftIn.setToValue(1); ftIn.play();

            PauseTransition pause = new PauseTransition(Duration.seconds(3));
            pause.setOnFinished(ev -> {
                FadeTransition ftOut = new FadeTransition(Duration.millis(400), toast);
                ftOut.setFromValue(1); ftOut.setToValue(0);
                ftOut.setOnFinished(ef -> rootStack.getChildren().remove(toast));
                ftOut.play();
            });
            pause.play();
        });
    }

    private void scrollToBottom() {
        Platform.runLater(() -> outputScroll.setVvalue(1.0));
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  PANEL SWITCHING
    // ─────────────────────────────────────────────────────────────────────────

    public void switchPanel(String panel) {
        activePanel = panel;
        rightPanel.getChildren().clear();
        switch (panel) {
            case "alarms"    -> alarmModule.buildPanel(rightPanel);
            case "reminders" -> reminderModule.buildPanel(rightPanel);
            case "timers"    -> timerModule.buildPanel(rightPanel);
            case "notes"     -> notesModule.buildPanel(rightPanel);
            case "launcher"  -> launcherModule.buildPanel(rightPanel);
            case "apps"      -> launcherModule.getAppLauncher().buildPanel(rightPanel); // ← NEW
            case "clock"     -> clockModule.buildPanel(rightPanel);
            default          -> showHomePanel();
        }
    }

    private void showHomePanel() {
        rightPanel.getChildren().clear();
        rightPanel.getChildren().add(panelTitle("Dashboard"));
        rightPanel.getChildren().add(summaryCard("[HI] Welcome back",        getUserName(),                          ACCENT));
        rightPanel.getChildren().add(summaryCard("[ALARM] Active alarms",    String.valueOf(alarmModule.count()),    WARNING));
        rightPanel.getChildren().add(summaryCard("[REMINDER] Pending",       String.valueOf(reminderModule.count()), SUCCESS));
        rightPanel.getChildren().add(summaryCard("[TIMER] Running timers",   String.valueOf(timerModule.countRunning()), ACCENT2));
        rightPanel.getChildren().add(summaryCard("[NOTES] Saved notes",      String.valueOf(notesModule.count()),    TEXT_SEC));
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  HELP
    // ─────────────────────────────────────────────────────────────────────────

    private void showHelp() {
        respond("Here are the available commands:");
        respond("ALARMS    — 'set alarm for 7:30 AM' | 'set alarm in 2 hours' | 'cancel alarm' | 'show alarms'");
        respond("REMINDERS — 'remind me to [task] at [time]' | 'show reminders' | 'clear all reminders'");
        respond("TIMERS    — 'start timer 25 minutes' | 'start [name] timer 10 minutes' | 'stop timer'");
        respond("NOTES     — 'take a note [text]' | 'read my notes' | 'read last note'");
        respond("WEB       — 'open YouTube' | 'open Gmail' | 'search for [query]'");
        respond("APPS      — 'open Spotify' | 'launch Chrome' | 'run Calculator' | 'open VS Code'");
        respond("CLOCK     — 'what time is it' | 'what's today's date' | 'time in Tokyo'");
        respond("VOICE     — 'mute voice' | 'unmute voice' | Settings → Voice tab");
        respond("OTHER     — 'settings' | 'help' | 'goodbye'");
        speechModule.speak("Here are your available commands. Check the output panel for details.");
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  SETTINGS  (with new Voice tab)
    // ─────────────────────────────────────────────────────────────────────────

    private void showSettings() {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("JARVIS Settings");
        dlg.setHeaderText(null);

        TabPane tabs = new TabPane();
        tabs.setStyle("-fx-background-color:" + BG_PANEL + ";");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // ── General tab ───────────────────────────────────────────────────
        VBox genContent = new VBox(12);
        genContent.setPadding(new Insets(16));
        genContent.setStyle("-fx-background-color:" + BG_PANEL + ";");

        Label nameLbl = styledLabel("Your name", TEXT_SEC, 12);
        TextField nameField = new TextField(getUserName());
        styleInput(nameField);

        CheckBox h24 = new CheckBox("24-hour clock");
        h24.setStyle("-fx-text-fill:" + TEXT_PRI + ";");
        h24.setSelected(prefs.getBoolean("clock24h", false));

        genContent.getChildren().addAll(
            styledLabel("General", TEXT_PRI, 15),
            nameLbl, nameField, h24
        );

        Tab genTab = new Tab("General", genContent);

        // ── Voice tab ─────────────────────────────────────────────────────
        VBox voiceContent = new VBox(12);
        voiceContent.setPadding(new Insets(16));
        voiceContent.setStyle("-fx-background-color:" + BG_PANEL + ";");

        // Voice name (for macOS/espeak)
        Label voiceLbl = styledLabel("Voice name  (macOS: Samantha, Karen, Daniel | Linux: en+f3, en+m3)", TEXT_SEC, 11);
        TextField voiceField = new TextField(speechModule.getVoice());
        styleInput(voiceField);

        // Rate
        Label rateLbl = styledLabel("Speech rate  (0.5 slow → 2.0 fast)", TEXT_SEC, 12);
        Slider rateSlider = new Slider(0.5, 2.0, speechModule.getRate());
        rateSlider.setMajorTickUnit(0.25); rateSlider.setShowTickMarks(true);
        Label rateVal = styledLabel(String.format("%.2f×", speechModule.getRate()), TEXT_PRI, 12);
        rateSlider.valueProperty().addListener((o, ov, nv) -> rateVal.setText(String.format("%.2f×", nv)));
        HBox rateRow = new HBox(10, rateSlider, rateVal);
        rateRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(rateSlider, Priority.ALWAYS);

        // Volume
        Label volLbl = styledLabel("Volume  (0% → 100%)", TEXT_SEC, 12);
        Slider volSlider = new Slider(0.0, 1.0, speechModule.getVolume());
        volSlider.setMajorTickUnit(0.25); volSlider.setShowTickMarks(true);
        Label volVal = styledLabel(String.format("%.0f%%", speechModule.getVolume() * 100), TEXT_PRI, 12);
        volSlider.valueProperty().addListener((o, ov, nv) -> volVal.setText(String.format("%.0f%%", nv.doubleValue() * 100)));
        HBox volRow = new HBox(10, volSlider, volVal);
        volRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(volSlider, Priority.ALWAYS);

        // Mute
        CheckBox muteCheck = new CheckBox("Mute voice output");
        muteCheck.setStyle("-fx-text-fill:" + TEXT_PRI + ";");
        muteCheck.setSelected(speechModule.isMuted());

        // Test button
        Button testBtn = new Button("▶ Test Voice");
        testBtn.setStyle("-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-background-radius:6; -fx-cursor:hand; -fx-padding:6 14;");
        testBtn.setOnAction(e -> {
            speechModule.setRate(rateSlider.getValue());
            speechModule.setVolume(volSlider.getValue());
            speechModule.setMuted(false);
            speechModule.setVoice(voiceField.getText().trim());
            speechModule.speak("Hello " + getUserName() + ". I am JARVIS. Voice systems are fully operational.");
        });

        voiceContent.getChildren().addAll(
            styledLabel("Voice", TEXT_PRI, 15),
            voiceLbl, voiceField,
            rateLbl, rateRow,
            volLbl,  volRow,
            muteCheck, testBtn
        );

        Tab voiceTab = new Tab("Voice", voiceContent);

        tabs.getTabs().addAll(genTab, voiceTab);

        VBox wrapper = new VBox(tabs);
        wrapper.setStyle("-fx-background-color:" + BG_PANEL + ";");
        wrapper.setPrefWidth(420);
        dlg.getDialogPane().setContent(wrapper);
        dlg.getDialogPane().setStyle("-fx-background-color:" + BG_PANEL + ";");
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        styleDialogButtons(dlg);

        dlg.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {
                // General
                prefs.put("userName", nameField.getText().trim().isEmpty() ? "sir" : nameField.getText().trim());
                prefs.putBoolean("clock24h", h24.isSelected());
                clockModule.setFormat24h(h24.isSelected());

                // Voice
                speechModule.setRate(rateSlider.getValue());
                speechModule.setVolume(volSlider.getValue());
                speechModule.setMuted(muteCheck.isSelected());
                String voice = voiceField.getText().trim();
                if (!voice.isEmpty()) speechModule.setVoice(voice);

                prefs.putDouble("speechRate",   speechModule.getRate());
                prefs.putDouble("speechVolume", speechModule.getVolume());
                prefs.putBoolean("speechMuted", speechModule.isMuted());
                prefs.put("speechVoice",        speechModule.getVoice());

                respond("Settings saved.");
                if (!speechModule.isMuted())
                    speechModule.speak("Settings saved.");
            }
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  BOOT SEQUENCE
    // ─────────────────────────────────────────────────────────────────────────

    private void runBootSequence() {
        List<String> lines = List.of(
            "> Initialising J.A.R.V.I.S. OS...",
            "> Voice engine (native TTS) ......  OK",
            "> Alarm subsystem       ........  OK  (" + alarmModule.count() + " active)",
            "> Reminder daemon       ........  OK  (" + reminderModule.count() + " pending)",
            "> Timer module          ........  OK",
            "> Notes database        ........  OK  (" + notesModule.count() + " entries)",
            "> App launcher          ........  OK",
            "> Speech synthesis      ........  OK",
            "> All systems nominal."
        );

        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            PauseTransition pt = new PauseTransition(Duration.millis(220 * i));
            pt.setOnFinished(e -> respond(line));
            pt.play();
        }

        PauseTransition greeting = new PauseTransition(Duration.millis(220 * lines.size() + 400));
        greeting.setOnFinished(e -> {
            int hour = LocalTime.now().getHour();
            String tod = hour < 12 ? "morning" : hour < 18 ? "afternoon" : "evening";
            String msg = "Good " + tod + ", " + getUserName() + ". "
                + reminderModule.count() + " reminder" + (reminderModule.count() == 1 ? "" : "s")
                + " pending today. How may I assist you?";
            respond(msg);
            speechModule.speak("Good " + tod + " " + getUserName() + ". All systems online.");
            alarmModule.startPolling();
            reminderModule.startPolling();
            clockModule.startClock(clockLabel, dateLabel);
        });
        greeting.play();
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  UI UTILITIES
    // ─────────────────────────────────────────────────────────────────────────

    public String getUserName()          { return prefs.get("userName", "sir"); }
    public SpeechModule getSpeech()      { return speechModule; }
    public Preferences getPrefs()        { return prefs; }

    public void updateMicLabel(boolean on) {
        Platform.runLater(() -> {
            if (on) { micLabel.setText("* MIC ON");  micLabel.setStyle("-fx-font-size:11; -fx-text-fill:" + SUCCESS + ";"); }
            else    { micLabel.setText("o MIC OFF"); micLabel.setStyle("-fx-font-size:11; -fx-text-fill:" + TEXT_MUT + ";"); }
        });
    }

    private Label styledLabel(String text, String color, int size) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:" + size + "; -fx-text-fill:" + color + ";");
        return l;
    }

    private Button iconButton(String text, String color) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color:transparent; -fx-text-fill:" + color + "; -fx-font-size:13; -fx-cursor:hand; -fx-padding:4 10;");
        return b;
    }

    public static Label panelTitle(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:14; -fx-font-weight:bold; -fx-text-fill:" + TEXT_PRI + "; -fx-padding:0 0 6 0;");
        return l;
    }

    public static VBox summaryCard(String title, String value, String accent) {
        VBox card = new VBox(3);
        card.setStyle("-fx-background-color:" + BG_CARD + "; -fx-background-radius:8; -fx-padding:10 12;");
        Label t = new Label(title);
        t.setStyle("-fx-font-size:11; -fx-text-fill:" + TEXT_SEC + ";");
        Label v = new Label(value);
        v.setStyle("-fx-font-size:15; -fx-font-weight:bold; -fx-text-fill:" + accent + ";");
        card.getChildren().addAll(t, v);
        return card;
    }

    public static void styleInput(TextField tf) {
        tf.setStyle("-fx-background-color:#1a2235; -fx-text-fill:#f0f4ff; -fx-border-color:#1e3a5f; -fx-border-radius:6; -fx-background-radius:6; -fx-padding:7 10; -fx-font-size:13;");
    }

    private void addGlow(Label l, String color, double radius) {
        l.setEffect(new Glow(0.4));
    }

    private void styleDialogButtons(Dialog<?> dlg) {
        dlg.getDialogPane().lookupButton(ButtonType.OK).setStyle(
            "-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-background-radius:6;");
        dlg.getDialogPane().lookupButton(ButtonType.CANCEL).setStyle(
            "-fx-background-color:" + BG_CARD + "; -fx-text-fill:" + TEXT_SEC + "; -fx-background-radius:6; -fx-border-color:" + BORDER + "; -fx-border-radius:6;");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
