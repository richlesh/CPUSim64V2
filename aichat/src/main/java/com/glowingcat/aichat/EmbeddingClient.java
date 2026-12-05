/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.*;

/**
 * Client for calling OpenAI-compatible embedding APIs.
 * Supports batching multiple inputs in a single request.
 *
 * <p>If the server reports that the configured embedding model doesn't exist, the client
 * asks the same server for its model list and switches to a known embedding model it has
 * (for example {@code nomic-embed-text} on Ollama). Documents are never sent anywhere other
 * than the configured endpoint.
 */
public class EmbeddingClient {

    private final String baseUrl;
    private final String apiKey;
    private volatile String model;
    /** Set once a replacement model has been looked up, so the lookup happens at most once. */
    private volatile boolean fallbackTried = false;

    /**
     * Embedding models to try when the configured one is missing, best retrieval quality
     * first (roughly by MTEB scores). Matched against the server's model ids by prefix, so
     * "nomic-embed-text" also matches "nomic-embed-text:latest" (Ollama's naming).
     */
    private static final List<String> KNOWN_EMBEDDING_MODELS = List.of(
        "qwen3-embedding",          // Qwen3-Embedding 0.6B-8B, top open model on MTEB
        "text-embedding-3-large",   // OpenAI
        "text-embedding-004",       // Google Gemini
        "embeddinggemma",           // Google, strongest under 1B parameters
        "mxbai-embed-large",        // mixedbread.ai
        "bge-m3",                   // BAAI, multilingual
        "nomic-embed-text",         // Nomic
        "text-embedding-3-small",   // OpenAI
        "snowflake-arctic-embed",   // Snowflake
        "all-minilm");              // MiniLM-L6, smallest and weakest

    /** Default embedding models per vendor. */
    public static String defaultModel(String vendor) {
        VendorRegistry.VendorInfo info = VendorRegistry.getVendor(vendor);
        if (info != null && info.embeddingModel() != null) {
            return info.embeddingModel();
        }
        return "text-embedding-3-small";
    }

    /** Returns true if the vendor supports embeddings. */
    public static boolean supportsEmbeddings(String vendor) {
        if ("Generic".equals(vendor)) {
            // Check the Generic vendor's YAML config for Embedding section
            GenericVendorConfig config = new GenericVendorConfig();
            config.load();
            return config.hasEmbeddingConfig();
        }
        VendorRegistry.VendorInfo info = VendorRegistry.getVendor(vendor);
        return info != null && info.supportsEmbeddings();
    }

    public EmbeddingClient(String baseUrl, String apiKey, String model) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
    }

    /**
     * Create an EmbeddingClient from AIChatPreferences.
     * Returns null if the vendor doesn't support embeddings.
     */
    public static EmbeddingClient fromPreferences(AIChatPreferences prefs) {
        String vendor = prefs.getLlmVendor();
        if (!supportsEmbeddings(vendor)) return null;

        // Handle Generic vendor — use its YAML-configured embedding endpoint
        if ("Generic".equals(vendor)) {
            GenericVendorConfig config = new GenericVendorConfig();
            config.load();
            if (!config.hasEmbeddingConfig()) return null;
            String uri = config.getEmbeddingUri();
            // Strip trailing path to get base URL for EmbeddingClient
            // The URI in config is the full embeddings endpoint
            String baseUrl = uri.endsWith("/embeddings")
                ? uri.substring(0, uri.length() - "/embeddings".length())
                : uri;
            return new EmbeddingClient(baseUrl, prefs.getLlmApiKey(), config.getEmbeddingModel());
        }

        VendorRegistry.VendorInfo info = VendorRegistry.getVendor(vendor);
        String baseUrl;

        if ("Generic OpenAI API".equals(vendor)) {
            String ep = prefs.getLlmEndpoint();
            if (ep == null || ep.isBlank()) return null;
            if (ep.endsWith("/")) ep = ep.substring(0, ep.length() - 1);
            baseUrl = ep;
        } else if (info != null && !info.baseUrl().isEmpty()) {
            baseUrl = info.baseUrl();
        } else {
            baseUrl = "https://api.openai.com/v1";
        }

        return new EmbeddingClient(baseUrl, prefs.getLlmApiKey(), defaultModel(vendor));
    }

    /**
     * Embed a single text input.
     */
    public float[] embed(String text) throws Exception {
        List<float[]> results = embedBatch(List.of(text));
        return results.isEmpty() ? new float[0] : results.get(0);
    }

    /**
     * Embed a batch of text inputs in a single API call.
     * Returns a list of embedding vectors in the same order as inputs.
     */
    public List<float[]> embedBatch(List<String> texts) throws Exception {
        try {
            return requestEmbeddings(texts, model);
        } catch (ModelNotFoundException e) {
            String replacement = findFallbackModel(e.model);
            if (replacement == null) {
                throw new RuntimeException("Embedding model '" + e.model + "' not found at " + baseUrl
                    + " and the server lists no other embedding model: " + e.getMessage(), e);
            }
            model = replacement;
            return requestEmbeddings(texts, replacement);
        }
    }

    /** The embedding model in use (the configured one, or the fallback if it was missing). */
    public String getModel() {
        return model;
    }

    /** Thrown when the server says the requested embedding model doesn't exist. */
    private static final class ModelNotFoundException extends Exception {
        final String model;
        ModelNotFoundException(String model, String message) {
            super(message);
            this.model = model;
        }
    }

    private List<float[]> requestEmbeddings(List<String> texts, String model) throws Exception {
        // Build JSON request body
        StringBuilder body = new StringBuilder();
        body.append("{\"model\":\"").append(model).append("\",\"input\":[");
        for (int i = 0; i < texts.size(); i++) {
            if (i > 0) body.append(",");
            body.append(jsonString(texts.get(i)));
        }
        body.append("]}");

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/embeddings"))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(60))
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));

        if (apiKey != null && !apiKey.isEmpty()) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        }

        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());

        if (resp.statusCode() != 200) {
            String snippet = resp.body().substring(0, Math.min(200, resp.body().length()));
            if (isModelNotFound(resp.statusCode(), resp.body())) {
                throw new ModelNotFoundException(model,
                    "Embedding API error " + resp.statusCode() + ": " + snippet);
            }
            throw new RuntimeException("Embedding API error " + resp.statusCode() + ": " + snippet);
        }

        return parseEmbeddingResponse(resp.body());
    }

    /**
     * Whether an error response means the model doesn't exist. Ollama answers 404
     * "model '...' not found"; OpenAI-compatible servers use 404 or 400 with
     * "model_not_found" / "does not exist".
     */
    private static boolean isModelNotFound(int status, String body) {
        String b = body == null ? "" : body.toLowerCase(java.util.Locale.ROOT);
        if (b.contains("model_not_found")) return true;
        boolean mentionsModel = b.contains("model");
        boolean notFound = b.contains("not found") || b.contains("does not exist") || b.contains("unknown model");
        return (status == 404 || status == 400) && mentionsModel && notFound;
    }

    /**
     * Asks the same server for its models ({@code GET <baseUrl>/models}) and returns the
     * first known embedding model it has, else any model whose id contains "embed".
     * Returns null if none is found or the list can't be fetched. Only tried once per client.
     */
    private synchronized String findFallbackModel(String missing) {
        if (fallbackTried) {
            // Another call already switched models; use that one if it differs.
            return missing.equals(model) ? null : model;
        }
        fallbackTried = true;
        List<String> ids;
        try {
            ids = listModelIds();
        } catch (Exception e) {
            return null;
        }
        for (String known : KNOWN_EMBEDDING_MODELS) {
            for (String id : ids) {
                if (!id.equals(missing) && (id.equals(known) || id.startsWith(known + ":"))) return id;
            }
        }
        for (String id : ids) {
            if (!id.equals(missing) && id.toLowerCase(java.util.Locale.ROOT).contains("embed")) return id;
        }
        return null;
    }

    /** Model ids from the OpenAI-compatible {@code /models} endpoint ({"data":[{"id":...}]}). */
    private List<String> listModelIds() throws Exception {
        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/models"))
            .timeout(Duration.ofSeconds(30))
            .GET();
        if (apiKey != null && !apiKey.isEmpty()) {
            reqBuilder.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<String> resp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build()
            .send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) return List.of();
        List<String> ids = new ArrayList<>();
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(resp.body());
        while (m.find()) ids.add(m.group(1));
        return ids;
    }

    /**
     * Parse the embedding response JSON to extract float[] vectors.
     * Response format: {"data": [{"embedding": [0.1, 0.2, ...], "index": 0}, ...]}
     */
    private List<float[]> parseEmbeddingResponse(String json) {
        List<float[]> results = new ArrayList<>();
        // Find each "embedding" array
        Pattern embPat = Pattern.compile("\"embedding\"\\s*:\\s*\\[([^\\]]+)]");
        Matcher m = embPat.matcher(json);
        while (m.find()) {
            String[] nums = m.group(1).split(",");
            float[] vec = new float[nums.length];
            for (int i = 0; i < nums.length; i++) {
                vec[i] = Float.parseFloat(nums[i].trim());
            }
            results.add(vec);
        }
        return results;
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
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append("\"");
        return sb.toString();
    }
}
