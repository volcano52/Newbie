package com.jarvis;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * LauncherModule – handles "open" and "search" commands.
 *
 * Priority:
 *   1. Desktop apps  → delegates to AppLauncherModule
 *   2. Web shortcuts → opens in browser
 *   3. Raw URL/domain → opens in browser
 *   4. Search query  → Google search
 */
public class LauncherModule {

    private final Jarvis app;
    private final AppLauncherModule appLauncher;

    // Built-in web shortcuts: name → URL
    private static final Map<String, String> SHORTCUTS = new LinkedHashMap<>();
    static {
        SHORTCUTS.put("youtube",       "https://www.youtube.com");
        SHORTCUTS.put("gmail",         "https://mail.google.com");
        SHORTCUTS.put("google",        "https://www.google.com");
        SHORTCUTS.put("maps",          "https://maps.google.com");
        SHORTCUTS.put("github",        "https://github.com");
        SHORTCUTS.put("twitter",       "https://twitter.com");
        SHORTCUTS.put("x",             "https://x.com");
        SHORTCUTS.put("reddit",        "https://www.reddit.com");
        SHORTCUTS.put("wikipedia",     "https://www.wikipedia.org");
        SHORTCUTS.put("netflix",       "https://www.netflix.com");
        SHORTCUTS.put("spotify web",   "https://open.spotify.com");
        SHORTCUTS.put("amazon",        "https://www.amazon.com");
        SHORTCUTS.put("claude",        "https://claude.ai");
        SHORTCUTS.put("chatgpt",       "https://chat.openai.com");
        SHORTCUTS.put("stackoverflow", "https://stackoverflow.com");
    }

    public LauncherModule(Jarvis app) {
        this.app = app;
        this.appLauncher = new AppLauncherModule(app);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public AppLauncherModule getAppLauncher() { return appLauncher; }

    // ── Command Handling ──────────────────────────────────────────────────────

    public void handleCommand(String cmd, String raw) {
        if (cmd.contains("search")) {
            String query = cmd.replaceAll(".*\\bsearch\\b(?:\\s+for)?\\s+", "").trim();
            if (query.isBlank()) query = raw.replaceAll("(?i).*search(?:\\s+for)?\\s+", "").trim();
            openSearch(query);
        } else {
            // Extract what to open
            String target = cmd
                .replaceAll(".*\\b(?:open|launch|run|start)\\b\\s+", "")
                .trim();
            openTarget(target, cmd);
        }
    }

    private void openTarget(String name, String fullCmd) {
        // 1. Try desktop apps first
        if (appLauncher.handleCommand(fullCmd)) return;

        // 2. Try web shortcuts
        for (var entry : SHORTCUTS.entrySet()) {
            if (name.contains(entry.getKey())) {
                browse(entry.getValue());
                app.respond("[OK] Opening " + capitalize(entry.getKey()) + "...");
                app.getSpeech().speak("Opening " + entry.getKey());
                return;
            }
        }

        // 3. Treat as a URL or domain
        String url = name.startsWith("http") ? name : "https://" + name;
        browse(url);
        app.respond("[OK] Opening " + name + "...");
        app.getSpeech().speak("Opening " + name);
    }

    private void openSearch(String query) {
        if (query.isBlank()) { app.respond("What do you want to search for?"); return; }
        String url = "https://www.google.com/search?q=" + query.replace(" ", "+");
        browse(url);
        app.respond("[OK] Searching for [" + query + "]...");
        app.getSpeech().speak("Searching for " + query);
    }

    private void browse(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                // Linux fallback
                new ProcessBuilder("xdg-open", url).start();
            }
        } catch (Exception e) {
            app.respond("[WARN] Couldn't open browser: " + e.getMessage());
        }
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[LAUNCH] Quick Launch"));

        // ── Web Shortcuts section ──────────────────────────────────────────
        Label webHint = new Label("Web — click to open in browser");
        webHint.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:11; -fx-padding:0 0 4 0;");
        panel.getChildren().add(webHint);

        TilePane webTiles = new TilePane(6, 6);
        webTiles.setPrefColumns(2);

        for (var entry : SHORTCUTS.entrySet()) {
            if (entry.getKey().equals("spotify web")) continue; // avoid confusion with desktop Spotify
            Button btn = new Button(capitalize(entry.getKey()));
            btn.setStyle(btnStyle(Jarvis.BG_CARD));
            btn.setOnMouseEntered(e -> btn.setStyle(btnStyle(Jarvis.ACCENT)));
            btn.setOnMouseExited(e  -> btn.setStyle(btnStyle(Jarvis.BG_CARD)));
            String url = entry.getValue();
            btn.setOnAction(e -> { browse(url); app.respond("[OK] Opening " + capitalize(entry.getKey()) + "..."); });
            webTiles.getChildren().add(btn);
        }
        panel.getChildren().add(webTiles);

        // ── Desktop Apps section ───────────────────────────────────────────
        Label appHint = new Label("Desktop Apps");
        appHint.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:11; -fx-padding:10 0 4 0;");
        panel.getChildren().add(appHint);

        appLauncher.buildPanel(panel);
    }

    private String btnStyle(String bg) {
        return "-fx-background-color:" + bg + "; -fx-text-fill:" + Jarvis.TEXT_PRI
            + "; -fx-border-color:" + Jarvis.BORDER + "; -fx-border-radius:6; -fx-background-radius:6;"
            + " -fx-font-size:12; -fx-cursor:hand; -fx-padding:8 10; -fx-pref-width:110;";
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
