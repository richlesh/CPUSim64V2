/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * AI Chat panel that provides LLM-powered markdown writing assistance.
 * Renders conversation as HTML in a JavaFX WebView with full markdown support
 * (tables, math, code highlighting). Falls back to a basic Swing renderer
 * when WebView is unavailable.
 *
 * Use {@link #builder()} to construct instances.
 */
public class AIChatPanel extends JPanel {

    private final JTextArea inputArea;
    private final JButton sendBtn;
    private final DocumentEditor editor;
	private final String contentType;
    private final AIChatPreferences aiPreferences;
    private ChatColors chatColors;
    private final List<Map<String, String>> messages = new ArrayList<>();
    private final List<ChatMessage> chatMessages = new ArrayList<>();
    /** Show/Hide state of code blocks, keyed by "message:block", so it survives re-rendering the chat. */
    private final java.util.Map<String, Boolean> codeBlockExpanded = new java.util.HashMap<>();
    private final String systemPrompt;
    private final Parser mdParser;
    private final HtmlRenderer mdRenderer;
    private final String humanIconDataUri;
    private final String aiIconDataUri;
    private final String humanIconFallbackUrl;
    private final String aiIconFallbackUrl;

    // WebView rendering (loaded via WebViewHelper to avoid class-loading JavaFX when unavailable)
    private Object webViewHelper; // WebViewHelper instance
    private boolean useWebView = false;
    // Strong reference to prevent GC of the JavaScript bridge object
    private ChatBridge chatBridge;
    // Status bar for showing document/system prompt sizes
    private JLabel statusBar;
    private Runnable statusUpdater;
    /** Bytes of RAG-retrieved chunks attached to the most recent request. */
    private int lastRagBytes;

    private static int utf8Bytes(String s) {
        return s == null ? 0 : s.getBytes(StandardCharsets.UTF_8).length;
    }

    // Fallback rendering
    private JPanel fallbackChatPanel;
    private JScrollPane fallbackScroll;

    private volatile Thread currentThread;
    private boolean pulsing = false;
    private int promptCount = 0;
    private LLMClient llmClient;
    private Runnable promptNagCallback;
    private boolean darkMode = false;
    private final List<ContextProvider> contextProviders;
    private final DocumentRetriever retriever;

    /** Internal chat message record. */
    private static class ChatMessage {
        final String role; // "user" or "assistant"
        final String markdown;
        String copyContent; // if set, copy button copies this instead of markdown
        boolean accepted; // for code approval messages
        boolean rejected;
        boolean isApproval; // whether this contains a document replacement

        ChatMessage(String role, String markdown) {
            this.role = role;
            this.markdown = markdown;
        }
    }

    /** A labeled supplier of additional context text for the LLM. */
    private record ContextProvider(String label, java.util.function.Supplier<String> supplier) {}

    /**
     * Create a builder for constructing an AIChatPanel.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for AIChatPanel.
     */
    public static class Builder {
        private DocumentEditor editor;
		private String contentType;
        private AIChatPreferences preferences;
        private ChatColors chatColors;
        private LLMClient llmClient;
        private Runnable onPromptNag;
        private DocumentRetriever documentRetriever;
        private final List<ContextProvider> contextProviders = new ArrayList<>();
        private final List<String> systemPromptDocIndexPaths = new ArrayList<>();
        private String systemPromptOverride;

        private Builder() { contentType = "text"; }

        /** Set the document editor (required). */
        public Builder editor(DocumentEditor editor) {
            this.editor = editor;
            return this;
        }

		/** Set the type of the context in the editor. */
		public Builder contentType(String type) {
			this.contentType = type;
			return this;
		}
		
        /**
         * Replace the bundled base system prompt (/system_prompt.md) with the given
         * text, e.g. the prompt supplied by a compiler plugin (optional).
         */
        public Builder systemPrompt(String prompt) {
            this.systemPromptOverride = prompt;
            return this;
        }

        /** Set the AI chat preferences (required). */
        public Builder preferences(AIChatPreferences preferences) {
            this.preferences = preferences;
            return this;
        }

        /** Set the chat bubble colors (optional; falls back to AIChatPreferences defaults). */
        public Builder chatColors(ChatColors chatColors) {
            this.chatColors = chatColors;
            return this;
        }

        /** Set the LLM client (optional; will use LLMClientFactory if not set). */
        public Builder llmClient(LLMClient llmClient) {
            this.llmClient = llmClient;
            return this;
        }

        /** Set a callback invoked every N prompts for nag/licensing (optional). */
        public Builder onPromptNag(Runnable onPromptNag) {
            this.onPromptNag = onPromptNag;
            return this;
        }

        /**
         * Set the document retriever for RAG-based context (optional).
         * If not set, no RAG retrieval will be performed.
         *
         * @param retriever a configured DocumentRetriever instance
         */
        public Builder documentRetriever(DocumentRetriever retriever) {
            this.documentRetriever = retriever;
            return this;
        }

        /**
         * Register one or more index files whose listed HTML documents are stripped
         * of HTML tags and appended to the system prompt (sent with every chat prompt).
         * This is an alternative to RAG indexing for reference material that should
         * always be available to the model.
         *
         * @param indexPaths classpath resource paths to index files
         *                   (e.g. "/documentation/doc-index.txt")
         */
        public Builder systemPromptDocs(String... indexPaths) {
            for (String p : indexPaths) this.systemPromptDocIndexPaths.add(p);
            return this;
        }

        /**
         * Add an additional context provider. Each provider supplies a labeled
         * block of text that is appended to every user message sent to the LLM.
         * Can be called multiple times to register multiple providers.
         *
         * @param label    the label shown to the LLM (e.g. "Console output")
         * @param supplier supplies the context text; may return null or empty to skip
         */
        public Builder contextProvider(String label, java.util.function.Supplier<String> supplier) {
            contextProviders.add(new ContextProvider(label, supplier));
            return this;
        }

        /** Build the AIChatPanel. */
        public AIChatPanel build() {
            if (editor == null) throw new IllegalStateException("editor is required");
            if (preferences == null) throw new IllegalStateException("preferences is required");
            return new AIChatPanel(this);
        }
    }

    private AIChatPanel(Builder builder) {
        super(new BorderLayout());
        this.editor = builder.editor;
		this.contentType = builder.contentType;
        this.aiPreferences = builder.preferences;
        this.chatColors = builder.chatColors;
        this.llmClient = builder.llmClient;
        this.promptNagCallback = builder.onPromptNag;
        this.contextProviders = List.copyOf(builder.contextProviders);
        this.systemPrompt = buildSystemPrompt(builder.systemPromptOverride, builder.systemPromptDocIndexPaths);
        this.humanIconDataUri = loadIconAsDataUri("/human.png");
        this.aiIconDataUri = loadIconAsDataUri("/AI.png");
        var humanUrl = AIChatPanel.class.getResource("/human.png");
        var aiUrl = AIChatPanel.class.getResource("/AI.png");
        this.humanIconFallbackUrl = humanUrl != null ? humanUrl.toString() : "";
        this.aiIconFallbackUrl = aiUrl != null ? aiUrl.toString() : "";

        // RAG retriever — lazily initialized on first query
        this.retriever = builder.documentRetriever;

        // Set up commonmark parser for rendering AI responses
        List<Extension> extensions = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            AutolinkExtension.create()
        );
        mdParser = Parser.builder().extensions(extensions).build();
        mdRenderer = HtmlRenderer.builder().extensions(extensions).build();

        setPreferredSize(new Dimension(380, 0));
        setBorder(BorderFactory.createTitledBorder(AIChatMessages.get("aichat.title")));

        // Initialize chat display (WebView or fallback)
        initChatDisplay();

        // Input area
        inputArea = new JTextArea(3, 20);
        inputArea.setFont(new Font(aiPreferences.getAiFontFamily(), Font.PLAIN, aiPreferences.getAiFontSize()));
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) {
                    e.consume();
                    sendMessage();
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER && e.isShiftDown()) {
                    e.consume();
                    inputArea.insert("\n", inputArea.getCaretPosition());
                }
            }
        });
        JScrollPane inputScroll = new JScrollPane(inputArea);
        inputScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        sendBtn = new JButton(AIChatMessages.get("aichat.send"));
        JButton clearBtn = new JButton(AIChatMessages.get("aichat.clear"));
        JPanel btnPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        btnPanel.add(sendBtn);
        btnPanel.add(clearBtn);

        JPanel inputPanel = new JPanel(new BorderLayout(4, 0));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        inputPanel.add(inputScroll, BorderLayout.CENTER);
        inputPanel.add(btnPanel, BorderLayout.EAST);

        JLabel statusBar = new JLabel(" ");
        this.statusBar = statusBar;
        statusBar.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        statusBar.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        statusUpdater = () -> {
            int sp = utf8Bytes(systemPrompt);
            int doc = utf8Bytes(editor.getContextText());
            for (ContextProvider cp : contextProviders) doc += utf8Bytes(cp.supplier().get());
            String docInfo = editor.getText().length() > 20_000
                ? String.format(AIChatMessages.get("aichat.status.docTruncated"), doc)
                : String.format(AIChatMessages.get("aichat.status.doc"), doc);
            statusBar.setText(String.format(AIChatMessages.get("aichat.status.system"), sp, lastRagBytes, docInfo));
        };
        statusUpdater.run();

        JPanel southPanel = new JPanel(new BorderLayout());
        southPanel.add(inputPanel, BorderLayout.CENTER);
        southPanel.add(statusBar, BorderLayout.SOUTH);

        add(southPanel, BorderLayout.SOUTH);

        sendBtn.addActionListener(e -> sendMessage());
        clearBtn.addActionListener(e -> {
            messages.clear();
            chatMessages.clear();
            codeBlockExpanded.clear();
            pulsing = false;
            if (llmClient instanceof GenericClient gc) {
                GenericVendorConfig cfg = gc.getConfig();
                if (cfg != null) cfg.resetGuid();
            }
            renderChat();
        });

        // Copy bundled AI vendor config files to Desktop on first run
        installConfigToDesktop();
    }

    private void initChatDisplay() {
        try {
            Class<?> helperClass = Class.forName("com.glowingcat.aichat.WebViewHelper");
            chatBridge = new ChatBridge();
            Object helper = helperClass.getDeclaredConstructor(Object.class, Runnable.class)
                .newInstance(chatBridge, (Runnable) this::renderChat);
            webViewHelper = helper;
            java.awt.Component fxPanel = (java.awt.Component) helperClass.getField("fxPanel").get(helper);
            add(fxPanel, BorderLayout.CENTER);
            // Move Swing keyboard focus here on click so Edit > Copy targets the chat selection.
            fxPanel.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    fxPanel.requestFocusInWindow();
                }
            });
            useWebView = true;
        } catch (Throwable t) {
            // Without JavaFX WebView the chat can't run scripts, so code blocks get no
            // syntax highlighting, copy buttons or Show/Hide. Say why on the console.
            Throwable cause = (t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null) ? t.getCause() : t;
            System.err.println("AI Chat: JavaFX WebView is not available, using the basic renderer: " + cause);
            webViewHelper = null;
            useWebView = false;
            initFallback();
        }
    }

    /** Returns true if keyboard focus is currently inside this panel. */
    public boolean isChatFocusOwner() {
        java.awt.Component owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        return owner != null && SwingUtilities.isDescendingFrom(owner, this);
    }

    /**
     * Copies the selection from whichever part of the chat panel has focus: the input box
     * (or any text component in the fallback view), or the WebView conversation as rich text.
     *
     * @return true if something was copied
     */
    public boolean copySelection() {
        java.awt.Component owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner instanceof javax.swing.text.JTextComponent tc) {
            if (tc.getSelectedText() == null) return false;
            tc.copy();
            return true;
        }
        if (useWebView && webViewHelper != null) {
            try {
                return (boolean) webViewHelper.getClass().getMethod("copySelectionToClipboard").invoke(webViewHelper);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }
        return false;
    }

    private void initFallback() {
        fallbackChatPanel = new JPanel();
        fallbackChatPanel.setLayout(new BoxLayout(fallbackChatPanel, BoxLayout.Y_AXIS));
        fallbackChatPanel.setBackground(Color.WHITE);
        fallbackScroll = new JScrollPane(fallbackChatPanel);
        fallbackScroll.getVerticalScrollBar().setUnitIncrement(16);
        add(fallbackScroll, BorderLayout.CENTER);
    }

    private javax.swing.Timer thinkingTimer;

    private void renderFallbackChat() {
        fallbackChatPanel.removeAll();
        Font chatFont = new Font(aiPreferences.getAiFontFamily(), Font.PLAIN, aiPreferences.getAiFontSize());
        Font codeFont = new Font(aiPreferences.getAiCodeFontFamily(), Font.PLAIN, aiPreferences.getAiCodeFontSize());
        ImageIcon humanIcon = loadScaledIcon("/human.png", 24);
        ImageIcon aiIcon = loadScaledIcon("/AI.png", 24);

        for (int i = 0; i < chatMessages.size(); i++) {
            ChatMessage msg = chatMessages.get(i);
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

            JLabel icon = new JLabel("user".equals(msg.role) ? humanIcon : aiIcon);
            icon.setVerticalAlignment(SwingConstants.TOP);
            row.add(icon, BorderLayout.WEST);

            String displayText = msg.markdown;
            if (msg instanceof ApprovalMessage am && am.diff != null) {
                displayText += buildChangePreviewText(am.diff);
            }
            JTextArea textArea = new JTextArea(displayText);
            textArea.setFont(chatFont);
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setEditable(false);
            textArea.setOpaque(true);
            textArea.setBackground("user".equals(msg.role) ? new Color(0xE8F5E9) : new Color(0xE3F2FD));
            textArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            row.add(textArea, BorderLayout.CENTER);

            // Add Accept/Reject buttons for approval messages
            if (msg.isApproval && !msg.accepted && !msg.rejected) {
                final int idx = i;
                JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
                btnPanel.setOpaque(false);
                JButton acceptBtn = new JButton(AIChatMessages.get("aichat.accept"));
                JButton rejectBtn = new JButton(AIChatMessages.get("aichat.reject"));
                acceptBtn.addActionListener(e -> {
                    if (idx < chatMessages.size()) {
                        ChatMessage m = chatMessages.get(idx);
                        if (m instanceof ApprovalMessage am) {
                            if (am.diff != null) {
                                try {
                                    String patched = DiffApplier.apply(editor.getText(), am.diff);
                                    editor.setText(patched);
                                    m.accepted = true;
                                } catch (Exception ex) {
                                    JOptionPane.showMessageDialog(null,
                                        AIChatMessages.get("aichat.diffError", ex.getMessage()),
                                        AIChatMessages.get("aichat.diffErrorTitle"), JOptionPane.ERROR_MESSAGE);
                                    return;
                                }
                            } else if (am.replacementMarkdown != null) {
                                editor.setText(am.replacementMarkdown);
                                m.accepted = true;
                            }
                            renderChat();
                        }
                    }
                });
                rejectBtn.addActionListener(e -> {
                    if (idx < chatMessages.size()) {
                        chatMessages.get(idx).rejected = true;
                        renderChat();
                    }
                });
                btnPanel.add(acceptBtn);
                btnPanel.add(rejectBtn);

                JPanel contentPanel = new JPanel(new BorderLayout());
                contentPanel.setOpaque(false);
                contentPanel.add(textArea, BorderLayout.CENTER);
                contentPanel.add(btnPanel, BorderLayout.SOUTH);
                row.add(contentPanel, BorderLayout.CENTER);
            } else if (msg.isApproval && msg.accepted) {
                JPanel contentPanel = new JPanel(new BorderLayout());
                contentPanel.setOpaque(false);
                contentPanel.add(textArea, BorderLayout.CENTER);
                JLabel status = new JLabel("✓ Changes accepted.");
                status.setForeground(new Color(0x2E7D32));
                status.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 0));
                contentPanel.add(status, BorderLayout.SOUTH);
                row.add(contentPanel, BorderLayout.CENTER);
            } else if (msg.isApproval && msg.rejected) {
                JPanel contentPanel = new JPanel(new BorderLayout());
                contentPanel.setOpaque(false);
                contentPanel.add(textArea, BorderLayout.CENTER);
                JLabel status = new JLabel("✗ Changes rejected.");
                status.setForeground(new Color(0xC62828));
                status.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 0));
                contentPanel.add(status, BorderLayout.SOUTH);
                row.add(contentPanel, BorderLayout.CENTER);
            }

            fallbackChatPanel.add(row);
        }

        // Pulsing "Thinking..." indicator
        if (pulsing) {
            JPanel thinkingRow = new JPanel(new BorderLayout(6, 0));
            thinkingRow.setOpaque(false);
            thinkingRow.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            thinkingRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            thinkingRow.add(new JLabel(aiIcon), BorderLayout.WEST);
            JLabel thinkingLabel = new JLabel(AIChatMessages.get("aichat.thinking"));
            thinkingLabel.setFont(chatFont.deriveFont(Font.ITALIC));
            thinkingRow.add(thinkingLabel, BorderLayout.CENTER);

            // Cancel button to abort the request
            JButton cancelBtn = new JButton("\u2715");
            cancelBtn.setToolTipText(AIChatMessages.get("aichat.cancel"));
            cancelBtn.setFont(cancelBtn.getFont().deriveFont(Font.BOLD, 28f));
            cancelBtn.setForeground(new Color(0xCC0000));
            cancelBtn.setBorderPainted(false);
            cancelBtn.setContentAreaFilled(false);
            cancelBtn.setMargin(new Insets(0, 2, 0, 0));
            cancelBtn.setFocusPainted(false);
            cancelBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            cancelBtn.addActionListener(e -> cancelCurrentRequest());

            // Place thinking label and cancel button together on the left
            JPanel centerPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            centerPanel.setOpaque(false);
            centerPanel.add(thinkingLabel);
            centerPanel.add(cancelBtn);
            thinkingRow.add(centerPanel, BorderLayout.CENTER);

            fallbackChatPanel.add(thinkingRow);

            // Animate pulsing with a timer
            if (thinkingTimer != null) thinkingTimer.stop();
            thinkingTimer = new javax.swing.Timer(600, new ActionListener() {
                private int dots = 3;
                @Override public void actionPerformed(ActionEvent e) {
                    dots = (dots % 3) + 1;
                    thinkingLabel.setText(AIChatMessages.get("aichat.thinking").replace("...", ".".repeat(dots)));
                }
            });
            thinkingTimer.start();
        } else {
            if (thinkingTimer != null) { thinkingTimer.stop(); thinkingTimer = null; }
        }

        fallbackChatPanel.add(Box.createVerticalGlue());
        fallbackChatPanel.revalidate();
        fallbackChatPanel.repaint();
        SwingUtilities.invokeLater(() -> {
            JScrollBar v = fallbackScroll.getVerticalScrollBar();
            v.setValue(v.getMaximum());
        });
    }

    private static ImageIcon loadScaledIcon(String resource, int size) {
        var url = AIChatPanel.class.getResource(resource);
        if (url != null) {
            return new ImageIcon(new ImageIcon(url).getImage().getScaledInstance(size, size, java.awt.Image.SCALE_SMOOTH));
        }
        return null;
    }

    /** JavaScript bridge for WebView callbacks. */
    public class ChatBridge {
        /** Called when user clicks Accept on a code approval bubble. */
        public void acceptChanges(int index) {
            SwingUtilities.invokeLater(() -> {
                if (index >= 0 && index < chatMessages.size()) {
                    ChatMessage msg = chatMessages.get(index);
                    if (msg instanceof ApprovalMessage am) {
                        if (am.diff != null) {
                            // Apply unified diff to current document
                            try {
                                String patched = DiffApplier.apply(editor.getText(), am.diff);
                                msg.accepted = true;
                                editor.setText(patched);
                            } catch (DiffApplier.DiffException ex) {
                                // If diff fails, show error in chat
                                ChatMessage errMsg = new ChatMessage("assistant",
                                    AIChatMessages.get("aichat.diffErrorRetry", ex.getMessage()));
                                chatMessages.add(errMsg);
                            }
                        } else if (am.replacementMarkdown != null) {
                            // Full document replacement
                            msg.accepted = true;
                            editor.setText(am.replacementMarkdown);
                        }
                        renderChat();
                    }
                }
            });
        }

        /** Called when user clicks Reject on a code approval bubble. */
        public void rejectChanges(int index) {
            SwingUtilities.invokeLater(() -> {
                if (index >= 0 && index < chatMessages.size()) {
                    ChatMessage msg = chatMessages.get(index);
                    msg.rejected = true;
                    renderChat();
                }
            });
        }

        /** Called when user clicks Copy on an AI response bubble. */
        public void copyMarkdown(int index) {
            SwingUtilities.invokeLater(() -> {
                if (index >= 0 && index < chatMessages.size()) {
                    ChatMessage msg = chatMessages.get(index);
                    String md;
                    if (msg instanceof ApprovalMessage am) {
                        md = am.diff != null ? am.diff : am.replacementMarkdown;
                    } else if (msg.copyContent != null) {
                        md = msg.copyContent;
                    } else {
                        md = msg.markdown;
                    }
                    if (md != null) {
                        setClipboard(md);
                    }
                }
            });
        }

        /**
         * Called when the user clicks the copy icon on a fenced code block.
         * The text is supplied directly from the page so arbitrary blocks can
         * be copied without a message index.
         */
        public void copyText(String text) {
            if (text == null) return;
            SwingUtilities.invokeLater(() -> setClipboard(text));
        }

        /** Called when the user clicks Show or Hide on a fenced code block. */
        public void setCodeBlockExpanded(String key, boolean expanded) {
            if (key == null || !key.matches("\\d+:\\d+")) return;
            codeBlockExpanded.put(key, expanded);
        }

        /**
         * Writes text to the system clipboard defensively. The system
         * clipboard can be briefly owned by another process (notably on
         * macOS), in which case setContents throws IllegalStateException.
         * If that exception escaped a method invoked by the JavaFX WebView
         * bridge it could crash the WebKit native layer, so all failures are
         * swallowed here (with one short retry).
         */
        private void setClipboard(String text) {
            StringSelection sel = new StringSelection(text);
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);
                    return;
                } catch (IllegalStateException ex) {
                    // Clipboard temporarily unavailable; pause briefly and retry once.
                    try {
                        Thread.sleep(60);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } catch (Exception ex) {
                    // Any other clipboard failure must never propagate into the
                    // native WebView call stack.
                    return;
                }
            }
        }

        /** Called when a link is clicked. */
        public void openLink(String url) {
            SwingUtilities.invokeLater(() -> {
                try {
                    java.awt.Desktop.getDesktop().browse(new java.net.URI(url));
                } catch (Exception ex) {
                    // Silently fail
                }
            });
        }

        /** Called when user clicks the cancel button during thinking. */
        public void cancelRequest() {
            SwingUtilities.invokeLater(() -> cancelCurrentRequest());
        }
    }

    /**
     * Programmatically submits a prompt through the same pipeline as a user
     * typing in the input box and pressing Send. This reuses the full
     * send/response/diff-apply flow, including the Allow/Reject change buttons.
     * <p>
     * Safe to call from any thread; the work is marshalled onto the EDT.
     *
     * @param prompt the prompt text to send; ignored if null or blank
     */
    public void submitPrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) return;
        SwingUtilities.invokeLater(() -> {
            inputArea.setText(prompt);
            sendMessage();
        });
    }

    /** Set or replace the LLM client at runtime (e.g., after preferences change). */
    public void setLlmClient(LLMClient client) {
        this.llmClient = client;
    }

    /**
     * Notify the panel that AI preferences have changed. Discards the cached
     * LLM client so the next prompt is sent using the updated vendor/model/API key.
     */
    public void refreshPreferences() {
        this.llmClient = null;
    }

    /** Set or replace the prompt nag callback at runtime. */
    public void setPromptNagCallback(Runnable callback) {
        this.promptNagCallback = callback;
    }

    /** Set or replace the chat colors at runtime and re-render. */
    public void setChatColors(ChatColors colors) {
        this.chatColors = colors;
        renderChat();
    }

    /** Set dark mode and re-render the chat. */
    public void setDarkMode(boolean dark) {
        this.darkMode = dark;
        renderChat();
    }

    /** Update fonts after preferences change. */
    public void updateFont() {
        inputArea.setFont(new Font(aiPreferences.getAiFontFamily(), Font.PLAIN, aiPreferences.getAiFontSize()));
        renderChat();
    }

    /**
     * Lazily initialize the RAG retriever if needed for the current vendor.
     * Shows a progress dialog while indexing.
     */
    private void ensureRetrieverInitialized() {
        if (retriever == null) return;
        if (!retriever.needsInitialization(aiPreferences)) return;

        String vendor = aiPreferences.getLlmVendor();
        JDialog dialog = new JDialog(
            (java.awt.Frame) SwingUtilities.getWindowAncestor(this),
            AIChatMessages.get("aichat.indexing"), true);
        JLabel label = new JLabel(AIChatMessages.get("aichat.indexingMsg", vendor));
        label.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        JProgressBar progress = new JProgressBar();
        progress.setIndeterminate(true);
        JPanel panel = new JPanel(new java.awt.BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        panel.add(label, java.awt.BorderLayout.NORTH);
        panel.add(progress, java.awt.BorderLayout.CENTER);
        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        // Run initialization on background thread, close dialog when done
        new Thread(() -> {
            try {
                retriever.initialize(aiPreferences);
            } catch (Exception e) {
                // Non-fatal
            } finally {
                SwingUtilities.invokeLater(dialog::dispose);
            }
        }, "RAG-Indexer").start();

        dialog.setVisible(true); // blocks until disposed

        // If Ollama embedding failed, advise user to pull the embedding model
        if (retriever.didEmbeddingFail() && "Ollama".equals(aiPreferences.getLlmVendor())) {
            JOptionPane.showMessageDialog(
                SwingUtilities.getWindowAncestor(this),
                AIChatMessages.get("aichat.ollamaEmbeddingHint"),
                AIChatMessages.get("aichat.ollamaEmbeddingHintTitle"),
                JOptionPane.INFORMATION_MESSAGE);
        } else if (retriever.didEmbeddingFail()) {
            JOptionPane.showMessageDialog(
                SwingUtilities.getWindowAncestor(this),
                AIChatMessages.get("aichat.embeddingFallbackHint", aiPreferences.getLlmVendor()),
                AIChatMessages.get("aichat.embeddingFallbackHintTitle"),
                JOptionPane.WARNING_MESSAGE);
        }
    }

    private void sendMessage() {
        String text = inputArea.getText().trim();
        if (text.isEmpty()) return;
        inputArea.setText("");

        // Update status bar with current document size (RAG is counted after retrieval below)
        lastRagBytes = 0;
        statusUpdater.run();

        // Add user bubble
        ChatMessage userMsg = new ChatMessage("user", text);
        chatMessages.add(userMsg);

        // Invoke nag callback every 10 prompts
        promptCount++;
        if (promptCount % 10 == 0 && promptNagCallback != null) {
            promptNagCallback.run();
        }

        String nowStr = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZZZZZ (zzzz)"));
        String context = "Current date/time: " + nowStr + "\n\nCurrent document: " + editor.getFilepath() + "\n```"+contentType+"\n" + editor.getContextText() + "\n```";
        for (ContextProvider cp : contextProviders) {
            String extra = cp.supplier().get();
            if (extra != null && !extra.isEmpty()) {
                context += "\n\n" + cp.label() + ":\n```\n" + extra + "\n```";
            }
        }

        // Add RAG-retrieved relevant documentation chunks
        ensureRetrieverInitialized();
        if (retriever != null && retriever.isInitialized()) {
            // Combine user prompt with document sample for better retrieval relevance
            String retrievalQuery = text;
            String docText = editor.getText();
            if (docText != null && !docText.isEmpty()) {
                String docSample = docText.length() > 500 ? docText.substring(0, 500) : docText;
                retrievalQuery = text + "\n\n" + docSample;
            }
            List<String> relevantDocs = retriever.retrieve(retrievalQuery);
            if (!relevantDocs.isEmpty()) {
                context += "\n\nRelevant documentation:\n";
                int ragBytes = 0;
                for (String doc : relevantDocs) {
                    context += "\n---\n" + doc;
                    ragBytes += utf8Bytes(doc);
                }
                lastRagBytes = ragBytes;
                statusUpdater.run();
            }
        }

        if (messages.isEmpty()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }

        // In developer mode, write the composed system prompt to a file for inspection
        if (isDeveloperMode()) {
            writeDevFile("glowingcat-ai-system-prompt.md", systemPrompt);
        }

        // Store only the bare user text in durable history. The ephemeral per-turn
        // context (current document, console output, and RAG-retrieved chunks) is NOT
        // persisted — it would otherwise accumulate across every turn, re-sending stale
        // document snapshots and retrieved chunks on each subsequent request.
        messages.add(Map.of("role", "user", "content", text));

        // Build the transient message list sent for THIS turn only: a copy of history
        // whose final user message is augmented with the ephemeral context. History
        // (messages) keeps just the clean user text.
        String fullUserMessage = context + "\n\nUser request: " + text;
        List<Map<String, String>> turnMessages = new ArrayList<>(messages);
        turnMessages.set(turnMessages.size() - 1,
            Map.of("role", "user", "content", fullUserMessage));

        // In developer mode, write the composed prompt to a file for inspection
        if (isDeveloperMode()) {
            writeDevFile("glowingcat-ai-prompt.md", fullUserMessage);
        }

        // Ensure we have an LLM client
        if (llmClient == null) {
            llmClient = LLMClientFactory.create(aiPreferences);
        }

        sendBtn.setEnabled(false);
        pulsing = true;
        renderChat();

        final LLMClient client = llmClient;
        final List<Map<String, String>> outboundMessages = turnMessages;
        currentThread = new Thread(() -> {
            try {
                String response = client.chat(outboundMessages, systemPrompt);
                // Keep the history clean too, so the model doesn't copy a doubled fence later
                String historyText = (!"text".equals(contentType) && !"markdown".equals(contentType))
                    ? unwrapNestedCodeFences(response.replace("\r\n", "\n").replace("\r", "\n")) : response;
                messages.add(Map.of("role", "assistant", "content", historyText));
                // In developer mode, write the AI response to a file for inspection
                if (isDeveloperMode()) {
                    writeDevFile("glowingcat-ai-response.md", response);
                }
                SwingUtilities.invokeLater(() -> {
                    pulsing = false;
                    processResponse(response);
                    sendBtn.setEnabled(true);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    pulsing = false;
                    if (!Thread.currentThread().isInterrupted()) {
                        ChatMessage errMsg = new ChatMessage("assistant",
                            AIChatMessages.get("aichat.error", ex.getClass().getSimpleName(), ex.getMessage()));
                        chatMessages.add(errMsg);
                    }
                    renderChat();
                    sendBtn.setEnabled(true);
                });
            }
        });
        currentThread.start();
    }

    /** Cancel the in-flight LLM request, reset the thinking indicator, and re-enable input. */
    private void cancelCurrentRequest() {
        Thread t = currentThread;
        if (t != null) {
            t.interrupt();
        }
        pulsing = false;
        if (thinkingTimer != null) { thinkingTimer.stop(); thinkingTimer = null; }
        // Remove the last user message from history since we never got a response
        if (!messages.isEmpty() && "user".equals(messages.get(messages.size() - 1).get("role"))) {
            messages.remove(messages.size() - 1);
        }
        if (!chatMessages.isEmpty() && "user".equals(chatMessages.get(chatMessages.size() - 1).role)) {
            chatMessages.remove(chatMessages.size() - 1);
        }
        renderChat();
        sendBtn.setEnabled(true);
    }

    private void processResponse(String response) {
        // Normalize line endings
        String normalized = response.replace("\r\n", "\n").replace("\r", "\n");
        // Remove a markdown fence that only wraps a code block, e.g. ````markdown around ```codegen
        if (!"text".equals(contentType) && !"markdown".equals(contentType)) {
            String unwrapped = unwrapNestedCodeFences(normalized);
            if (!unwrapped.equals(normalized)) {
                normalized = unwrapped;
                response = unwrapped;
            }
        }

        // Check for ```fulltext block — full source replacement applied immediately (no Accept/Reject)
        // Support 3 or more backticks as the fence (LLMs sometimes use 4+)
        int fulltextStart = -1;
        int fulltextFenceLen = 0;
        {
            int idx = 0;
            while (idx < normalized.length()) {
                idx = normalized.indexOf("```", idx);
                if (idx < 0) break;
                int fenceStart = idx;
                while (idx < normalized.length() && normalized.charAt(idx) == '`') idx++;
                int fenceLen = idx - fenceStart;
                if (normalized.startsWith("fulltext\n", idx)) {
                    fulltextStart = fenceStart;
                    fulltextFenceLen = fenceLen;
                    break;
                }
            }
        }
        if (fulltextStart >= 0) {
            int blockStart = normalized.indexOf("\n", fulltextStart) + 1;
            String closingFence = "`".repeat(fulltextFenceLen);
            int blockEnd = findClosingFenceExact(normalized, blockStart, closingFence);
            if (blockEnd > blockStart) {
                String newSource = normalized.substring(blockStart, blockEnd);
                String explanation = normalized.substring(0, fulltextStart).trim();
                int fenceEndPos = normalized.indexOf("\n", blockEnd + 1);
                if (fenceEndPos < 0) fenceEndPos = blockEnd + fulltextFenceLen + 1;
                if (fenceEndPos < normalized.length()) {
                    String after = normalized.substring(fenceEndPos).trim();
                    if (!after.isEmpty()) explanation += (explanation.isEmpty() ? "" : "\n") + after;
                }
                // Apply directly to editor
                editor.setText(newSource);
                // Show explanation as a normal message (or a default if none)
                String display = explanation.isEmpty() ? AIChatMessages.get("aichat.updatedSource") : explanation;
                ChatMessage msg = new ChatMessage("assistant", display);
                msg.copyContent = newSource;
                chatMessages.add(msg);
                renderChat();
                return;
            }
        }

        // Check for ```diff block (preferred format for changes)
        int diffStart = normalized.indexOf("```diff\n");
        if (diffStart >= 0) {
            int blockStart = normalized.indexOf("\n", diffStart) + 1;
            int blockEnd = findClosingFence(normalized, blockStart);
            if (blockEnd > blockStart) {
                String diffContent = normalized.substring(blockStart, blockEnd);
                String explanation = normalized.substring(0, diffStart).trim();
                int fenceEndPos = normalized.indexOf("\n", blockEnd + 1);
                if (fenceEndPos < 0) fenceEndPos = blockEnd + 4;
                if (fenceEndPos < normalized.length()) {
                    String after = normalized.substring(fenceEndPos).trim();
                    if (!after.isEmpty()) explanation += (explanation.isEmpty() ? "" : "\n") + after;
                }
                chatMessages.add(new ApprovalMessage(explanation, null, diffContent));
                renderChat();
                return;
            }
        }

        // No diff or fulltext block found — show as normal chat message
        ChatMessage aiMsg = new ChatMessage("assistant", response);
        chatMessages.add(aiMsg);
        renderChat();
    }

    /**
     * LLMs sometimes show code as the Markdown that would display it: a ````markdown
     * (or ````md, or unlabeled 4+ backtick) fence whose only content is a ```lang block.
     * That renders as Markdown source instead of highlighted code, so drop the outer fence.
     * Only an outer fence that contains exactly one inner code block is removed.
     */
    static String unwrapNestedCodeFences(String text) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
            "(?m)^(`{4,}|~{3,})[ \\t]*(?:markdown|md)?[ \\t]*\\n"   // outer opening fence
            + "(```[^`\\n]*\\n(?:(?!```)[^\\n]*\\n)*```)[ \\t]*\\n"  // one inner code block
            + "\\1[ \\t]*$");                                            // matching outer close
        return p.matcher(text).replaceAll(m -> java.util.regex.Matcher.quoteReplacement(m.group(2)));
    }

    /** Find the last closing ``` fence after a block start position. */
    private int findClosingFence(String text, int blockStart) {
        int blockEnd = -1;
        int searchFrom = blockStart;
        while (searchFrom < text.length()) {
            int candidate = text.indexOf("\n```", searchFrom);
            if (candidate < 0) break;
            int afterFence = candidate + 4;
            if (afterFence >= text.length()) {
                blockEnd = candidate;
            } else {
                char nextChar = text.charAt(afterFence);
                if (nextChar == '\n' || text.substring(afterFence).trim().isEmpty()) {
                    blockEnd = candidate;
                }
            }
            searchFrom = candidate + 4;
        }
        return blockEnd;
    }

    /** Find the closing fence matching an exact backtick sequence (e.g., ```` or `````) after a block start. */
    private int findClosingFenceExact(String text, int blockStart, String fence) {
        String target = "\n" + fence;
        int searchFrom = blockStart;
        while (searchFrom < text.length()) {
            int candidate = text.indexOf(target, searchFrom);
            if (candidate < 0) break;
            int afterFence = candidate + target.length();
            // Ensure fence is not followed by more backticks (which would mean a longer fence)
            if (afterFence < text.length() && text.charAt(afterFence) == '`') {
                searchFrom = afterFence;
                continue;
            }
            // Ensure fence is at end of line or followed by whitespace/newline
            if (afterFence >= text.length() || text.charAt(afterFence) == '\n'
                    || text.substring(afterFence).trim().isEmpty()) {
                return candidate;
            }
            searchFrom = afterFence;
        }
        return -1;
    }

    /**
     * Builds an HTML fragment that previews each change in a unified diff.
     * <p>
     * Each change is rendered as its own block containing the post-change text
     * (context + added lines), preceded by a short label. Added lines are shown
     * in bold red so the actual changes clearly stand out from the surrounding
     * (muted) context. This is emitted as HTML rather than markdown so the chat's
     * syntax highlighter does not recolor the content. Returns "" if the diff has
     * no parseable changes.
     *
     * @param diff the unified diff content
     * @return an HTML fragment to append after the approval explanation, or "" if
     *         there is nothing to preview
     */
    private static String buildChangePreviewHtml(String diff) {
        if (diff == null || diff.isBlank()) return "";
        List<DiffApplier.ChangePreview> previews = DiffApplier.previewReplacements(diff);
        if (previews.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"change-preview\">");
        sb.append("<div class=\"change-preview-heading\">")
          .append(escapeHtml(AIChatMessages.get("aichat.previewHeading")))
          .append("</div>");
        for (int i = 0; i < previews.size(); i++) {
            DiffApplier.ChangePreview p = previews.get(i);
            sb.append("<div class=\"change-preview-label\">")
              .append(escapeHtml(AIChatMessages.get("aichat.previewChangeLabel",
                      i + 1, p.added(), p.removed())))
              .append("</div>");
            sb.append("<pre class=\"change-preview-block\">");
            for (DiffApplier.PreviewLine line : p.lines()) {
                boolean added = line.kind() == DiffApplier.LineKind.ADDED;
                // Keep empty lines visible with a zero-width space.
                String text = line.text().isEmpty() ? "\u200b" : escapeHtml(line.text());
                sb.append("<span class=\"")
                  .append(added ? "change-added" : "change-context")
                  .append("\">")
                  .append(text)
                  .append("</span>\n");
            }
            sb.append("</pre>");
        }
        sb.append("</div>");
        return sb.toString();
    }

    /**
     * Builds a plain-text preview of each change in a unified diff for the Swing
     * fallback renderer (which has no HTML/CSS). Added lines are prefixed with
     * "+ " and context lines with "  " so the changes remain distinguishable.
     * Returns "" if the diff has no parseable changes.
     *
     * @param diff the unified diff content
     * @return plain text to append after the approval explanation (starts with a
     *         blank line), or "" if there is nothing to preview
     */
    private static String buildChangePreviewText(String diff) {
        if (diff == null || diff.isBlank()) return "";
        List<DiffApplier.ChangePreview> previews = DiffApplier.previewReplacements(diff);
        if (previews.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        sb.append("\n\n").append(AIChatMessages.get("aichat.previewHeading"));
        for (int i = 0; i < previews.size(); i++) {
            DiffApplier.ChangePreview p = previews.get(i);
            sb.append("\n\n")
              .append(AIChatMessages.get("aichat.previewChangeLabel", i + 1, p.added(), p.removed()))
              .append("\n");
            for (DiffApplier.PreviewLine line : p.lines()) {
                boolean added = line.kind() == DiffApplier.LineKind.ADDED;
                sb.append(added ? "+ " : "  ").append(line.text()).append("\n");
            }
        }
        return sb.toString();
    }

    /** Special message type for document replacement approvals. */
    private static class ApprovalMessage extends ChatMessage {
        final String explanation;
        final String replacementMarkdown; // full replacement or null if using diff
        final String diff; // unified diff or null if using full replacement

        ApprovalMessage(String explanation, String replacementMarkdown, String diff) {
            super("assistant", explanation.isEmpty()
                ? (diff != null ? AIChatMessages.get("aichat.proposedChanges")
                    : AIChatMessages.get("aichat.updatedDocument"))
                : explanation);
            this.explanation = explanation;
            this.replacementMarkdown = replacementMarkdown;
            this.diff = diff;
            this.isApproval = true;
        }
    }

    /** Render the full chat as HTML and load into WebView or fallback. */
    private void renderChat() {
        String html = buildChatHtml();
        if (useWebView && webViewHelper != null) {
            try {
                webViewHelper.getClass().getMethod("loadContent", String.class).invoke(webViewHelper, html);
            } catch (Exception ignored) {}
        } else if (fallbackChatPanel != null) {
            renderFallbackChat();
        }
    }

    private String buildChatHtml() {
        String fontFamily = aiPreferences.getAiFontFamily();
        int fontSize = aiPreferences.getAiFontSize();
        String codeFontFamily = aiPreferences.getAiCodeFontFamily();
        int codeFontSize = aiPreferences.getAiCodeFontSize();
        String userBg = chatColors != null ? chatColors.getUserPromptColor() : aiPreferences.getUserPromptColor();
        String userText = chatColors != null ? chatColors.getUserTextColor() : aiPreferences.getUserTextColor();
        String aiBg = chatColors != null ? chatColors.getAiResponseColor() : aiPreferences.getAiResponseColor();
        String aiText = chatColors != null ? chatColors.getAiTextColor() : aiPreferences.getAiTextColor();

        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset=\"utf-8\"><style>");
        // Dynamic styles that depend on preferences
        html.append("body { font-family: '").append(fontFamily).append("', 'Apple Color Emoji', 'Segoe UI Emoji', 'Noto Color Emoji', sans-serif; ");
        html.append("font-size: ").append(fontSize).append("pt; }");
        html.append("p, li, h1, h2, h3, h4, h5, h6, blockquote, td, th { unicode-bidi: plaintext; }");
        html.append(".user-bubble { background: ").append(userBg).append("; color: ").append(userText).append("; }");
        html.append(".ai-bubble { background: ").append(aiBg).append("; color: ").append(aiText).append("; }");
        html.append(".approval-btns button { font-size: ").append(fontSize).append("pt; }");
        html.append("code, pre { font-family: '").append(codeFontFamily).append("', monospace; ");
        html.append("font-size: ").append(codeFontSize).append("pt; }");
        html.append("</style>");
        // Static styles from resource file
        html.append("<style>").append(loadCssResource(darkMode)).append("</style>");
        // Emoji image styles
        html.append("<style>").append(EmojiReplacer.emojiCss()).append("</style>");
        // Emoji image fallback handler (Twemoji -> GitHub) used by onerror="emojiFallback(this)"
        html.append("<script>").append(EmojiReplacer.emojiFallbackScript()).append("</script>");
        html.append("<script>");
        html.append("MathJax = {");
        html.append("  tex: { inlineMath: [['$','$'], ['\\\\(','\\\\)']], displayMath: [['$$','$$'], ['\\\\[','\\\\]']] },");
        html.append("  options: { skipHtmlTags: ['script','noscript','style','textarea','pre','code'] },");
        html.append("  svg: { fontCache: 'global' }");
        html.append("};");
        html.append("</script>");
        html.append("<style>").append(WebResources.highlightCss(darkMode)).append("</style>");
        html.append("<script>").append(WebResources.highlightJs()).append("</script>");
        html.append("<script>").append(WebResources.mermaidJs()).append("</script>");
        html.append("<script>if(window.mermaid){mermaid.initialize({startOnLoad: false, theme: '").append(darkMode ? "dark" : "default").append("'});}</script>");
        html.append("<script>").append(WebResources.mathjaxJs()).append("</script>");
        html.append("<script>");
        html.append("var codeBlockState = ").append(codeBlockStateJson()).append(";");
        html.append("var CODE_SHOW = ").append(jsQuote(AIChatMessages.get("aichat.code.show"))).append(";");
        html.append("var CODE_HIDE = ").append(jsQuote(AIChatMessages.get("aichat.code.hide"))).append(";");
        html.append("var CODE_LINES = ").append(jsQuote(AIChatMessages.get("aichat.code.lines"))).append(";");
        html.append("var CODE_COLLAPSE_OVER = 15;");
        html.append("document.addEventListener('click', function(e) {");
        html.append("  var a = e.target.closest('a');");
        html.append("  if(a && a.href && (a.href.startsWith('http://') || a.href.startsWith('https://'))) {");
        html.append("    e.preventDefault();");
        html.append("    if(window.chatBridge) window.chatBridge.openLink(a.href);");
        html.append("  }");
        html.append("});");
        html.append("function acceptChanges(idx) { if(window.chatBridge) window.chatBridge.acceptChanges(idx); }");
        html.append("function rejectChanges(idx) { if(window.chatBridge) window.chatBridge.rejectChanges(idx); }");
        html.append("function cancelRequest() { if(window.chatBridge) window.chatBridge.cancelRequest(); }");
        html.append("function copyMarkdown(idx) {");
        html.append("  if(window.chatBridge) window.chatBridge.copyMarkdown(idx);");
        html.append("  var btn = event.currentTarget;");
        html.append("  btn.innerHTML = '<svg width=\"14\" height=\"14\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M3 8.5L6.5 12L13 4\"/></svg>';");
        html.append("}");
        // Copy a single fenced code block. Routes the raw text through the Java
        // bridge because the JavaFX WebView does not expose navigator.clipboard.
        html.append("function copyCode(btn) {");
        html.append("  var wrap = btn.closest('.code-block');");
        html.append("  if(!wrap) return;");
        html.append("  var code = wrap.querySelector('pre');");
        html.append("  var text = code ? (code.innerText || code.textContent || '') : '';");
        html.append("  if(window.chatBridge) window.chatBridge.copyText(text);");
        html.append("  btn.innerHTML = '<svg width=\"13\" height=\"13\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M3 8.5L6.5 12L13 4\"/></svg>';");
        html.append("  setTimeout(function(){ btn.innerHTML = '<svg width=\"13\" height=\"13\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.5\"><rect x=\"5\" y=\"5\" width=\"9\" height=\"9\" rx=\"1.5\"/><path d=\"M3 11V2.5A1.5 1.5 0 0 1 4.5 1H11\"/></svg>'; }, 1200);");
        html.append("}");
        // Show or hide one code block and remember the choice in Java so it survives re-rendering.
        html.append("function toggleCode(btn) {");
        html.append("  var wrap = btn.closest('.code-block');");
        html.append("  if(!wrap) return;");
        html.append("  var collapsed = wrap.classList.toggle('collapsed');");
        html.append("  btn.textContent = collapsed ? CODE_SHOW : CODE_HIDE;");
        html.append("  if(window.chatBridge) window.chatBridge.setCodeBlockExpanded(wrap.getAttribute('data-key'), !collapsed);");
        html.append("}");
        // Identify a code block by its message and its position inside that message.
        html.append("function codeBlockKey(pre) {");
        html.append("  var row = pre.closest('.bubble-row');");
        html.append("  var r = Array.prototype.indexOf.call(document.querySelectorAll('.bubble-row'), row);");
        html.append("  var b = row ? Array.prototype.indexOf.call(row.querySelectorAll('pre'), pre) : 0;");
        html.append("  return r + ':' + b;");
        html.append("}");
        // Wrap every code block in a positioned container with Show/Hide and copy buttons.
        // Blocks longer than CODE_COLLAPSE_OVER lines start hidden.
        html.append("function addCodeCopyButtons() {");
        html.append("  document.querySelectorAll('pre').forEach(function(pre) {");
        html.append("    if(pre.classList.contains('change-preview-block')) return;");
        html.append("    if(pre.parentElement && pre.parentElement.classList.contains('code-block')) return;");
        html.append("    var key = codeBlockKey(pre);");
        html.append("    var lines = (pre.textContent || '').replace(/\\n$/, '').split('\\n').length;");
        html.append("    var expanded = (key in codeBlockState) ? codeBlockState[key] : lines <= CODE_COLLAPSE_OVER;");
        html.append("    var wrap = document.createElement('div');");
        html.append("    wrap.className = 'code-block' + (expanded ? '' : ' collapsed');");
        html.append("    wrap.setAttribute('data-key', key);");
        html.append("    pre.parentNode.insertBefore(wrap, pre);");
        html.append("    var bar = document.createElement('div');");
        html.append("    bar.className = 'code-toolbar';");
        html.append("    var toggle = document.createElement('button');");
        html.append("    toggle.className = 'code-toggle-btn';");
        html.append("    toggle.setAttribute('onclick', 'toggleCode(this)');");
        html.append("    toggle.textContent = expanded ? CODE_HIDE : CODE_SHOW;");
        html.append("    var count = document.createElement('span');");
        html.append("    count.className = 'code-line-count';");
        html.append("    count.textContent = lines + ' ' + CODE_LINES;");
        html.append("    bar.appendChild(toggle);");
        html.append("    bar.appendChild(count);");
        html.append("    wrap.appendChild(bar);");
        html.append("    wrap.appendChild(pre);");
        html.append("    var btn = document.createElement('button');");
        html.append("    btn.className = 'code-copy-btn';");
        html.append("    btn.title = 'Copy code';");
        html.append("    btn.setAttribute('onclick', 'copyCode(this)');");
        html.append("    btn.innerHTML = '<svg width=\"13\" height=\"13\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.5\"><rect x=\"5\" y=\"5\" width=\"9\" height=\"9\" rx=\"1.5\"/><path d=\"M3 11V2.5A1.5 1.5 0 0 1 4.5 1H11\"/></svg>';");
        html.append("    wrap.appendChild(btn);");
        html.append("  });");
        html.append("}");
        html.append("document.addEventListener('DOMContentLoaded', function() {");
        html.append("  if(window.mermaid){document.querySelectorAll('pre code.language-mermaid').forEach(function(el){");
        html.append("    var pre=el.parentElement;var div=document.createElement('div');");
        html.append("    div.className='mermaid';div.textContent=el.textContent;");
        html.append("    pre.parentElement.replaceChild(div,pre);});");
        html.append("  mermaid.run();}");
        html.append("  if(window.hljs){hljs.highlightAll();}");
        html.append("  addCodeCopyButtons();");
        html.append("});");
        html.append("</script>");
        // Lightbox for images and Mermaid diagrams (right-click to enlarge)
        html.append("<style>").append(WebResources.lightboxCss()).append("</style>");
        html.append("<script>").append(WebResources.lightboxJs()).append("</script>");
        html.append("</head><body dir=\"auto\"").append(darkMode ? " class=\"dark-mode\"" : "").append(">");

        // Render all chat messages
        for (int i = 0; i < chatMessages.size(); i++) {
            ChatMessage msg = chatMessages.get(i);
            if ("user".equals(msg.role)) {
                html.append("<div class=\"bubble-row\">");
                html.append("<img class=\"bubble-icon\" src=\"").append(humanIconSrc()).append("\">");
                html.append("<div class=\"bubble user-bubble bubble-content\">");
                html.append(EmojiReplacer.replaceEmoji(escapeHtml(msg.markdown)));
                html.append("</div></div>");
            } else {
                // AI message — render markdown as HTML
                String renderedContent;
                if (msg instanceof ApprovalMessage am) {
                    String explanationMd = am.explanation.isEmpty()
                        ? AIChatMessages.get("aichat.updatedDocument")
                        : am.explanation;
                    renderedContent = renderMarkdownToHtml(explanationMd);
                    // When the change is a diff, append an HTML preview of each
                    // change. Added lines are emphasized (bold red) and context
                    // lines are muted, so the actual changes clearly stand out.
                    // Built as HTML (not markdown) so highlight.js does not recolor it.
                    if (am.diff != null) {
                        renderedContent += buildChangePreviewHtml(am.diff);
                    }
                } else {
                    renderedContent = renderMarkdownToHtml(msg.markdown);
                }

                html.append("<div class=\"bubble-row\">");
                html.append("<img class=\"bubble-icon\" src=\"").append(aiIconSrc()).append("\">");
                html.append("<div class=\"bubble ai-bubble bubble-content\">");
                html.append("<button class=\"copy-btn\" onclick=\"copyMarkdown(").append(i).append(")\" title=\"Copy markdown\"><svg width=\"14\" height=\"14\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.5\"><rect x=\"5\" y=\"5\" width=\"9\" height=\"9\" rx=\"1.5\"/><path d=\"M3 11V2.5A1.5 1.5 0 0 1 4.5 1H11\"/></svg></button>");
                html.append(renderedContent);

                // Approval buttons
                if (msg.isApproval) {
                    if (msg.accepted) {
                        html.append("<div class=\"status-label\">✓ Changes accepted.</div>");
                    } else if (msg.rejected) {
                        html.append("<div class=\"status-label\">✗ Changes rejected.</div>");
                    } else {
                        html.append("<div class=\"approval-btns\">");
                        html.append("<button class=\"accept-btn\" onclick=\"acceptChanges(").append(i).append(")\">Accept</button>");
                        html.append("<button class=\"reject-btn\" onclick=\"rejectChanges(").append(i).append(")\">Reject</button>");
                        html.append("</div>");
                    }
                }

                html.append("</div></div>");
            }
        }

        // Pulsing "thinking" indicator
        if (pulsing) {
            html.append("<div class=\"thinking\"><img class=\"bubble-icon\" src=\"").append(aiIconSrc()).append("\">");
            html.append(AIChatMessages.get("aichat.thinking"));
            html.append("<button class=\"cancel-btn\" onclick=\"cancelRequest()\" title=\"").append(AIChatMessages.get("aichat.cancel")).append("\">\u2715</button>");
            html.append("</div>");
        }

        // Auto-scroll to bottom
        html.append("<script>window.onload = function() { window.scrollTo(0, document.body.scrollHeight); ");
        html.append("if(window.MathJax && MathJax.typesetPromise) MathJax.typesetPromise();");
        html.append("if(window.mermaid){document.querySelectorAll('pre code.language-mermaid').forEach(function(el){");
        html.append("var pre=el.parentElement;var div=document.createElement('div');");
        html.append("div.className='mermaid';div.textContent=el.textContent;");
        html.append("pre.parentElement.replaceChild(div,pre);});");
        html.append("mermaid.run();}");
        html.append("if(typeof addCodeCopyButtons==='function') addCodeCopyButtons();");
        html.append("};</script>");

        html.append("</body></html>");
        return html.toString();
    }

    /** The Show/Hide state of code blocks as a JavaScript object literal, such as {"3:0":true}. */
    private String codeBlockStateJson() {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (java.util.Map.Entry<String, Boolean> e : codeBlockExpanded.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(e.getKey().replaceAll("[^0-9:]", "")).append("\":").append(e.getValue());
        }
        return sb.append('}').toString();
    }

    /** Quotes text as a single-quoted JavaScript string literal. */
    private static String jsQuote(String text) {
        return "'" + text.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n") + "'";
    }

    private String renderMarkdownToHtml(String markdown) {
        if (markdown == null || markdown.isEmpty()) return "";
        // Convert LaTeX-style math delimiters to dollar-sign delimiters before parsing
        String converted = markdown.replaceAll("\\\\\\((.+?)\\\\\\)", "\\$$1\\$");
        converted = converted.replaceAll("(?s)\\\\\\[(.+?)\\\\\\]", "\\$\\$$1\\$\\$");
        // Apply GFM extras (emoji shortcodes, ~sub~ / ^sup^) before parsing.
        converted = MarkdownExtras.preprocessMarkdown(converted);
        Node document = mdParser.parse(converted);
        String html = mdRenderer.render(document);
        // Convert GitHub-style alert blockquotes (> [!NOTE] etc.) into styled callout divs.
        html = MarkdownExtras.postProcessHtml(html);
        // Replace non-BMP characters (emoji) with Twemoji SVG images
        return EmojiReplacer.replaceEmoji(html);
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("\n", "<br>");
    }

    private String buildSystemPrompt(String override, List<String> docIndexPaths) {
        String base;
        if (override != null && !override.isBlank()) {
            base = override.trim();
        } else try (var is = AIChatPanel.class.getResourceAsStream("/system_prompt.md")) {
            if (is != null) {
                base = new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
            } else {
                base = "You are an AI writing assistant.";
            }
        } catch (Exception e) {
            base = "You are an AI writing assistant.";
        }

        StringBuilder sb = new StringBuilder(base);

        // Append stripped HTML documentation (if any) directly into the system prompt
        if (docIndexPaths != null && !docIndexPaths.isEmpty()) {
            String docs = DocumentRetriever.loadAndStripDocuments(docIndexPaths);
            if (docs != null && !docs.isBlank()) {
                sb.append("\n\n# Reference Documentation\n");
                sb.append(docs);
            }
        }

        sb.append("\nResponses should be in ").append(AIChatMessages.get("aichat.languageName")).append(".");
        return sb.toString();
    }

    private String humanIconSrc() {
        return useWebView ? humanIconDataUri : humanIconFallbackUrl;
    }

    private String aiIconSrc() {
        return useWebView ? aiIconDataUri : aiIconFallbackUrl;
    }

    private static String loadIconAsDataUri(String resourcePath) {
        try (var is = AIChatPanel.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                byte[] bytes = is.readAllBytes();
                String base64 = java.util.Base64.getEncoder().encodeToString(bytes);
                return "data:image/png;base64," + base64;
            }
        } catch (Exception e) {
            // Fall through
        }
        return "";
    }

    private static String loadCssResource(boolean dark) {
        String path = dark ? "/ai_chat_dark.css" : "/ai_chat.css";
        try (var is = AIChatPanel.class.getResourceAsStream(path)) {
            if (is != null) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            // Fall through
        }
        return "";
    }

    /**
     * Returns true if running from exploded class files (i.e. an IDE) rather than a packaged JAR.
     */
    private static boolean isDeveloperMode() {
        var url = AIChatPanel.class.getResource("/system_prompt.md");
        return url != null && "file".equals(url.getProtocol());
    }

    /**
     * Write content to an owner-only (600) file in ~/.config/glowingcat (developer mode only).
     * A copy left in the home directory by older versions is moved there first.
     */
    private static void writeDevFile(String filename, String content) {
        try {
            java.nio.file.Path path = ConfigPaths.file(filename, "." + filename);
            ConfigPaths.writeString(path, content);
        } catch (Exception e) {
            // Non-fatal — developer convenience only
        }
    }

    /**
     * Copy bundled config files from resources/config/ to the user's Desktop
     * as "AI Config Examples" folder. Only runs once — skips if the folder already exists.
     */
    private static void installConfigToDesktop() {
        try {
            Path desktopDir = Path.of(System.getProperty("user.home"), "Desktop");
            if (!Files.isDirectory(desktopDir)) return;

            Path destDir = desktopDir.resolve("AI Config Examples");
            if (Files.exists(destDir)) return; // already installed

            // Read the index of config files
            var indexStream = AIChatPanel.class.getResourceAsStream("/config/config-index.txt");
            if (indexStream == null) return;

            List<String> filenames;
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(indexStream, StandardCharsets.UTF_8))) {
                filenames = reader.lines()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            }

            if (filenames.isEmpty()) return;

            Files.createDirectories(destDir);
            for (String filename : filenames) {
                var resStream = AIChatPanel.class.getResourceAsStream("/config/" + filename);
                if (resStream == null) continue;
                try (resStream) {
                    Files.copy(resStream, destDir.resolve(filename));
                }
            }
        } catch (Exception e) {
            // Non-fatal — best effort
        }
    }
}
