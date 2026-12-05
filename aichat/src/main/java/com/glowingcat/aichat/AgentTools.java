/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Tools the AI can call in agent mode: web search and fetch, file listing, reading and
 * writing, and shell commands.
 * <p>
 * File tools and commands are confined to a working folder chosen by the user. Paths
 * that resolve outside it (including through symbolic links) are refused, and folders
 * holding secrets (~/.config/glowingcat, ~/.ssh, ~/.aws, ~/.gnupg, keychains) are always
 * refused. Writing files and running commands require the user's approval, which the
 * caller handles via {@link ToolSpec#needsApproval()}.
 */
public class AgentTools {

    /** A tool definition sent to the model. */
    public record ToolSpec(String name, String description, JsonObject parameters, boolean needsApproval) {}

    public static final String WEB_SEARCH = "web_search";
    public static final String WEB_FETCH = "web_fetch";
    public static final String LIST_DIRECTORY = "list_directory";
    public static final String READ_FILE = "read_file";
    public static final String WRITE_FILE = "write_file";
    public static final String RUN_COMMAND = "run_command";

    private static final int MAX_READ_CHARS = 60_000;
    private static final int MAX_FETCH_CHARS = 30_000;
    private static final int MAX_FETCH_BYTES = 3 * 1024 * 1024;
    private static final int MAX_COMMAND_OUTPUT_CHARS = 20_000;
    private static final int MAX_LIST_ENTRIES = 500;
    private static final long COMMAND_TIMEOUT_SECONDS = 120;

    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(20))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    private final Path workingDir;
    private final VendorRegistry.SearchProviderInfo searchProvider;
    private final String searchApiKey;

    /**
     * @param workingDir     the folder file tools and commands are confined to; null disables them
     * @param searchProvider the web search provider, or null to disable web search
     * @param searchApiKey   the provider's API key; blank disables web search
     */
    public AgentTools(Path workingDir, VendorRegistry.SearchProviderInfo searchProvider, String searchApiKey) {
        this.workingDir = workingDir;
        this.searchProvider = searchProvider;
        this.searchApiKey = searchApiKey;
    }

    /** Builds the tools from the AI preferences and the current working folder. */
    public static AgentTools fromPreferences(AIChatPreferences prefs, Path workingDir) {
        VendorRegistry.SearchProviderInfo provider = VendorRegistry.getSearchProvider(prefs.getWebSearchProvider());
        String key = provider != null ? prefs.getWebSearchApiKey(provider.name()) : null;
        return new AgentTools(workingDir, provider, key);
    }

    public boolean webSearchEnabled() {
        return searchProvider != null && searchApiKey != null && !searchApiKey.isBlank();
    }

    public Path getWorkingDir() {
        return workingDir;
    }

    /** The tools available with the current settings. */
    public List<ToolSpec> specs() {
        List<ToolSpec> specs = new ArrayList<>();
        if (webSearchEnabled()) {
            specs.add(new ToolSpec(WEB_SEARCH,
                "Search the web (" + searchProvider.name() + "). Returns titles, URLs and snippets of the top results.",
                schema(new String[][]{{"query", "string", "The search query"}}, "query"), false));
        }
        specs.add(new ToolSpec(WEB_FETCH,
            "Fetch a web page (http or https URL) and return its text content.",
            schema(new String[][]{{"url", "string", "The URL to fetch"}}, "url"), false));
        if (workingDir != null) {
            specs.add(new ToolSpec(LIST_DIRECTORY,
                "List the files and folders in a directory inside the working folder.",
                schema(new String[][]{{"path", "string", "Directory path relative to the working folder; empty for the working folder itself"}}), false));
            specs.add(new ToolSpec(READ_FILE,
                "Read a text file inside the working folder.",
                schema(new String[][]{{"path", "string", "File path relative to the working folder"}}, "path"), false));
            specs.add(new ToolSpec(WRITE_FILE,
                "Create or overwrite a text file inside the working folder with the given content. "
                    + "The user must approve each write.",
                schema(new String[][]{{"path", "string", "File path relative to the working folder"},
                    {"content", "string", "The complete new file content"}}, "path", "content"), true));
            specs.add(new ToolSpec(RUN_COMMAND,
                "Run a shell command in the working folder and return its output and exit code. "
                    + "The user must approve each command. Times out after " + COMMAND_TIMEOUT_SECONDS + " seconds.",
                schema(new String[][]{{"command", "string", "The shell command to run"}}, "command"), true));
        }
        return specs;
    }

    /** Whether the named tool needs the user's approval before it runs. */
    public static boolean needsApproval(String toolName) {
        return WRITE_FILE.equals(toolName) || RUN_COMMAND.equals(toolName);
    }

    /**
     * Runs a tool and returns the text result for the model. Errors are returned as
     * "Error: ..." text rather than thrown, so the model can react to them.
     */
    public String execute(String name, String argumentsJson) {
        JsonObject args;
        try {
            JsonElement el = JsonParser.parseString(argumentsJson == null || argumentsJson.isBlank() ? "{}" : argumentsJson);
            args = el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return "Error: tool arguments are not valid JSON: " + e.getMessage();
        }
        try {
            return switch (name) {
                case WEB_SEARCH -> webSearch(str(args, "query"));
                case WEB_FETCH -> webFetch(str(args, "url"));
                case LIST_DIRECTORY -> listDirectory(str(args, "path"));
                case READ_FILE -> readFile(str(args, "path"));
                case WRITE_FILE -> writeFile(str(args, "path"), str(args, "content"));
                case RUN_COMMAND -> runCommand(str(args, "command"));
                default -> "Error: unknown tool '" + name + "'";
            };
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Error: cancelled";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    /** Short, human-readable summary of a call's arguments for the tool card. */
    public static String describeArguments(String name, String argumentsJson) {
        try {
            JsonObject args = JsonParser.parseString(argumentsJson).getAsJsonObject();
            if (WRITE_FILE.equals(name)) {
                String content = str(args, "content");
                return str(args, "path") + "\n\n" + (content.length() > 4000 ? content.substring(0, 4000) + "\n…" : content);
            }
            if (args.size() == 1) {
                JsonElement only = args.entrySet().iterator().next().getValue();
                return only.isJsonPrimitive() ? only.getAsString() : only.toString();
            }
            return new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(args);
        } catch (Exception e) {
            return argumentsJson == null ? "" : argumentsJson;
        }
    }

    // ---- Web -------------------------------------------------------------------------

    private String webSearch(String query) throws Exception {
        if (!webSearchEnabled()) return "Error: web search is not configured (AI Settings > Web Search).";
        if (query.isBlank()) return "Error: query is empty";
        String type = searchProvider.type() == null ? "" : searchProvider.type().toLowerCase(Locale.ROOT);
        HttpResponse<String> resp;
        if ("tavily".equals(type)) {
            JsonObject body = new JsonObject();
            body.addProperty("query", query);
            body.addProperty("max_results", 5);
            HttpRequest req = HttpRequest.newBuilder(URI.create(searchProvider.endpoint()))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + searchApiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)))
                .build();
            resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        } else if ("brave".equals(type)) {
            String url = searchProvider.endpoint() + "?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&count=5";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .header("X-Subscription-Token", searchApiKey)
                .GET()
                .build();
            resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        } else {
            return "Error: unsupported search provider type '" + searchProvider.type() + "'";
        }
        if (resp.statusCode() != 200) {
            return "Error: " + searchProvider.name() + " returned HTTP " + resp.statusCode() + ": "
                + truncate(resp.body(), 300);
        }
        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
        JsonArray results = "tavily".equals(type)
            ? arr(root, "results")
            : (root.has("web") ? arr(root.getAsJsonObject("web"), "results") : new JsonArray());
        StringBuilder sb = new StringBuilder();
        for (JsonElement el : results) {
            if (!el.isJsonObject()) continue;
            JsonObject r = el.getAsJsonObject();
            String snippet = "tavily".equals(type) ? str(r, "content") : str(r, "description");
            sb.append(stripTags(str(r, "title"))).append('\n')
              .append(str(r, "url")).append('\n')
              .append(stripTags(snippet)).append("\n\n");
        }
        return sb.length() == 0 ? "No results." : sb.toString().trim();
    }

    private String webFetch(String url) throws Exception {
        URI uri = URI.create(url.trim());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) return "Error: only http and https URLs can be fetched";
        HttpRequest req = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(30))
            .header("User-Agent", "Mozilla/5.0 (GlowingCat AI Chat)")
            .header("Accept", "text/html,text/plain,application/json;q=0.9,*/*;q=0.5")
            .GET()
            .build();
        HttpResponse<InputStream> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
        byte[] data;
        try (InputStream in = resp.body()) {
            data = readLimited(in, MAX_FETCH_BYTES);
        }
        String contentType = resp.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
        if (resp.statusCode() >= 400) {
            return "Error: HTTP " + resp.statusCode() + " fetching " + url;
        }
        if (!contentType.isEmpty() && !contentType.startsWith("text/") && !contentType.contains("json")
                && !contentType.contains("xml") && !contentType.contains("javascript")) {
            return "Error: " + url + " is not a text page (" + contentType + ")";
        }
        String text = new String(data, StandardCharsets.UTF_8);
        if (contentType.contains("html") || text.regionMatches(true, 0, "<!doctype html", 0, 14)) {
            text = htmlToText(text);
        }
        return truncate(text, MAX_FETCH_CHARS);
    }

    // ---- Files ------------------------------------------------------------------------

    private String listDirectory(String path) throws IOException {
        Path dir = resolveInside(path.isBlank() ? "." : path);
        if (!Files.isDirectory(dir)) return "Error: not a directory: " + path;
        StringBuilder sb = new StringBuilder();
        int count = 0;
        try (Stream<Path> entries = Files.list(dir)) {
            for (Path p : (Iterable<Path>) entries.sorted()::iterator) {
                if (++count > MAX_LIST_ENTRIES) {
                    sb.append("… (more entries not shown)\n");
                    break;
                }
                boolean isDir = Files.isDirectory(p);
                sb.append(isDir ? "[dir] " : "").append(p.getFileName());
                if (!isDir) {
                    try { sb.append("  (").append(Files.size(p)).append(" bytes)"); } catch (IOException ignored) {}
                }
                sb.append('\n');
            }
        }
        return sb.length() == 0 ? "(empty directory)" : sb.toString().trim();
    }

    private String readFile(String path) throws IOException {
        Path file = resolveInside(path);
        if (!Files.isRegularFile(file)) return "Error: not a file: " + path;
        byte[] data = Files.readAllBytes(file);
        for (int i = 0; i < Math.min(data.length, 8000); i++) {
            if (data[i] == 0) return "Error: " + path + " looks like a binary file";
        }
        String text = new String(data, StandardCharsets.UTF_8);
        if (text.length() > MAX_READ_CHARS) {
            return text.substring(0, MAX_READ_CHARS) + "\n\n[TRUNCATED: file has " + text.length()
                + " characters; only the first " + MAX_READ_CHARS + " are shown]";
        }
        return text;
    }

    private String writeFile(String path, String content) throws IOException {
        if (path.isBlank()) return "Error: path is empty";
        Path file = resolveInside(path);
        if (Files.isDirectory(file)) return "Error: " + path + " is a directory";
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        boolean existed = Files.exists(file);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return (existed ? "Overwrote " : "Created ") + workingDir.toRealPath().relativize(file) + " ("
            + content.getBytes(StandardCharsets.UTF_8).length + " bytes)";
    }

    // ---- Commands ---------------------------------------------------------------------

    private String runCommand(String command) throws Exception {
        if (workingDir == null) return "Error: no working folder is set";
        if (command.isBlank()) return "Error: command is empty";
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        List<String> cmd = new ArrayList<>();
        if (windows) {
            cmd.add("cmd.exe"); cmd.add("/c");
        } else {
            String shell = System.getenv("SHELL");
            cmd.add(shell != null && !shell.isBlank() ? shell : "/bin/sh");
            cmd.add("-c");
        }
        cmd.add(command);
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(workingDir.toFile()).redirectErrorStream(true);
        pb.redirectInput(ProcessBuilder.Redirect.from(windows ? new java.io.File("NUL") : new java.io.File("/dev/null")));
        Process proc = pb.start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> {
            try (InputStream in = proc.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    synchronized (out) {
                        if (out.size() < MAX_COMMAND_OUTPUT_CHARS * 4) out.write(buf, 0, n);
                    }
                }
            } catch (IOException ignored) {
            }
        }, "agent-command-output");
        reader.setDaemon(true);
        reader.start();
        boolean finished;
        try {
            finished = proc.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            killTree(proc);
            throw e;
        }
        if (!finished) killTree(proc);
        reader.join(2000);
        String output;
        synchronized (out) {
            output = out.toString(StandardCharsets.UTF_8);
        }
        output = truncate(output, MAX_COMMAND_OUTPUT_CHARS);
        if (!finished) return output + "\n[timed out after " + COMMAND_TIMEOUT_SECONDS + " seconds; process killed]";
        return (output.isBlank() ? "(no output)" : output) + "\n[exit code " + proc.exitValue() + "]";
    }

    private static void killTree(Process proc) {
        proc.descendants().forEach(ProcessHandle::destroyForcibly);
        proc.destroyForcibly();
    }

    // ---- Path confinement -------------------------------------------------------------

    /**
     * Resolves a path against the working folder and checks it stays inside, following
     * symbolic links of the part that exists. Also refuses folders that hold secrets.
     */
    Path resolveInside(String path) throws IOException {
        if (workingDir == null) throw new IOException("no working folder is set (use Set Directory in the AI Chat)");
        Path root = workingDir.toRealPath();
        Path p = Paths.get(path);
        Path target = (p.isAbsolute() ? p : root.resolve(p)).normalize();

        // Resolve symlinks on the deepest part of the path that exists.
        Path existing = target;
        Path rest = Paths.get("");
        while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
            Path name = existing.getFileName();
            rest = name == null ? rest : (rest.toString().isEmpty() ? name : name.resolve(rest));
            existing = existing.getParent();
        }
        Path real = existing == null ? target : existing.toRealPath();
        if (!rest.toString().isEmpty()) real = real.resolve(rest).normalize();

        if (!real.startsWith(root)) {
            throw new IOException(path + " is outside the working folder " + root);
        }
        for (Path blocked : blockedFolders()) {
            if (real.startsWith(blocked)) throw new IOException(path + " is in a protected folder");
        }
        return real;
    }

    private static List<Path> blockedFolders() {
        Path home = Paths.get(System.getProperty("user.home"));
        List<Path> list = new ArrayList<>();
        for (String rel : new String[]{".config/glowingcat", ".ssh", ".aws", ".gnupg", "Library/Keychains"}) {
            Path p = home.resolve(rel);
            try {
                list.add(Files.exists(p) ? p.toRealPath() : p.normalize());
            } catch (IOException e) {
                list.add(p.normalize());
            }
        }
        return list;
    }

    // ---- Helpers ----------------------------------------------------------------------

    private static JsonObject schema(String[][] props, String... required) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        JsonObject properties = new JsonObject();
        for (String[] p : props) {
            JsonObject prop = new JsonObject();
            prop.addProperty("type", p[1]);
            prop.addProperty("description", p[2]);
            properties.add(p[0], prop);
        }
        schema.add("properties", properties);
        JsonArray req = new JsonArray();
        for (String r : required) req.add(r);
        schema.add("required", req);
        return schema;
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) return "";
        return e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    private static JsonArray arr(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "\n…[truncated, " + s.length() + " characters total]";
    }

    private static byte[] readLimited(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0 && out.size() < max) {
            out.write(buf, 0, Math.min(n, max - out.size()));
        }
        return out.toByteArray();
    }

    private static String stripTags(String s) {
        return s == null ? "" : decodeEntities(s.replaceAll("<[^>]+>", ""));
    }

    /** Rough HTML-to-text: drops scripts, styles and tags, keeps block breaks. */
    static String htmlToText(String html) {
        String s = html.replaceAll("(?is)<(script|style|noscript|svg|head)\\b.*?</\\1>", " ");
        s = s.replaceAll("(?is)<!--.*?-->", " ");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</(p|div|li|h[1-6]|tr|section|article|header|footer|pre|blockquote)>", "\n");
        s = s.replaceAll("(?i)<li\\b[^>]*>", "\n- ");
        s = s.replaceAll("<[^>]+>", "");
        s = decodeEntities(s);
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        s = s.replaceAll(" *\\n *", "\n").replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    private static String decodeEntities(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);").matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String e = m.group(1);
            String rep;
            try {
                if (e.startsWith("#x") || e.startsWith("#X")) rep = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                else if (e.startsWith("#")) rep = new String(Character.toChars(Integer.parseInt(e.substring(1))));
                else rep = switch (e) {
                    case "amp" -> "&"; case "lt" -> "<"; case "gt" -> ">"; case "quot" -> "\"";
                    case "apos" -> "'"; case "nbsp" -> " "; case "mdash" -> "—"; case "ndash" -> "–";
                    case "hellip" -> "…"; case "copy" -> "©"; case "rsquo" -> "’"; case "lsquo" -> "‘";
                    case "rdquo" -> "”"; case "ldquo" -> "“";
                    default -> m.group(0);
                };
            } catch (Exception ex) {
                rep = m.group(0);
            }
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
