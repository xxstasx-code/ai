package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Properties;
import java.util.function.Consumer;

final class AiClient {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    /** Запрос идёт в фоне, ответ обрабатывается в потоке сервера. */
    static void ask(MinecraftServer server, String system, String user,
                    Consumer<JsonObject> ok, Consumer<String> fail) {
        try {
            Path file = FMLPaths.CONFIGDIR.get().resolve("aiworkshop.properties");
            if (!Files.exists(file)) Files.writeString(file, "provider=ollama\nollama_model=qwen2.5:7b\napi_key=\nmodel=claude-haiku-5-5\n");
            Properties cfg = new Properties();
            try (var in = Files.newBufferedReader(file)) { cfg.load(in); }
            String key = cfg.getProperty("api_key", "").trim();
            boolean local = cfg.getProperty("provider", "anthropic").trim().equals("ollama");
            if (!local && key.isEmpty()) { fail.accept("Впишите api_key в config/aiworkshop.properties"); return; }

            JsonObject body = new JsonObject();
            body.addProperty("model", cfg.getProperty("model", "claude-haiku-5-5").trim());
            
            JsonObject msg = new JsonObject();
            msg.addProperty("role", "user");
            msg.addProperty("content", user);
            JsonArray msgs = new JsonArray();
            if (local) {
                body.addProperty("model", cfg.getProperty("ollama_model", "qwen2.5:7b").trim());
                body.addProperty("stream", false);
                body.addProperty("format", "json");
                JsonObject sys = new JsonObject();
                sys.addProperty("role", "system");
                sys.addProperty("content", system);
                msgs.add(sys);
            } else {
                body.addProperty("max_tokens", 4000);
                body.addProperty("system", system);
            }
            msgs.add(msg);
            body.add("messages", msgs);

            var builder = HttpRequest.newBuilder(URI.create(local
                            ? "http://localhost:11434/api/chat" : "https://api.anthropic.com/v1/messages"))
                    .timeout(Duration.ofSeconds(300))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
            if (!local) builder.header("x-api-key", key).header("anthropic-version", "2023-06-01");
            HttpRequest req = builder.build();

            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .whenComplete((res, err) -> server.execute(() -> {
                    if (err != null) { fail.accept("Нет связи с ИИ: " + err.getMessage()); return; }
                    if (res.statusCode() != 200) { fail.accept("Ошибка ИИ, код " + res.statusCode()); return; }
                    try {
                        JsonObject answer = JsonParser.parseString(res.body()).getAsJsonObject();
                        StringBuilder text = new StringBuilder();
                        if (local) text.append(answer.getAsJsonObject("message").get("content").getAsString());
                        else for (JsonElement e : answer.getAsJsonArray("content")) {
                            JsonObject o = e.getAsJsonObject();
                            if (o.has("text")) text.append(o.get("text").getAsString());
                        }
                        String s = text.toString();
                        ok.accept(JsonParser.parseString(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1)).getAsJsonObject());
                    } catch (Exception ex) {
                        fail.accept("ИИ ответил непонятно, попробуйте ещё раз");
                    }
                }));
        } catch (Exception ex) {
            fail.accept("Ошибка настроек: " + ex.getMessage());
        }
    }
}
