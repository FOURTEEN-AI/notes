package de.fourteen.notes.domain;

/** A scenario of the acceptance tests: its title and its steps, each as the report words it. */
public record Scenario(String title, Steps steps) {}
