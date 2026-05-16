package com.jarvis;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.io.File;
import java.util.*;

/**
 * AppLauncherModule – launches installed desktop applications by name.
 *
 * Works cross-platform:
 *   • Windows : searches common install paths + uses `start` shell command
 *   • macOS   : uses `open -a <AppName>`
 *   • Linux   : searches $PATH for the executable name
 *
 * Usage (voice or text):
 *   "open notepad"           → opens Notepad (Windows)
 *   "open spotify"           → opens Spotify (all platforms)
 *   "launch calculator"      → opens Calculator
 *   "open file explorer"     → opens Explorer / Finder / Nautilus
 *   "open vlc"               → opens VLC Media Player
 *   "run chrome"             → opens Google Chrome
 *   "open word"              → opens Microsoft Word
 */
public class AppLauncherModule {

    private final Jarvis app;

    // ── App Registry ───────────────────────────────────────────────────────────
    // Maps keyword(s) → platform-specific launch config
    // Format: keyword → AppDef(macName, winExe/path, linuxCmd, displayName)

    private record AppDef(String macName, String[] winPaths, String linuxCmd, String displayName) {}

    private static final Map<String, AppDef> APPS = new LinkedHashMap<>();
    static {
        // ── Productivity ──────────────────────────────────────────────────────
        reg("notepad",
            new AppDef(null,
                new String[]{"notepad.exe"},
                "gedit || nano || mousepad",
                "Notepad"));

        reg("word|microsoft word",
            new AppDef("Microsoft Word",
                new String[]{
                    "C:\\Program Files\\Microsoft Office\\root\\Office16\\WINWORD.EXE",
                    "C:\\Program Files (x86)\\Microsoft Office\\root\\Office16\\WINWORD.EXE"},
                "libreoffice --writer",
                "Word"));

        reg("excel|microsoft excel",
            new AppDef("Microsoft Excel",
                new String[]{
                    "C:\\Program Files\\Microsoft Office\\root\\Office16\\EXCEL.EXE",
                    "C:\\Program Files (x86)\\Microsoft Office\\root\\Office16\\EXCEL.EXE"},
                "libreoffice --calc",
                "Excel"));

        reg("powerpoint|slides",
            new AppDef("Microsoft PowerPoint",
                new String[]{
                    "C:\\Program Files\\Microsoft Office\\root\\Office16\\POWERPNT.EXE",
                    "C:\\Program Files (x86)\\Microsoft Office\\root\\Office16\\POWERPNT.EXE"},
                "libreoffice --impress",
                "PowerPoint"));

        reg("vscode|visual studio code|vs code",
            new AppDef("Visual Studio Code",
                new String[]{"code.exe",
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\Programs\\Microsoft VS Code\\Code.exe"},
                "code",
                "VS Code"));

        reg("intellij|idea",
            new AppDef("IntelliJ IDEA",
                new String[]{"idea64.exe", "idea.exe"},
                "idea.sh",
                "IntelliJ IDEA"));

        reg("pycharm",
            new AppDef("PyCharm",
                new String[]{"pycharm64.exe", "pycharm.exe"},
                "pycharm.sh",
                "PyCharm"));

        // ── Browsers ──────────────────────────────────────────────────────────
        reg("chrome|google chrome",
            new AppDef("Google Chrome",
                new String[]{
                    "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
                    "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe"},
                "google-chrome || chromium-browser || chromium",
                "Chrome"));

        reg("firefox",
            new AppDef("Firefox",
                new String[]{"C:\\Program Files\\Mozilla Firefox\\firefox.exe",
                    "C:\\Program Files (x86)\\Mozilla Firefox\\firefox.exe"},
                "firefox",
                "Firefox"));

        reg("edge|microsoft edge",
            new AppDef("Microsoft Edge",
                new String[]{
                    "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe"},
                "microsoft-edge",
                "Edge"));

        reg("brave",
            new AppDef("Brave Browser",
                new String[]{
                    "C:\\Program Files\\BraveSoftware\\Brave-Browser\\Application\\brave.exe",
                    "C:\\Program Files (x86)\\BraveSoftware\\Brave-Browser\\Application\\brave.exe"},
                "brave-browser || brave",
                "Brave"));

        // ── Media ─────────────────────────────────────────────────────────────
        reg("spotify",
            new AppDef("Spotify",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Roaming\\Spotify\\Spotify.exe"},
                "spotify",
                "Spotify"));

        reg("vlc|vlc media player",
            new AppDef("VLC",
                new String[]{"C:\\Program Files\\VideoLAN\\VLC\\vlc.exe",
                    "C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe"},
                "vlc",
                "VLC"));

        reg("itunes",
            new AppDef("iTunes",
                new String[]{"C:\\Program Files\\iTunes\\iTunes.exe"},
                null,
                "iTunes"));

        reg("windows media player|media player",
            new AppDef("QuickTime Player",
                new String[]{"C:\\Program Files\\Windows Media Player\\wmplayer.exe"},
                null,
                "Media Player"));

        // ── System Tools ──────────────────────────────────────────────────────
        reg("calculator|calc",
            new AppDef("Calculator",
                new String[]{"calc.exe"},
                "gnome-calculator || kcalc || xcalc",
                "Calculator"));

        reg("file explorer|explorer|files",
            new AppDef("Finder",
                new String[]{"explorer.exe"},
                "nautilus || dolphin || thunar || nemo",
                "File Explorer"));

        reg("terminal|cmd|command prompt|console",
            new AppDef("Terminal",
                new String[]{"cmd.exe"},
                "x-terminal-emulator || gnome-terminal || konsole || xterm",
                "Terminal"));

        reg("powershell",
            new AppDef("Terminal",
                new String[]{"powershell.exe"},
                "pwsh",
                "PowerShell"));

        reg("task manager",
            new AppDef("Activity Monitor",
                new String[]{"taskmgr.exe"},
                "gnome-system-monitor || ksysguard",
                "Task Manager"));

        reg("control panel|settings|system settings",
            new AppDef("System Preferences",
                new String[]{"control.exe"},
                "gnome-control-center || systemsettings5",
                "Settings"));

        reg("snipping tool|screenshot|snip",
            new AppDef("Screenshot",
                new String[]{"SnippingTool.exe", "SnipSketch.exe"},
                "gnome-screenshot || spectacle || scrot",
                "Snipping Tool"));

        // ── Communication ─────────────────────────────────────────────────────
        reg("discord",
            new AppDef("Discord",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\Discord\\app-*\\Discord.exe",
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\Discord\\Discord.exe"},
                "discord",
                "Discord"));

        reg("slack",
            new AppDef("Slack",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\slack\\slack.exe"},
                "slack",
                "Slack"));

        reg("teams|microsoft teams",
            new AppDef("Microsoft Teams",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\Microsoft\\Teams\\current\\Teams.exe"},
                "teams",
                "Teams"));

        reg("zoom",
            new AppDef("zoom.us",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Roaming\\Zoom\\bin\\Zoom.exe"},
                "zoom",
                "Zoom"));

        reg("telegram",
            new AppDef("Telegram",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Roaming\\Telegram Desktop\\Telegram.exe"},
                "telegram-desktop || telegram",
                "Telegram"));

        reg("whatsapp",
            new AppDef("WhatsApp",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\WhatsApp\\WhatsApp.exe"},
                null,
                "WhatsApp"));

        // ── Creative ──────────────────────────────────────────────────────────
        reg("photoshop|adobe photoshop",
            new AppDef("Adobe Photoshop 2024",
                new String[]{
                    "C:\\Program Files\\Adobe\\Adobe Photoshop 2024\\Photoshop.exe",
                    "C:\\Program Files\\Adobe\\Adobe Photoshop 2025\\Photoshop.exe"},
                null,
                "Photoshop"));

        reg("illustrator|adobe illustrator",
            new AppDef("Adobe Illustrator 2024",
                new String[]{
                    "C:\\Program Files\\Adobe\\Adobe Illustrator 2024\\Support Files\\Contents\\Windows\\Illustrator.exe"},
                null,
                "Illustrator"));

        reg("figma",
            new AppDef("Figma",
                new String[]{
                    "C:\\Users\\" + System.getProperty("user.name") + "\\AppData\\Local\\Figma\\Figma.exe"},
                "figma",
                "Figma"));

        reg("gimp",
            new AppDef("GIMP",
                new String[]{"C:\\Program Files\\GIMP 2\\bin\\gimp-2.10.exe",
                    "C:\\Program Files\\GIMP 3\\bin\\gimp-3.0.exe"},
                "gimp",
                "GIMP"));

        reg("obs|obs studio",
            new AppDef("OBS",
                new String[]{"C:\\Program Files\\obs-studio\\bin\\64bit\\obs64.exe"},
                "obs",
                "OBS Studio"));

        // ── Games / Launchers ─────────────────────────────────────────────────
        reg("steam",
            new AppDef("Steam",
                new String[]{"C:\\Program Files (x86)\\Steam\\steam.exe"},
                "steam",
                "Steam"));

        reg("epic|epic games",
            new AppDef(null,
                new String[]{
                    "C:\\Program Files (x86)\\Epic Games\\Launcher\\Portal\\Binaries\\Win32\\EpicGamesLauncher.exe",
                    "C:\\Program Files\\Epic Games\\Launcher\\Portal\\Binaries\\Win64\\EpicGamesLauncher.exe"},
                null,
                "Epic Games"));
    }

    /** Register an app with one or more keyword aliases (pipe-separated). */
    private static void reg(String keys, AppDef def) {
        for (String key : keys.split("\\|")) {
            APPS.put(key.trim(), def);
        }
    }

    // ── Constructor ───────────────────────────────────────────────────────────

    public AppLauncherModule(Jarvis app) {
        this.app = app;
    }

    // ── Command Handling ──────────────────────────────────────────────────────

    /**
     * Main entry point from command routing.
     * Handles: "open <app>", "launch <app>", "run <app>", "start <app>"
     */
    public boolean handleCommand(String cmd) {
        // Strip leading verb
        String target = cmd
            .replaceFirst("(?i)^(open|launch|run|start|execute)\\s+", "")
            .trim()
            .toLowerCase();

        // Try exact match first, then partial
        AppDef def = findApp(target);
        if (def != null) {
            launchApp(def);
            return true;
        }
        return false; // Let LauncherModule fall through to URL handling
    }

    /** Find the best matching AppDef for the given query. */
    private AppDef findApp(String query) {
        // Exact key match
        if (APPS.containsKey(query)) return APPS.get(query);

        // Partial match: any key contains the query or vice versa
        for (var entry : APPS.entrySet()) {
            if (entry.getKey().contains(query) || query.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    /** Launch the app using OS-appropriate method. */
    private void launchApp(AppDef def) {
        String os = System.getProperty("os.name", "").toLowerCase();
        boolean launched = false;

        try {
            if (os.contains("mac")) {
                launched = launchMac(def);
            } else if (os.contains("win")) {
                launched = launchWindows(def);
            } else {
                launched = launchLinux(def);
            }
        } catch (Exception e) {
            app.respond("[WARN] Error launching " + def.displayName() + ": " + e.getMessage());
            return;
        }

        if (launched) {
            app.respond("[OK] Opening " + def.displayName() + "...");
            app.getSpeech().speak("Opening " + def.displayName());
        } else {
            app.respond("[WARN] Couldn't find " + def.displayName() + " on your system. Is it installed?");
            app.getSpeech().speak("I couldn't find " + def.displayName() + " on your system.");
        }
    }

    // ── Platform-specific launchers ───────────────────────────────────────────

    private boolean launchMac(AppDef def) throws Exception {
        if (def.macName() == null) return false;
        ProcessBuilder pb = new ProcessBuilder("open", "-a", def.macName());
        pb.start();
        return true;
    }

    private boolean launchWindows(AppDef def) throws Exception {
        if (def.winPaths() == null) return false;
        for (String path : def.winPaths()) {
            File f = new File(path);
            if (f.exists()) {
                new ProcessBuilder(f.getAbsolutePath()).start();
                return true;
            }
            // If it's just an exe name (no path), try via `start`
            if (!path.contains("\\") && !path.contains("/")) {
                try {
                    new ProcessBuilder("cmd", "/c", "start", path).start();
                    return true;
                } catch (Exception ignored) {}
            }
        }
        return false;
    }

    private boolean launchLinux(AppDef def) throws Exception {
        if (def.linuxCmd() == null) return false;
        // Support "cmd1 || cmd2 || cmd3" fallback chains
        String[] candidates = def.linuxCmd().split("\\s*\\|\\|\\s*");
        for (String cmd : candidates) {
            cmd = cmd.trim();
            if (cmd.isEmpty()) continue;
            if (commandExistsOnLinux(cmd.split(" ")[0])) {
                new ProcessBuilder(cmd.split(" ")).start();
                return true;
            }
        }
        return false;
    }

    private boolean commandExistsOnLinux(String cmd) {
        try {
            Process p = new ProcessBuilder("which", cmd).start();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    /** Build the right-panel view listing known apps. */
    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[APPS] Desktop Apps"));

        Label hint = new Label("Click or say 'open <app name>'");
        hint.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:11; -fx-padding:0 0 6 0;");
        panel.getChildren().add(hint);

        // Show only unique apps (de-dup by display name)
        Set<String> seen = new LinkedHashSet<>();
        TilePane tiles = new TilePane(6, 6);
        tiles.setPrefColumns(2);

        for (var entry : APPS.entrySet()) {
            String name = entry.getValue().displayName();
            if (!seen.add(name)) continue; // skip duplicates

            Button btn = new Button(name);
            btn.setStyle(
                "-fx-background-color:" + Jarvis.BG_CARD + "; -fx-text-fill:" + Jarvis.TEXT_PRI
                + "; -fx-border-color:" + Jarvis.BORDER + "; -fx-border-radius:6; -fx-background-radius:6;"
                + " -fx-font-size:11; -fx-cursor:hand; -fx-padding:7 8; -fx-pref-width:118;");
            btn.setOnMouseEntered(ev -> btn.setStyle(btn.getStyle().replace(Jarvis.BG_CARD, Jarvis.ACCENT)));
            btn.setOnMouseExited(ev  -> btn.setStyle(btn.getStyle().replace(Jarvis.ACCENT, Jarvis.BG_CARD)));

            AppDef def = entry.getValue();
            btn.setOnAction(ev -> launchApp(def));
            tiles.getChildren().add(btn);
        }

        panel.getChildren().add(tiles);
    }

    /** Returns a sorted list of all registered display names (for help/autocomplete). */
    public List<String> getAppNames() {
        Set<String> names = new LinkedHashSet<>();
        APPS.values().forEach(d -> names.add(d.displayName()));
        return new ArrayList<>(names);
    }
}
