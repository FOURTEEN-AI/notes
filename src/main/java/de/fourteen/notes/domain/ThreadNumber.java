package de.fourteen.notes.domain;

/**
 * The number GitHub gives an issue or a pull request. They share one counter, so a comment, or the
 * title of a workflow run, names one by this number without saying which it is.
 */
public record ThreadNumber(int value) {}
