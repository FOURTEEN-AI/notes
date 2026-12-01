package de.fourteen.notes.domain;

/**
 * The preview app of an idea: there is none until a pull request exists, then it is deployed, then
 * it is ready. An address without a pull request, or a ready preview without an address, cannot be
 * expressed.
 */
public sealed interface IdeaPreview {

    /** No pull request yet. */
    record None() implements IdeaPreview {}

    /** The pull request exists; its preview app is not deployed yet. */
    record Deploying(String url) implements IdeaPreview {}

    /** The preview app is deployed. */
    record Ready(String url) implements IdeaPreview {}
}
