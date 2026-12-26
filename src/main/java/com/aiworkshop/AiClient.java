package com.aiworkshop;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

final class AiClient {
    private static final Logger LOG = LogUtils.getLogger();
    /** Для Ollama на этом же компьютере: мимо прокси и VPN, обычный HTTP/1.1. */
    private static final HttpClient LOCAL = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
            .proxy(HttpClient.Builder.NO_PROXY).version(HttpClient.Version.HTTP_1_1).build();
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
    static void ask(MinecraftServer server, String system, String user, JsonObject schema,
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
                body.add("format", schema); // ответ строго по форме предмета
                body.addProperty("keep_alive", "30m");
                JsonObject options = new JsonObject();
                options.addProperty("num_ctx", 12288);
                options.addProperty("temperature", 0.4); // поменьше фантазий, побольше логики
                body.add("options", options);
                messages.add(message("system", system));
            } else {
                body.addProperty("max_tokens", 8000);
                body.addProperty("system", system);
            }
            messages.add(message("user", user));
            body.add("messages", messages);

            String url = local ? cfg.getProperty("ollama_url", "http://127.0.0.1:11434").trim() + "/api/chat"
                    : "https://api.anthropic.com/v1/messages";
            var builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(600))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
            if (!local) builder.header("x-api-key", key).header("anthropic-version", "2023-06-01");

            (local ? LOCAL : HTTP).sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .whenComplete((res, err) -> server.execute(() -> {
                    if (err != null) {
                        LOG.error("Запрос к {} не прошёл", url, err);
                        StringBuilder why = new StringBuilder();
                        boolean slow = false;
                        for (Throwable t = err; t != null; t = t.getCause()) {
                            if (t instanceof HttpTimeoutException && !(t instanceof HttpConnectTimeoutException)) slow = true;
                            if (t instanceof CompletionException) continue;
                            if (why.length() > 0) why.append(" / ");
                            why.append(t.getClass().getSimpleName());
                            if (t.getMessage() != null) why.append(": ").append(t.getMessage());
                        }
                        fail.accept(slow ? "ИИ не ответил за 10 минут, возьмите модель поменьше"
                                : "Нет связи с " + url + " (" + why + ")");
                        return;
                    }
                    int code = res.statusCode();
                    if (code != 200) {
                        String reply = res.body();
                        LOG.error("ИИ ответил кодом {}: {}", code, reply);
                        fail.accept(local && code == 404 ? "Модель не скачана: ollama pull " + model
                                : code == 401 ? "Неверный api_key"
                                : "Ошибка ИИ, код " + code + ": " + reply.substring(0, Math.min(200, reply.length())));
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
