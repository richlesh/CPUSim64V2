/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import java.util.List;

/**
 * A vendor-neutral message in an agent (tool-calling) conversation. Each {@link LLMClient}
 * converts these to its own wire format.
 *
 * <ul>
 *   <li>{@code user} / {@code assistant}: {@link #text} holds the content. An assistant
 *       message may also carry {@link #toolCalls}.</li>
 *   <li>{@code tool}: the result of one tool call; {@link #toolCallId} links it to the
 *       call and {@link #text} holds the result.</li>
 * </ul>
 */
public record AgentMessage(String role, String text, List<ToolCall> toolCalls, String toolCallId) {

    public static AgentMessage user(String text) {
        return new AgentMessage("user", text, List.of(), null);
    }

    public static AgentMessage assistant(String text, List<ToolCall> toolCalls) {
        return new AgentMessage("assistant", text, toolCalls == null ? List.of() : List.copyOf(toolCalls), null);
    }

    public static AgentMessage toolResult(String toolCallId, String result) {
        return new AgentMessage("tool", result, List.of(), toolCallId);
    }

    /**
     * A tool call requested by the model.
     *
     * @param id            the vendor's call id (echoed back with the result)
     * @param name          the tool name
     * @param argumentsJson the arguments as a JSON object string
     */
    public record ToolCall(String id, String name, String argumentsJson) {}

    /** The model's reply to one agent step: text, plus any tool calls it wants run. */
    public record Reply(String text, List<ToolCall> toolCalls) {
        public boolean hasToolCalls() {
            return toolCalls != null && !toolCalls.isEmpty();
        }
    }
}
