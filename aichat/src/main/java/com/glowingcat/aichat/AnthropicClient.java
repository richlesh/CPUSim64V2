/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * LLMClient implementation for the Anthropic Messages API.
 */
public class AnthropicClient implements LLMClient {

    private final String apiKey;
    private final String model;
    private final String baseUrl;

    public AnthropicClient(String apiKey, String model) {
        this.apiKey = apiKey;
        this.model = model;
        VendorRegistry.VendorInfo info = VendorRegistry.getVendor("Anthropic");
        this.baseUrl = (info != null && !info.baseUrl().isEmpty()) ? info.baseUrl() : "https://api.anthropic.com/v1";
    }

    @Override
    public String chat(List<Map<String, String>> messages, String systemPrompt) throws Exception {
        StringBuilder body = new StringBuilder();
        body.append("{\"model\":\"").append(model).append("\",\"max_tokens\":128000,");
        String sys = messages.stream()
            .filter(m -> "system".equals(m.get("role")))
            .map(m -> m.get("content"))
            .findFirst().orElse("");
        // Send the system prompt as a structured content block with a cache_control
        // breakpoint. The reference documentation baked into the system prompt is a
        // large, stable prefix that is identical on every turn, so caching it means we
        // pay full input price once and ~10% on each subsequent turn (5-minute TTL).
        // Only emit a cache breakpoint when there is actually system content to cache.
        if (sys.isEmpty()) {
            body.append("\"system\":").append(jsonString(sys)).append(",\"messages\":[");
        } else {
            body.append("\"system\":[{\"type\":\"text\",\"text\":").append(jsonString(sys))
                .append(",\"cache_control\":{\"type\":\"ephemeral\"}}],\"messages\":[");
        }
        boolean first = true;
        for (var m : messages) {
            if ("system".equals(m.get("role"))) continue;
            if (!first) body.append(",");
            body.append("{\"role\":\"").append(m.get("role"))
                .append("\",\"content\":").append(jsonString(m.get("content"))).append("}");
            first = false;
        }
        body.append("]}");

        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/messages"))
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .timeout(Duration.ofSeconds(1200))
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();

        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(req, HttpResponse.BodyHandlers.ofString());

        String respBody = resp.body();
        String content = extractJsonValue(respBody, "text");
        if (content == null) {
            throw new RuntimeException("Unexpected response: " + respBody.substring(0, Math.min(300, respBody.length())));
        }
        return content;
    }

    @Override
    public boolean supportsTools() {
        return true;
    }

    @Override
    public AgentMessage.Reply chatWithTools(String systemPrompt, List<AgentMessage> messages,
                                            List<AgentTools.ToolSpec> tools) throws Exception {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", 128000);
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            // Cache the large, stable system prompt (see chat()).
            com.google.gson.JsonObject block = new com.google.gson.JsonObject();
            block.addProperty("type", "text");
            block.addProperty("text", systemPrompt);
            com.google.gson.JsonObject cache = new com.google.gson.JsonObject();
            cache.addProperty("type", "ephemeral");
            block.add("cache_control", cache);
            com.google.gson.JsonArray sys = new com.google.gson.JsonArray();
            sys.add(block);
            body.add("system", sys);
        }
        com.google.gson.JsonArray msgs = new com.google.gson.JsonArray();
        com.google.gson.JsonArray pendingResults = null; // consecutive tool results go in one user message
        for (AgentMessage m : messages) {
            if ("tool".equals(m.role())) {
                if (pendingResults == null) pendingResults = new com.google.gson.JsonArray();
                com.google.gson.JsonObject r = new com.google.gson.JsonObject();
                r.addProperty("type", "tool_result");
                r.addProperty("tool_use_id", m.toolCallId());
                r.addProperty("content", m.text());
                pendingResults.add(r);
                continue;
            }
            if (pendingResults != null) {
                com.google.gson.JsonObject u = new com.google.gson.JsonObject();
                u.addProperty("role", "user");
                u.add("content", pendingResults);
                msgs.add(u);
                pendingResults = null;
            }
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("role", m.role());
            if ("assistant".equals(m.role()) && !m.toolCalls().isEmpty()) {
                com.google.gson.JsonArray content = new com.google.gson.JsonArray();
                if (m.text() != null && !m.text().isBlank()) {
                    com.google.gson.JsonObject t = new com.google.gson.JsonObject();
                    t.addProperty("type", "text");
                    t.addProperty("text", m.text());
                    content.add(t);
                }
                for (AgentMessage.ToolCall tc : m.toolCalls()) {
                    com.google.gson.JsonObject use = new com.google.gson.JsonObject();
                    use.addProperty("type", "tool_use");
                    use.addProperty("id", tc.id());
                    use.addProperty("name", tc.name());
                    com.google.gson.JsonElement input;
                    try { input = com.google.gson.JsonParser.parseString(tc.argumentsJson()); }
                    catch (Exception e) { input = new com.google.gson.JsonObject(); }
                    use.add("input", input.isJsonObject() ? input : new com.google.gson.JsonObject());
                    content.add(use);
                }
                o.add("content", content);
            } else {
                o.addProperty("content", m.text() == null ? "" : m.text());
            }
            msgs.add(o);
        }
        if (pendingResults != null) {
            com.google.gson.JsonObject u = new com.google.gson.JsonObject();
            u.addProperty("role", "user");
            u.add("content", pendingResults);
            msgs.add(u);
        }
        body.add("messages", msgs);
        com.google.gson.JsonArray toolArr = new com.google.gson.JsonArray();
        for (AgentTools.ToolSpec t : tools) {
            com.google.gson.JsonObject tool = new com.google.gson.JsonObject();
            tool.addProperty("name", t.name());
            tool.addProperty("description", t.description());
            tool.add("input_schema", t.parameters());
            toolArr.add(tool);
        }
        if (!toolArr.isEmpty()) body.add("tools", toolArr);

        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/messages"))
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .timeout(Duration.ofSeconds(1200))
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();
        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(req, HttpResponse.BodyHandlers.ofString());
        String respBody = resp.body() == null ? "" : resp.body();
        String snippet = respBody.substring(0, Math.min(300, respBody.length()));
        if (resp.statusCode() != 200) throw new RuntimeException("HTTP " + resp.statusCode() + ": " + snippet);
        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(respBody).getAsJsonObject();
        com.google.gson.JsonArray content = root.getAsJsonArray("content");
        if (content == null) throw new RuntimeException("Unexpected response: " + snippet);
        StringBuilder text = new StringBuilder();
        List<AgentMessage.ToolCall> calls = new java.util.ArrayList<>();
        for (com.google.gson.JsonElement el : content) {
            com.google.gson.JsonObject block = el.getAsJsonObject();
            String type = block.has("type") ? block.get("type").getAsString() : "";
            if ("text".equals(type)) {
                if (text.length() > 0) text.append("\n");
                text.append(block.get("text").getAsString());
            } else if ("tool_use".equals(type)) {
                calls.add(new AgentMessage.ToolCall(block.get("id").getAsString(), block.get("name").getAsString(),
                    block.has("input") ? block.get("input").toString() : "{}"));
            }
        }
        return new AgentMessage.Reply(text.toString(), calls);
    }

    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    private static String extractJsonValue(String json, String key) {
        String pattern = "\"" + key + "\"";
        int idx = json.lastIndexOf(pattern);
        if (idx < 0) return null;
        int colonIdx = json.indexOf(':', idx + pattern.length());
        if (colonIdx < 0) return null;
        int i = colonIdx + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != '"') return null;
        i++;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'u' -> {
                        if (i + 5 < json.length()) {
                            sb.append((char) Integer.parseInt(json.substring(i + 2, i + 6), 16));
                            i += 4;
                        }
                    }
                    default -> { sb.append('\\'); sb.append(next); }
                }
                i += 2;
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }
}
