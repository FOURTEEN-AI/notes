package de.fourteen.notes.domain;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The name of a git branch. */
public record Branch(String name) {

    private static final Pattern AGENT_BRANCH = Pattern.compile("agent/issue-(\\d+)");

    /** The branch the coding agent works on for an idea. */
    public static Branch ofAgent(IssueNumber issue) {
        return new Branch("agent/issue-" + issue.value());
    }

    /** The idea this branch implements, if it is the coding agent's branch. */
    public Optional<IssueNumber> agentIssue() {
        Matcher matcher = AGENT_BRANCH.matcher(name);
        return matcher.matches()
                ? Optional.of(new IssueNumber(Integer.parseInt(matcher.group(1))))
                : Optional.empty();
    }
}
