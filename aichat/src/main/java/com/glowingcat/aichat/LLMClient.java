/*
 * (c) 2026 Glowing Cat Software
 */
package com.glowingcat.aichat;

import java.util.List;
import java.util.Map;

/**
 * Strategy interface for calling LLM APIs. Implementations handle
 * vendor-specific request formatting, authentication, and response parsing.
 */
public interface LLMClient {

    /**
     * Send a chat completion request to the LLM.
     *
     * @param messages     the full conversation history (list of role/content maps)
     * @param systemPrompt the system prompt text
     * @return the assistant's response content
     * @throws Exception if the request fails
     */
    String chat(List<Map<String, String>> messages, String systemPrompt) throws Exception;

    /** Whether this client can send tool definitions and return tool calls. */
    default boolean supportsTools() {
        return false;
    }

    /**
     * Send one agent step: the conversation so far plus the available tools. The reply
     * contains the model's text and any tool calls it wants run.
     *
     * @param systemPrompt the system prompt text
     * @param messages     the conversation (user, assistant and tool messages)
     * @param tools        tool definitions
     * @throws ToolsUnsupportedException if the model or server doesn't support tools
     * @throws Exception if the request fails
     */
    default AgentMessage.Reply chatWithTools(String systemPrompt, List<AgentMessage> messages,
                                             List<AgentTools.ToolSpec> tools) throws Exception {
        throw new ToolsUnsupportedException("This AI vendor does not support tools.");
    }

    /** Thrown when the model or server rejects a request because it doesn't support tools. */
    class ToolsUnsupportedException extends Exception {
        public ToolsUnsupportedException(String message) {
            super(message);
        }
    }
}
