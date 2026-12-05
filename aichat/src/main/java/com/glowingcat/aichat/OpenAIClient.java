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
 * LLMClient implementation for OpenAI-compatible APIs (OpenAI, DeepSeek,
 * Cerebras, Groq, Google, Meta, Mistral, Moonshot AI, Ollama, Perplexity, xAI,
 * Alibaba, and Generic OpenAI API).
 */
public class OpenAIClient implements LLMClient {

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final Duration requestTimeout;
    /**
     * Send agent (tool-calling) requests to the Responses API ({@code /responses}) instead of
     * Chat Completions. OpenAI's reasoning models only accept function tools there. Set for
     * the OpenAI vendor, and switched on automatically if a server reports that tools need it.
     */
    private volatile boolean useResponsesApi = false;

    public OpenAIClient(String baseUrl, String apiKey, String model) {
        this(baseUrl, apiKey, model, Duration.ofSeconds(600));
    }

    public OpenAIClient(String baseUrl, String apiKey, String model, Duration requestTimeout) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public String chat(List<Map<String, String>> messages, String systemPrompt) throws Exception {
        StringBuilder body = new StringBuilder();
        body.append("{\"model\":\"").append(model).append("\",\"max_completion_tokens\":128000,\"messages\":[");
        for (int i = 0; i < messages.size(); i++) {
            if (i > 0) body.append(",");
            body.append("{\"role\":\"").append(messages.get(i).get("role"))
                .append("\",\"content\":").append(jsonString(messages.get(i).get("content"))).append("}");
        }
        body.append("]}");

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/chat/completions"))
            .header("Content-Type", "application/json")
            .timeout(requestTimeout)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()));

        if (apiKey != null && !apiKey.isEmpty()) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        }

        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());

        String respBody = resp.body();
        String content = extractJsonValue(respBody, "content");
        if (content == null) {
            throw new RuntimeException("Unexpected response: " + respBody.substring(0, Math.min(300, respBody.length())));
        }
        return content;
    }

    @Override
    public boolean supportsTools() {
        return true;
    }

    /** Use the Responses API for agent requests (see {@link #useResponsesApi}). */
    public OpenAIClient withResponsesApi(boolean enabled) {
        this.useResponsesApi = enabled;
        return this;
    }

    @Override
    public AgentMessage.Reply chatWithTools(String systemPrompt, List<AgentMessage> messages,
                                            List<AgentTools.ToolSpec> tools) throws Exception {
        if (useResponsesApi) return responsesWithTools(systemPrompt, messages, tools);
        try {
            return chatCompletionsWithTools(systemPrompt, messages, tools);
        } catch (NeedsResponsesApiException e) {
            useResponsesApi = true;
            return responsesWithTools(systemPrompt, messages, tools);
        }
    }

    /** Thrown when Chat Completions rejects tools for this model and points to /responses. */
    private static final class NeedsResponsesApiException extends Exception {
        NeedsResponsesApiException(String message) { super(message); }
    }

    private AgentMessage.Reply chatCompletionsWithTools(String systemPrompt, List<AgentMessage> messages,
                                                        List<AgentTools.ToolSpec> tools) throws Exception {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_completion_tokens", 128000);
        com.google.gson.JsonArray msgs = new com.google.gson.JsonArray();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            com.google.gson.JsonObject sys = new com.google.gson.JsonObject();
            sys.addProperty("role", "system");
            sys.addProperty("content", systemPrompt);
            msgs.add(sys);
        }
        for (AgentMessage m : messages) {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            switch (m.role()) {
                case "tool" -> {
                    o.addProperty("role", "tool");
                    o.addProperty("tool_call_id", m.toolCallId());
                    o.addProperty("content", m.text());
                }
                case "assistant" -> {
                    o.addProperty("role", "assistant");
                    if (m.text() != null && !m.text().isEmpty()) o.addProperty("content", m.text());
                    else o.add("content", com.google.gson.JsonNull.INSTANCE);
                    if (!m.toolCalls().isEmpty()) {
                        com.google.gson.JsonArray calls = new com.google.gson.JsonArray();
                        for (AgentMessage.ToolCall tc : m.toolCalls()) {
                            com.google.gson.JsonObject call = new com.google.gson.JsonObject();
                            call.addProperty("id", tc.id());
                            call.addProperty("type", "function");
                            com.google.gson.JsonObject fn = new com.google.gson.JsonObject();
                            fn.addProperty("name", tc.name());
                            fn.addProperty("arguments", tc.argumentsJson());
                            call.add("function", fn);
                            calls.add(call);
                        }
                        o.add("tool_calls", calls);
                    }
                }
                default -> {
                    o.addProperty("role", m.role());
                    o.addProperty("content", m.text());
                }
            }
            msgs.add(o);
        }
        body.add("messages", msgs);
        com.google.gson.JsonArray toolArr = new com.google.gson.JsonArray();
        for (AgentTools.ToolSpec t : tools) {
            com.google.gson.JsonObject fn = new com.google.gson.JsonObject();
            fn.addProperty("name", t.name());
            fn.addProperty("description", t.description());
            fn.add("parameters", t.parameters());
            com.google.gson.JsonObject tool = new com.google.gson.JsonObject();
            tool.addProperty("type", "function");
            tool.add("function", fn);
            toolArr.add(tool);
        }
        if (!toolArr.isEmpty()) body.add("tools", toolArr);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/chat/completions"))
            .header("Content-Type", "application/json")
            .timeout(requestTimeout)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (apiKey != null && !apiKey.isEmpty()) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());

        String respBody = resp.body() == null ? "" : resp.body();
        String snippet = respBody.substring(0, Math.min(300, respBody.length()));
        if (resp.statusCode() != 200) {
            String lower = respBody.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("/v1/responses") || lower.contains("use /responses")) {
                throw new NeedsResponsesApiException(snippet);
            }
            if (lower.contains("does not support tools") || lower.contains("tools are not supported")
                    || lower.contains("tool use is not supported") || lower.contains("does not support function")) {
                throw new ToolsUnsupportedException(snippet);
            }
            throw new RuntimeException("HTTP " + resp.statusCode() + ": " + snippet);
        }
        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(respBody).getAsJsonObject();
        if (root.has("error")) throw new RuntimeException("Error: " + root.get("error"));
        com.google.gson.JsonArray choices = root.getAsJsonArray("choices");
        if (choices == null || choices.isEmpty()) throw new RuntimeException("Unexpected response: " + snippet);
        com.google.gson.JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
        String text = message.has("content") && message.get("content").isJsonPrimitive()
            ? message.get("content").getAsString() : "";
        List<AgentMessage.ToolCall> calls = new java.util.ArrayList<>();
        if (message.has("tool_calls") && message.get("tool_calls").isJsonArray()) {
            int n = 0;
            for (com.google.gson.JsonElement el : message.getAsJsonArray("tool_calls")) {
                com.google.gson.JsonObject call = el.getAsJsonObject();
                com.google.gson.JsonObject fn = call.getAsJsonObject("function");
                if (fn == null) continue;
                String id = call.has("id") && call.get("id").isJsonPrimitive()
                    ? call.get("id").getAsString() : "call_" + System.nanoTime() + "_" + (n++);
                com.google.gson.JsonElement args = fn.get("arguments");
                // Arguments are a JSON string per the spec; some servers send an object.
                String argsJson = args == null || args.isJsonNull() ? "{}"
                    : args.isJsonPrimitive() ? args.getAsString() : args.toString();
                calls.add(new AgentMessage.ToolCall(id, fn.get("name").getAsString(), argsJson));
            }
        }
        return new AgentMessage.Reply(text, calls);
    }

    /**
     * One agent step through the Responses API. The conversation is sent statelessly as
     * input items: messages, the model's function calls, and their outputs.
     */
    private AgentMessage.Reply responsesWithTools(String systemPrompt, List<AgentMessage> messages,
                                                  List<AgentTools.ToolSpec> tools) throws Exception {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("model", model);
        body.addProperty("store", false);
        if (systemPrompt != null && !systemPrompt.isEmpty()) body.addProperty("instructions", systemPrompt);
        com.google.gson.JsonArray input = new com.google.gson.JsonArray();
        for (AgentMessage m : messages) {
            switch (m.role()) {
                case "tool" -> {
                    com.google.gson.JsonObject out = new com.google.gson.JsonObject();
                    out.addProperty("type", "function_call_output");
                    out.addProperty("call_id", m.toolCallId());
                    out.addProperty("output", m.text() == null ? "" : m.text());
                    input.add(out);
                }
                case "assistant" -> {
                    if (m.text() != null && !m.text().isBlank()) {
                        com.google.gson.JsonObject msg = new com.google.gson.JsonObject();
                        msg.addProperty("role", "assistant");
                        msg.addProperty("content", m.text());
                        input.add(msg);
                    }
                    for (AgentMessage.ToolCall tc : m.toolCalls()) {
                        com.google.gson.JsonObject call = new com.google.gson.JsonObject();
                        call.addProperty("type", "function_call");
                        call.addProperty("call_id", tc.id());
                        call.addProperty("name", tc.name());
                        call.addProperty("arguments", tc.argumentsJson() == null ? "{}" : tc.argumentsJson());
                        input.add(call);
                    }
                }
                default -> {
                    com.google.gson.JsonObject msg = new com.google.gson.JsonObject();
                    msg.addProperty("role", m.role());
                    msg.addProperty("content", m.text() == null ? "" : m.text());
                    input.add(msg);
                }
            }
        }
        body.add("input", input);
        com.google.gson.JsonArray toolArr = new com.google.gson.JsonArray();
        for (AgentTools.ToolSpec t : tools) {
            com.google.gson.JsonObject tool = new com.google.gson.JsonObject();
            tool.addProperty("type", "function");
            tool.addProperty("name", t.name());
            tool.addProperty("description", t.description());
            tool.add("parameters", t.parameters());
            toolArr.add(tool);
        }
        if (!toolArr.isEmpty()) body.add("tools", toolArr);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/responses"))
            .header("Content-Type", "application/json")
            .timeout(requestTimeout)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (apiKey != null && !apiKey.isEmpty()) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
        String respBody = resp.body() == null ? "" : resp.body();
        String snippet = respBody.substring(0, Math.min(300, respBody.length()));
        if (resp.statusCode() != 200) {
            String lower = respBody.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("does not support tools") || lower.contains("tools are not supported")
                    || lower.contains("does not support function")) {
                throw new ToolsUnsupportedException(snippet);
            }
            throw new RuntimeException("HTTP " + resp.statusCode() + ": " + snippet);
        }
        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(respBody).getAsJsonObject();
        if (root.has("error") && !root.get("error").isJsonNull()) {
            throw new RuntimeException("Error: " + root.get("error"));
        }
        StringBuilder text = new StringBuilder();
        List<AgentMessage.ToolCall> calls = new java.util.ArrayList<>();
        com.google.gson.JsonArray output = root.has("output") && root.get("output").isJsonArray()
            ? root.getAsJsonArray("output") : new com.google.gson.JsonArray();
        for (com.google.gson.JsonElement el : output) {
            if (!el.isJsonObject()) continue;
            com.google.gson.JsonObject item = el.getAsJsonObject();
            String type = item.has("type") ? item.get("type").getAsString() : "";
            if ("message".equals(type) && item.has("content") && item.get("content").isJsonArray()) {
                for (com.google.gson.JsonElement c : item.getAsJsonArray("content")) {
                    com.google.gson.JsonObject part = c.getAsJsonObject();
                    if (part.has("text") && part.get("text").isJsonPrimitive()) {
                        if (text.length() > 0) text.append("\n");
                        text.append(part.get("text").getAsString());
                    }
                }
            } else if ("function_call".equals(type)) {
                String callId = item.has("call_id") ? item.get("call_id").getAsString()
                    : "call_" + System.nanoTime() + "_" + calls.size();
                String args = item.has("arguments") && item.get("arguments").isJsonPrimitive()
                    ? item.get("arguments").getAsString() : "{}";
                calls.add(new AgentMessage.ToolCall(callId, item.get("name").getAsString(), args));
            }
            // "reasoning" items are the model's private reasoning; nothing to show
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
