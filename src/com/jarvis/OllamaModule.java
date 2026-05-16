package com.jarvis;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;

public class OllamaModule {

    private final Jarvis app;
    private final HttpClient client = HttpClient.newHttpClient();
    private static final String URL = "http://localhost:11434/api/generate";
    private String model = "tinyllama";

    public OllamaModule(Jarvis app) { this.app = app; }

    public void ask(String prompt) {
        app.respond("Thinking...");
        new Thread(() -> {
            try {
                String body = """
                    {"model":"%s","prompt":%s,"stream":false}
                    """.formatted(model, quote(prompt));

                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(URL))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

                HttpResponse<String> res = client.send(req,
                    HttpResponse.BodyHandlers.ofString());

                String raw  = res.body();
                String text = raw.replaceAll(".*\"response\":\"(.*?)\".*", "$1")
                                 .replace("\\n", "\n")
                                 .replace("\\t", "\t");

                javafx.application.Platform.runLater(() -> {
                    app.respond("JARVIS: " + text);
                    app.getSpeech().speak(text);
                });

            } catch (Exception e) {
                javafx.application.Platform.runLater(() ->
                    app.respond("[ERROR] Could not reach Ollama. Is it running?"));
            }
        }, "ollama-thread").start();
    }

    public void setModel(String m) { this.model = m; }

    private String quote(String s) {
        return "\"" + s.replace("\\", "\\\\")
                       .replace("\"", "\\\"")
                       .replace("\n", "\\n") + "\"";
    }
}