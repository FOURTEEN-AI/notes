package de.fourteen.notes.application;

import com.fasterxml.jackson.annotation.JsonProperty;
import de.fourteen.notes.domain.AcceptanceCriteria;
import de.fourteen.notes.domain.CheckState;
import de.fourteen.notes.domain.Checks;
import de.fourteen.notes.domain.CommentBody;
import de.fourteen.notes.domain.CssSelector;
import de.fourteen.notes.domain.DemoStep;
import de.fourteen.notes.domain.DemoText;
import de.fourteen.notes.domain.DomainException;
import de.fourteen.notes.domain.Gherkin;
import de.fourteen.notes.domain.GitHub;
import de.fourteen.notes.domain.IssueNumber;
import de.fourteen.notes.domain.PullRequest;
import de.fourteen.notes.domain.PullRequestNumber;
import de.fourteen.notes.domain.PullRequestState;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * The pull request that this preview app was deployed from (env PULL_REQUEST, set by ci.yml), its
 * checks, feedback and merge. Without PULL_REQUEST everything here is NOT_FOUND.
 */
@Service
public class PreviewService {

    /**
     * deployedSha is the commit this app runs (env PULL_REQUEST_SHA, set by ci.yml). A page that
     * was loaded from another commit offers to reload. proposal is the gherkin block of an amended
     * delta that the coding agent proposed in the chat of the idea (number issue) and that the
     * human has not released yet; null if there is none.
     */
    public record Preview(
            int number,
            String title,
            PullRequestState state,
            @Nullable String deployedSha,
            CheckState build,
            CheckState review,
            CheckState acceptance,
            boolean mergeable,
            List<DemoStep> demo,
            @Nullable Integer issue,
            @Nullable String proposal) {}

    /** A step as the coding agent writes it in the ```demo block (format in CLAUDE.md). */
    private record WrittenStep(
            @JsonProperty("do") @Nullable String action,
            @Nullable String expect,
            @Nullable String selector) {}

    // The coding agent starts on comments with this marker (agent.yml).
    private static final String FEEDBACK_MARKER = "## Human feedback";

    private static final Pattern DEMO_BLOCK =
            Pattern.compile("^```demo[ \\t]*\\R(.*?)^```", Pattern.DOTALL | Pattern.MULTILINE);

    private final GitHub github;
    private final JsonMapper json;
    private final Integer pullRequest;
    private final @Nullable String deployedSha;

    PreviewService(
            GitHub github,
            JsonMapper json,
            @Value("${pull-request:#{null}}") Integer pullRequest,
            @Value("${pull-request-sha:#{null}}") @Nullable String deployedSha) {
        this.github = github;
        this.json = json;
        this.pullRequest = pullRequest;
        this.deployedSha = deployedSha;
    }

    public boolean isPreview() {
        return pullRequest != null;
    }

    public Preview get() {
        PullRequest pr = github.pullRequest(number());
        Checks checks = github.checks(pr.sha());
        Optional<IssueNumber> issue = pr.open() ? pr.issue() : Optional.empty();
        return new Preview(
                pr.number().value(),
                pr.title().value(),
                pr.state(),
                deployedSha,
                checks.build(),
                checks.review(),
                checks.acceptance(),
                pr.open() && checks.green(),
                demo(pr.body().value()),
                issue.map(IssueNumber::value).orElse(null),
                issue.flatMap(idea ->
                                AcceptanceCriteria.pendingProposal(github.comments(idea.thread())))
                        .map(Gherkin::value)
                        .orElse(null));
    }

    public void feedback(String text) {
        if (text == null || text.isBlank()) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
        github.comment(number().thread(), new CommentBody(FEEDBACK_MARKER + "\n\n" + text.strip()));
    }

    /**
     * The token belongs to an admin and could bypass the branch protection, so the app checks the
     * required checks itself, on exactly the commit it merges.
     */
    public void merge() {
        PullRequest pr = github.pullRequest(number());
        if (!pr.open() || !github.checks(pr.sha()).green()) {
            throw new DomainException(
                    DomainException.Kind.CONFLICT,
                    "build, review and acceptance must be green on an open pull request");
        }
        github.merge(pr.number(), pr.sha());
    }

    /** The steps of the ```demo block. Without a valid block there is no tour, not an error. */
    private List<DemoStep> demo(String body) {
        Matcher block = DEMO_BLOCK.matcher(body);
        if (!block.find()) {
            return List.of();
        }
        try {
            return Arrays.stream(json.readValue(block.group(1), WrittenStep[].class))
                    .filter(step ->
                            step != null && step.action() != null && !step.action().isBlank())
                    .map(step ->
                            new DemoStep(
                                    new DemoText(step.action()),
                                    step.expect() == null ? null : new DemoText(step.expect()),
                                    step.selector() == null
                                            ? null
                                            : new CssSelector(step.selector())))
                    .toList();
        } catch (JacksonException e) {
            return List.of();
        }
    }

    private PullRequestNumber number() {
        if (pullRequest == null) {
            throw new DomainException(DomainException.Kind.NOT_FOUND, "not a preview app");
        }
        return new PullRequestNumber(pullRequest);
    }
}
