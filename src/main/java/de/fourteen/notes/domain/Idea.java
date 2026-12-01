package de.fourteen.notes.domain;

/**
 * A feature idea: a GitHub issue with the label `refine` (the refine agent asks back) or `agent`
 * (the coding agent works on it). The chat of an idea starts with its description.
 */
public record Idea(
        IssueNumber number,
        IdeaTitle title,
        IdeaDescription description,
        IdeaStatus status,
        IdeaPreview preview) {}
