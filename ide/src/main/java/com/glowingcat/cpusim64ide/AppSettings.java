// SPDX-License-Identifier: Apache-2.0
package com.glowingcat.cpusim64ide;

import java.awt.Color;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class AppSettings {
    /** {@code ~/.config/glowingcat/cpusim64-settings.json}; a legacy {@code ~/.cpusim64-settings.json} is moved there. */
    private static Path settingsFile() {
        return com.glowingcat.aichat.ConfigPaths.file("cpusim64-settings.json", ".cpusim64-settings.json");
    }

    public String fontName = "Monospaced";
    public int fontSize = 14;

    public String licenseEmail = null;
    public String licenseKey = null;
    public Color consoleFg = new Color(0xBB, 0xBB, 0xBB);
    public Color consoleBg = new Color(0, 0, 0);
    public Color[] colors = {
        Color.BLACK,              // normal
        new Color(0, 0, 255),     // keyword
        new Color(255, 0, 255),   // directive
        new Color(128, 128, 128),   // comment
        new Color(255, 0, 0),   // string
        new Color(0xff, 0x94, 0),   // number
        new Color(0, 0xe5, 0xbe),   // register
        new Color(0, 255, 0),   // label
        new Color(128, 0, 255),   // condition
        new Color(139, 69, 19)    // punctuation/operators (brown)
    };
    public int debugMainDivider = -1;
    public int debugRegStackDivider = -1;
    public int[] debugRegColWidths = null;
    public int[] debugStackColWidths = null;
    public int debugWindowWidth = 1100;
    public int debugWindowHeight = 700;
    public int memWindowWidth = 350;
    public int memWindowHeight = 600;
    public int[] memColWidths = null;
    public double heapSizeMiB = 1.0;
    public double stackSizeKiB = 8.0;

    /**
     * The heap size in words to pass to a simulator: the Heap field (MiW) clamped
     * to what that simulator can use. The Java simulator keeps memory in one
     * {@code long[]}, so it is limited to {@link cloud.lesh.CPUSim64.Simulator#MAX_MEMORY_WORDS};
     * the native simulator has 64-bit memory and is limited to the computer's RAM / 8.
     */
    public long heapSizeWords(boolean nativeSimulator) {
        double words = heapSizeMiB * 1024 * 1024;
        long max = nativeSimulator ? physicalMemoryWords() : cloud.lesh.CPUSim64.Simulator.MAX_MEMORY_WORDS;
        if (!(words > 0)) return 0;
        return words >= max ? max : (long) words;
    }

    /** The computer's physical memory in 8-byte words (Java simulator limit if unknown). */
    public static long physicalMemoryWords() {
        try {
            var os = (com.sun.management.OperatingSystemMXBean)
                    java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            long bytes = os.getTotalMemorySize();
            if (bytes > 0) return bytes / 8;
        } catch (Throwable ignored) {
            // jdk.management not in the runtime, or not a HotSpot-style bean
        }
        return cloud.lesh.CPUSim64.Simulator.MAX_MEMORY_WORDS;
    }

    public int mainWindowWidth = 1024;
    public int mainWindowHeight = 768;
    public boolean aiPanelVisible = false;
    public int aiPanelWidth = 400;

    /** When true, Run/Debug/Trace launch the native cpusim64_native executable
     *  instead of the in-process Java Simulation. */
    public boolean useNativeSimulator = false;

    /** Most recent values of the toolbar's Args field (newest first, unique). */
    public List<String> argsHistory = new ArrayList<>();
    /** Most recent values of a compiler window's Options field, by compiler plug-in name. */
    public java.util.Map<String, List<String>> optionsHistory = new java.util.LinkedHashMap<>();
    /** Number of values kept in each history. */
    public static final int HISTORY_SIZE = 20;

    /** Adds {@code value} to the front of {@code history}: unique, at most {@link #HISTORY_SIZE}. */
    public static void remember(List<String> history, String value) {
        if (value == null) return;
        value = value.trim();
        if (value.isEmpty()) return;
        history.remove(value);
        history.add(0, value);
        while (history.size() > HISTORY_SIZE) history.remove(history.size() - 1);
    }

    public List<String> optionsHistoryFor(String compiler) {
        return optionsHistory.computeIfAbsent(compiler, k -> new ArrayList<>());
    }

    public void save() {
        try {
            StringBuilder sb = new StringBuilder("{\n");
            sb.append("  \"fontName\": \"").append(escape(fontName)).append("\",\n");
            sb.append("  \"fontSize\": ").append(fontSize).append(",\n");
            if (licenseEmail != null) sb.append("  \"licenseEmail\": \"").append(escape(licenseEmail)).append("\",\n");
            if (licenseKey != null) sb.append("  \"licenseKey\": \"").append(escape(licenseKey)).append("\",\n");
            sb.append("  \"consoleFg\": \"").append(colorToHex(consoleFg)).append("\",\n");
            sb.append("  \"consoleBg\": \"").append(colorToHex(consoleBg)).append("\",\n");
            sb.append("  \"colors\": [");
            for (int i = 0; i < colors.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append("\"").append(colorToHex(colors[i])).append("\"");
            }
            sb.append("],\n");
            sb.append("  \"debugMainDivider\": ").append(debugMainDivider).append(",\n");
            sb.append("  \"debugRegStackDivider\": ").append(debugRegStackDivider).append(",\n");
            sb.append("  \"debugWindowWidth\": ").append(debugWindowWidth).append(",\n");
            sb.append("  \"debugWindowHeight\": ").append(debugWindowHeight).append(",\n");
            sb.append("  \"memWindowWidth\": ").append(memWindowWidth).append(",\n");
            sb.append("  \"memWindowHeight\": ").append(memWindowHeight).append(",\n");
            if (memColWidths != null) {
                sb.append("  \"memColWidths\": [");
                for (int i = 0; i < memColWidths.length; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(memColWidths[i]);
                }
                sb.append("],\n");
            }
            if (debugRegColWidths != null) {
                sb.append("  \"debugRegColWidths\": [");
                for (int i = 0; i < debugRegColWidths.length; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(debugRegColWidths[i]);
                }
                sb.append("],\n");
            }
            if (debugStackColWidths != null) {
                sb.append("  \"debugStackColWidths\": [");
                for (int i = 0; i < debugStackColWidths.length; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(debugStackColWidths[i]);
                }
                sb.append("],\n");
            }
            sb.append("  \"heapSizeMiB\": ").append(heapSizeMiB).append(",\n");
            sb.append("  \"stackSizeKiB\": ").append(stackSizeKiB).append(",\n");
            sb.append("  \"mainWindowWidth\": ").append(mainWindowWidth).append(",\n");
            sb.append("  \"mainWindowHeight\": ").append(mainWindowHeight).append(",\n");
            sb.append("  \"aiPanelVisible\": ").append(aiPanelVisible).append(",\n");
            sb.append("  \"aiPanelWidth\": ").append(aiPanelWidth).append(",\n");
            sb.append("  \"useNativeSimulator\": ").append(useNativeSimulator).append(",\n");
            sb.append("  \"argsHistory\": ").append(cloud.lesh.CPUSim64.MiniJson.write(new ArrayList<Object>(argsHistory)).trim()).append(",\n");
            java.util.Map<String, Object> oh = new java.util.LinkedHashMap<>();
            for (var e : optionsHistory.entrySet()) if (!e.getValue().isEmpty()) oh.put(e.getKey(), new ArrayList<Object>(e.getValue()));
            sb.append("  \"optionsHistory\": ").append(cloud.lesh.CPUSim64.MiniJson.write(oh).trim().replace("\n", "\n  ")).append(",\n");
            sb.setLength(sb.length() - 2); // remove trailing comma+newline
            sb.append("\n}");
            com.glowingcat.aichat.ConfigPaths.writeString(settingsFile(), sb.toString());
        } catch (IOException e) {
            // silently ignore save errors
        }
    }

    public static AppSettings load() {
        AppSettings s = new AppSettings();
        try {
            Path settingsFile = settingsFile();
            if (!Files.exists(settingsFile)) return s;
            String json = Files.readString(settingsFile);

            String font = extractString(json, "fontName");
            if (font != null) s.fontName = font;

            Integer size = extractInt(json, "fontSize");
            if (size != null) s.fontSize = size;

            s.licenseEmail = extractString(json, "licenseEmail");
            s.licenseKey = extractString(json, "licenseKey");

            String cfg = extractString(json, "consoleFg");
            if (cfg != null) s.consoleFg = hexToColor(cfg);
            String cbg = extractString(json, "consoleBg");
            if (cbg != null) s.consoleBg = hexToColor(cbg);

            List<String> colorList = extractArray(json, "colors");
            if (colorList != null) {
                for (int i = 0; i < Math.min(colorList.size(), s.colors.length); i++) {
                    s.colors[i] = hexToColor(colorList.get(i));
                }
            }

            Integer dmd = extractInt(json, "debugMainDivider");
            if (dmd != null) s.debugMainDivider = dmd;
            Integer drsd = extractInt(json, "debugRegStackDivider");
            if (drsd != null) s.debugRegStackDivider = drsd;
            Integer dww = extractInt(json, "debugWindowWidth");
            if (dww != null) s.debugWindowWidth = dww;
            Integer dwh = extractInt(json, "debugWindowHeight");
            if (dwh != null) s.debugWindowHeight = dwh;

            Integer mww = extractInt(json, "memWindowWidth");
            if (mww != null) s.memWindowWidth = mww;
            Integer mwh = extractInt(json, "memWindowHeight");
            if (mwh != null) s.memWindowHeight = mwh;
            List<String> mcw = extractArray(json, "memColWidths");
            if (mcw != null) {
                s.memColWidths = new int[mcw.size()];
                for (int i = 0; i < mcw.size(); i++) s.memColWidths[i] = Integer.parseInt(mcw.get(i).trim());
            }

            List<String> rcw = extractArray(json, "debugRegColWidths");
            if (rcw != null) {
                s.debugRegColWidths = new int[rcw.size()];
                for (int i = 0; i < rcw.size(); i++) s.debugRegColWidths[i] = Integer.parseInt(rcw.get(i).trim());
            }
            List<String> scw = extractArray(json, "debugStackColWidths");
            if (scw != null) {
                s.debugStackColWidths = new int[scw.size()];
                for (int i = 0; i < scw.size(); i++) s.debugStackColWidths[i] = Integer.parseInt(scw.get(i).trim());
            }

            Integer hs = extractInt(json, "heapSize");
            if (hs != null) s.heapSizeMiB = hs / (1024.0 * 1024.0);
            Integer ss = extractInt(json, "stackSize");
            if (ss != null) s.stackSizeKiB = ss / 1024.0;
            Double hm = extractDouble(json, "heapSizeMiB");
            if (hm != null) s.heapSizeMiB = hm;
            Double sk = extractDouble(json, "stackSizeKiB");
            if (sk != null) s.stackSizeKiB = sk;

            Integer mnw = extractInt(json, "mainWindowWidth");
            if (mnw != null) s.mainWindowWidth = mnw;
            Integer mnh = extractInt(json, "mainWindowHeight");
            if (mnh != null) s.mainWindowHeight = mnh;
            Boolean apv = extractBoolean(json, "aiPanelVisible");
            if (apv != null) s.aiPanelVisible = apv;
            Integer apw = extractInt(json, "aiPanelWidth");
            if (apw != null) s.aiPanelWidth = apw;
            readHistories(json, s);
            Boolean uns = extractBoolean(json, "useNativeSimulator");
            if (uns != null) s.useNativeSimulator = uns;
        } catch (Exception e) {
            // return defaults on any parse error
        }
        return s;
    }

    /** Reads argsHistory and optionsHistory (strings may contain any character, so a real JSON parser is used). */
    private static void readHistories(String json, AppSettings s) {
        try {
            var root = cloud.lesh.CPUSim64.MiniJson.obj(cloud.lesh.CPUSim64.MiniJson.parse(json), "settings");
            for (Object o : cloud.lesh.CPUSim64.MiniJson.arr(root.get("argsHistory"), "argsHistory"))
                if (o instanceof String str && s.argsHistory.size() < HISTORY_SIZE) s.argsHistory.add(str);
            Object oh = root.get("optionsHistory");
            if (oh != null) {
                for (var e : cloud.lesh.CPUSim64.MiniJson.obj(oh, "optionsHistory").entrySet()) {
                    List<String> l = new ArrayList<>();
                    for (Object o : cloud.lesh.CPUSim64.MiniJson.arr(e.getValue(), "optionsHistory"))
                        if (o instanceof String str && l.size() < HISTORY_SIZE) l.add(str);
                    s.optionsHistory.put(e.getKey(), l);
                }
            }
        } catch (RuntimeException ignored) {
            // malformed or older settings file: no history
        }
    }

    private static String colorToHex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static Color hexToColor(String hex) {
        hex = hex.trim().replace("\"", "");
        return Color.decode(hex);
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String extractString(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static Integer extractInt(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)").matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private static Double extractDouble(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*([\\d.eE+-]+)").matcher(json);
        return m.find() ? Double.parseDouble(m.group(1)) : null;
    }

    private static Boolean extractBoolean(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(true|false)").matcher(json);
        return m.find() ? Boolean.parseBoolean(m.group(1)) : null;
    }

    private static List<String> extractArray(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[([^\\]]+)]").matcher(json);
        if (!m.find()) return null;
        String[] items = m.group(1).split(",");
        List<String> result = new ArrayList<>();
        for (String item : items) {
            result.add(item.trim().replace("\"", ""));
        }
        return result;
    }
}
