/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javax.swing.*;

/**
 * Isolates all JavaFX class references so that AIChatPanel can be loaded
 * even when JavaFX is not on the classpath. This class should only be
 * instantiated inside a try-catch for NoClassDefFoundError/ClassNotFoundException.
 */
class WebViewHelper {

    public final JFXPanel fxPanel;
    private volatile WebEngine webEngine;
    private volatile boolean ready = false;
    private Object jsBridge; // strong reference to prevent GC
    private Runnable onReady; // callback when WebView is initialized
    /** True once the last page passed to loadContent has finished loading. */
    private volatile boolean loaded = false;
    /**
     * Location of the page loadContent asked for ("*" for inline content). Loads of any
     * other page, such as the initial blank one, don't count as our page being loaded.
     */
    private volatile String expectedLocation;
    private volatile Runnable onLoaded; // called on the EDT after each page load

    WebViewHelper(Object bridge, Runnable onReady) {
        this.onReady = onReady;
        fxPanel = new JFXPanel();
        Platform.runLater(() -> {
            try {
                WebView webView = new WebView();
                webEngine = webView.getEngine();

                // Prevent the WebView from opening new windows (prevents lock-up on Linux)
                webEngine.setCreatePopupHandler(features -> null);

                webEngine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
                    if (newState == Worker.State.SUCCEEDED) {
                        netscape.javascript.JSObject win =
                            (netscape.javascript.JSObject) webEngine.executeScript("window");
                        win.setMember("chatBridge", bridge);
                        jsBridge = bridge;
                        ready = true;
                        String expected = expectedLocation;
                        if (expected != null && (expected.equals("*") || sameLocation(expected, webEngine.getLocation()))) {
                            loaded = true;
                            Runnable cb = onLoaded;
                            if (cb != null) SwingUtilities.invokeLater(cb);
                        }
                    }
                });

                Scene scene = new Scene(webView);
                fxPanel.setScene(scene);
                webEngine.loadContent("<html><body></body></html>");

                // Signal that webEngine is ready to accept content
                SwingUtilities.invokeLater(() -> {
                    if (this.onReady != null) this.onReady.run();
                });
            } catch (Throwable t) {
                // JavaFX initialization failed — caller will fall back
                SwingUtilities.invokeLater(() -> fxPanel.setVisible(false));
            }
        });
    }

    /** Compares two page locations by path, so "file:/x" and "file:///x" match. */
    private static boolean sameLocation(String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        try {
            java.net.URI ua = java.net.URI.create(a), ub = java.net.URI.create(b);
            return ua.getScheme() != null && ua.getScheme().equalsIgnoreCase(ub.getScheme())
                && ua.getPath() != null && ua.getPath().equals(ub.getPath());
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isReady() {
        return webEngine != null;
    }

    private java.io.File tempHtmlFile;

    /** Sets a callback run on the EDT each time a page finishes loading. */
    public void setOnLoaded(Runnable callback) {
        this.onLoaded = callback;
    }

    /** True when the most recently requested page has finished loading. */
    public boolean isLoaded() {
        return loaded;
    }

    /** Runs JavaScript in the loaded page (on the JavaFX thread). Errors are ignored. */
    public void runScript(String script) {
        if (webEngine == null) return;
        Platform.runLater(() -> {
            try {
                webEngine.executeScript(script);
            } catch (Exception ignored) {
                // A script error must never propagate into the WebView
            }
        });
    }

    /**
     * Loads a full page. Returns false (and does nothing) if the WebView isn't created yet;
     * the owner renders again from the onReady callback once it is.
     */
    public boolean loadContent(String html) {
        if (webEngine == null) return false;
        loaded = false;
        Platform.runLater(() -> {
            try {
                // Write to temp file and load via URL for proper UTF-8 encoding.
                // loadContent(String) has JavaFX bugs with non-BMP characters (emoji)
                // even when encoded as HTML entities — file-based loading avoids this.
                if (tempHtmlFile == null) {
                    tempHtmlFile = java.io.File.createTempFile("pp-aichat-", ".html");
                    tempHtmlFile.deleteOnExit();
                }
                java.nio.file.Files.writeString(tempHtmlFile.toPath(), html,
                        java.nio.charset.StandardCharsets.UTF_8);
                String uri = tempHtmlFile.toURI().toString();
                expectedLocation = uri;
                webEngine.load(uri);
            } catch (java.io.IOException e) {
                // Fallback to loadContent if file write fails
                expectedLocation = "*";
                webEngine.loadContent(html, "text/html");
            }
        });
        return true;
    }

    /**
     * Copies the current WebView selection to the system clipboard as HTML plus plain text.
     *
     * @return true if a selection existed and was copied
     */
    public boolean copySelectionToClipboard() {
        if (webEngine == null) return false;
        java.util.concurrent.CompletableFuture<Object> future = new java.util.concurrent.CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                future.complete(webEngine.executeScript(RichTextSelection.SELECTION_SCRIPT));
            } catch (Exception ex) {
                future.complete(null);
            }
        });
        try {
            RichTextSelection sel = RichTextSelection.fromScriptResult(future.get(2, java.util.concurrent.TimeUnit.SECONDS));
            if (sel == null) return false;
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
