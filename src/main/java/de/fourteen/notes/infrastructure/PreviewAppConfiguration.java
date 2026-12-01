package de.fourteen.notes.infrastructure;

import de.fourteen.notes.domain.CommitSha;
import de.fourteen.notes.domain.PreviewApp;
import de.fourteen.notes.domain.PullRequestNumber;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Which preview app this is: the env PULL_REQUEST and PULL_REQUEST_SHA that ci.yml sets. */
@Configuration
class PreviewAppConfiguration {

    @Bean
    PreviewApp previewApp(
            @Value("${pull-request:#{null}}") @Nullable Integer pullRequest,
            @Value("${pull-request-sha:#{null}}") @Nullable String sha) {
        return new PreviewApp(
                pullRequest == null ? null : new PullRequestNumber(pullRequest),
                sha == null ? null : new CommitSha(sha));
    }
}
