package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/**
 * The preview app that this process is, if it is one: the pull request it shows and the commit it
 * runs (both set by ci.yml). Production is no preview app and has neither.
 */
public record PreviewApp(
        @Nullable PullRequestNumber pullRequest, @Nullable CommitSha deployedCommit) {

    public boolean isPreview() {
        return pullRequest != null;
    }
}
