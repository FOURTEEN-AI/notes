package de.fourteen.notes.domain;

import java.util.List;

/** The steps of a scenario, in the order the scenario states them. */
public record Steps(List<String> values) {

    public Steps {
        values = List.copyOf(values);
    }
}
