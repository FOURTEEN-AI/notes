package de.fourteen.notes.domain;

/** A scenario of the acceptance tests: its title and its steps. */
public record Scenario(ScenarioTitle title, Steps steps) {}
