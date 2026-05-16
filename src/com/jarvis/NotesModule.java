package com.jarvis;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public class NotesModule {

    private final Jarvis app;
    private final Preferences prefs;
    private final List<Note> notes = new ArrayList<>();

    record Note(String text, String timestamp) {
        Note(String text) {
            this(text, LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM HH:mm")));
        }
    }

    public NotesModule(Jarvis app) {
        this.app   = app;
        this.prefs = app.getPrefs();
        loadNotes();
    }

    // ── Persistence ───────────────────────────────────────────────────────────

    private void loadNotes() {
        int n = prefs.getInt("notes.count", 0);
        for (int i = 0; i < n; i++) {
            String text = prefs.get("note.text." + i, null);
            String ts   = prefs.get("note.ts."   + i, "");
            if (text != null) notes.add(new Note(text, ts));
        }
    }

    private void saveNotes() {
        prefs.putInt("notes.count", notes.size());
        for (int i = 0; i < notes.size(); i++) {
            prefs.put("note.text." + i, notes.get(i).text());
            prefs.put("note.ts."   + i, notes.get(i).timestamp());
        }
    }

    // ── Command Handling ──────────────────────────────────────────────────────

    public void handleCommand(String cmd, String raw) {
        if (cmd.contains("read") || cmd.contains("show")) {
            if (cmd.contains("last")) readLast();
            else                      readAll();
        } else if (cmd.contains("clear") || cmd.contains("delete all")) {
            notes.clear();
            saveNotes();
            app.respond("[OK] All notes cleared.");
            app.getSpeech().speak("Notes cleared.");
            app.switchPanel("notes");
        } else {
            addNote(cmd, raw);
        }
    }

    private void addNote(String cmd, String raw) {
        // Extract text after "note:" / "note " / "take a note" / "add note"
        String text = cmd.replaceAll("^(?:take\\s+a?\\s*|add\\s+(?:a\\s+)?|new\\s+)?note[:\\s]+", "").trim();
        if (text.isBlank()) text = raw;
        if (text.isBlank()) { app.respond("What should I note down?"); return; }

        notes.add(new Note(text));
        saveNotes();
        app.respond("[OK] Note saved: [" + text + "]");
        app.getSpeech().speak("Note saved.");
        app.switchPanel("notes");
    }

    private void readAll() {
        if (notes.isEmpty()) { app.respond("You have no notes."); return; }
        app.respond("You have " + notes.size() + " note(s):");
        notes.forEach(n -> app.respond("  [" + n.timestamp() + "] " + n.text()));
        app.switchPanel("notes");
    }

    private void readLast() {
        if (notes.isEmpty()) { app.respond("No notes saved."); return; }
        Note last = notes.get(notes.size() - 1);
        app.respond("Last note [" + last.timestamp() + "]: " + last.text());
        app.getSpeech().speak("Your last note is: " + last.text());
    }

    // ── Panel ─────────────────────────────────────────────────────────────────

    public void buildPanel(VBox panel) {
        panel.getChildren().add(Jarvis.panelTitle("[NOTES] Notes (" + notes.size() + ")"));

        if (notes.isEmpty()) {
            Label l = new Label("No notes yet");
            l.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:12; -fx-padding:6 0;");
            panel.getChildren().add(l);
            return;
        }

        VBox list = new VBox(6);
        for (int i = notes.size() - 1; i >= 0; i--) {
            Note n   = notes.get(i);
            int  idx = i;
            VBox card = new VBox(4);
            card.setStyle("-fx-background-color:" + Jarvis.BG_CARD + "; -fx-background-radius:6; -fx-padding:8 10;");

            Label ts = new Label(n.timestamp());
            ts.setStyle("-fx-text-fill:" + Jarvis.TEXT_MUT + "; -fx-font-size:10;");

            Label text = new Label(n.text());
            text.setWrapText(true);
            text.setStyle("-fx-text-fill:" + Jarvis.TEXT_PRI + "; -fx-font-size:12;");

            HBox footer = new HBox();
            Region sp   = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            Button del  = smallBtn("✕ Delete", Jarvis.DANGER);
            del.setOnAction(e -> { notes.remove(idx); saveNotes(); app.switchPanel("notes"); });
            footer.getChildren().addAll(sp, del);

            card.getChildren().addAll(ts, text, footer);
            list.getChildren().add(card);
        }

        ScrollPane sp = new ScrollPane(list);
        sp.setFitToWidth(true);
        sp.setStyle("-fx-background-color:transparent; -fx-background:transparent;");
        VBox.setVgrow(sp, Priority.ALWAYS);
        panel.getChildren().add(sp);
    }

    public int count() { return notes.size(); }

    private Button smallBtn(String text, String color) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color:transparent; -fx-text-fill:" + color + "; -fx-font-size:11; -fx-cursor:hand; -fx-padding:2 6;");
        return b;
    }
}
