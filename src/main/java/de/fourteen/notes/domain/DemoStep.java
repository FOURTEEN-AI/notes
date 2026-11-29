package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/**
 * A step of the guided demo: what to do, what should happen, and optionally the element to
 * highlight. The coding agent writes them as a ```demo block in the pull request description.
 */
public record DemoStep(String action, @Nullable String expect, @Nullable String selector) {}
