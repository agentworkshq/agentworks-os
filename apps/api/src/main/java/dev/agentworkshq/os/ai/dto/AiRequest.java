package dev.agentworkshq.os.ai.dto;

/**
 * One chat completion for a provider.
 *
 * @param systemText      what the model is told to do
 * @param userText        the text to work on
 * @param jsonOnly        asks the provider for a JSON answer
 * @param maxOutputTokens the most tokens the answer may have
 */
public record AiRequest(String systemText, String userText, boolean jsonOnly, int maxOutputTokens) {}
