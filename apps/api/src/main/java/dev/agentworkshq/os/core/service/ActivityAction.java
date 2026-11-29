package dev.agentworkshq.os.core.service;

/**
 * Something that can appear in the activity log. Part of the public interface of the core module.
 *
 * <p>A module registers its actions by declaring an enum that implements this interface. The name of
 * the constant is what gets stored, so it must be unique across modules, at most 40 characters long
 * and never renamed.
 */
public interface ActivityAction {

    String name();
}
