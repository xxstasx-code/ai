package com.aiworkshop;

import com.google.gson.*;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Properties;
import java.util.function.Consumer;

final class AiClient {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    private static Path config() { return FMLPaths.CONFIGDIR.get().resolve("aiworkshop.properties"); }

    /** Создаёт файл настроек при запуске игры, если его ещё нет. */
    static void ensureConfig() {
        try {
            if (!Files.exists(config())) Files.writeString(config(),
                    "provider=ollama\nollama_model=qwen2.5:7b\napi_key=\nmodel=claude-haiku-5-5\n");
        } catch (IOException ignored) { }
    }

    /** Запрос идёт в фоне, ответ обрабатывается в потоке сервера. */
    static void ask(MinecraftServer server, String system, String user,
                    Consumer<JsonObject> ok, Consumer<String> fail) {
        try {
            ensureConfig();
            Properties cfg = new Properties();
            try (var in = Files.newBufferedReader(config())) { cfg.load(in); }
            String key = cfg.getProperty("api_key", "").trim();
            boolean local = cfg.getProperty("provider", key.isEmpty() ? "ollama" : "anthropic").trim().equals("ollama");
            if (!local && key.isEmpty()) { fail.accept("Впишите api_key в config/aiworkshop.properties"); return; }
            String model = local ? cfg.getProperty("ollama_model", "qwen2.5:7b").trim()
                    : cfg.getProperty("model", "claude-haiku-5-5").trim();

            JsonObject body = new JsonObject();
            body.addProperty("model", model);
            JsonArray messages = new JsonArray();
            if (local) {
                body.addProperty("stream", false);
                body.addProperty("format", "json");
                JsonObject options = new JsonObject();
                options.addProperty("num_ctx", 8192);
                body.add("options", options);
                messages.add(message("system", system));
            } else {
                body.addProperty("max_tokens", 4000);
                body.addProperty("system", system);
            }
            messages.add(message("user", user));
            body.add("messages", messages);

            var builder = HttpRequest.newBuilder(URI.create(local
                            ? "http://localhost:11434/api/chat" : "https://api.anthropic.com/v1/messages"))
                    .timeout(Duration.ofSeconds(300))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
            if (!local) builder.header("x-api-key", key).header("anthropic-version", "2023-06-01");

            HTTP.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .whenComplete((res, err) -> server.execute(() -> {
                    if (err != null) {
                        boolean slow = err instanceof HttpTimeoutException || err.getCause() instanceof HttpTimeoutException;
                        fail.accept(slow ? "ИИ не ответил за 5 минут, возьмите модель поменьше"
                                : local ? "Нет связи с Ollama: запустите её на компьютере"
                                : "Нет связи с ИИ: проверьте интернет");
                        return;
                    }
                    int code = res.statusCode();
                    if (code != 200) {
                        fail.accept(local && code == 404 ? "Модель не скачана: ollama pull " + model
                                : code == 401 ? "Неверный api_key" : "Ошибка ИИ, код " + code);
                        return;
                    }
                    try {
                        JsonObject answer = JsonParser.parseString(res.body()).getAsJsonObject();
                        StringBuilder text = new StringBuilder();
                        if (local) text.append(answer.getAsJsonObject("message").get("content").getAsString());
                        else for (JsonElement e : answer.getAsJsonArray("content")) {
                            JsonObject o = e.getAsJsonObject();
                            if (o.has("text")) text.append(o.get("text").getAsString());
                        }
                        String s = text.toString();
                        ok.accept(JsonParser.parseString(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1))
                                .getAsJsonObject());
                    } catch (Exception ex) {
                        fail.accept("ИИ ответил непонятно, попробуйте ещё раз");
                    }
                }));
        } catch (Exception ex) {
            fail.accept("Ошибка настроек: " + ex.getMessage());
        }
    }

    private static JsonObject message(String role, String content) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", content);
        return m;
    }
}
