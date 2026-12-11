/**
 * AI module. Its features stay off unless a provider is configured. Other modules call
 * {@link dev.agentworkshq.os.ai.service.AiGateway}, which adds the limits, the safe wrapping of user text and
 * the checks of the answer around the provider. The module depends on the platform only through
 * the public interfaces of {@code core} and on {@code shared}, never on another feature module.
 */
package dev.agentworkshq.os.ai;
