package de.fourteen.notes.infrastructure;

import de.fourteen.notes.domain.ActiveRuns;
import de.fourteen.notes.domain.Checks;
import de.fourteen.notes.domain.Comment;
import de.fourteen.notes.domain.CommentBody;
import de.fourteen.notes.domain.CommitSha;
import de.fourteen.notes.domain.DomainException;
import de.fourteen.notes.domain.GitHub;
import de.fourteen.notes.domain.IdeaDescription;
import de.fourteen.notes.domain.IdeaTitle;
import de.fourteen.notes.domain.Issue;
import de.fourteen.notes.domain.IssueNumber;
import de.fourteen.notes.domain.PullRequest;
import de.fourteen.notes.domain.PullRequestNumber;
import de.fourteen.notes.domain.ThreadNumber;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/** The port {@link GitHub} on the GitHub REST API. */
@Component
class GitHubClient implements GitHub {

    // run-name of agent.yml: "Agent #<issue or pull request number>", of refine.yml: "Refine
    // #<issue>".
    private static final Pattern AGENT_RUN = Pattern.compile("^Agent #(\\d+)$");
    private static final Pattern REFINE_RUN = Pattern.compile("^Refine #(\\d+)$");

    private final GitHubProperties properties;
    private final RestClient rest;

    GitHubClient(GitHubProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.rest =
                builder.baseUrl(properties.apiUrl() + "/repos/" + properties.repository())
                        .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                        .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                        .defaultHeaders(headers -> {
                            if (properties.configured()) {
                                headers.setBearerAuth(properties.token());
                            }
                        })
                        .build();
    }

    @Override
    public Issue createIssue(IdeaTitle title, IdeaDescription body) {
        JsonNode issue =
                call(() ->
                        rest.post()
                                .uri("/issues")
                                .body(
                                        Map.of(
                                                "title", title.value(),
                                                "body", body.value(),
                                                "labels", List.of("refine")))
                                .retrieve()
                                .body(JsonNode.class));
        return GitHubJson.toIssue(issue);
    }

    @Override
    public List<Issue> openIdeaIssues() {
        return get("/issues?state=open&per_page=100").values().stream()
                // The issues endpoint lists pull requests too.
                .filter(item -> !item.has("pull_request"))
                .filter(item ->
                        GitHubJson.hasLabel(item, "refine") || GitHubJson.hasLabel(item, "agent"))
                .map(GitHubJson::toIssue)
                .toList();
    }

    @Override
    public List<PullRequest> openPullRequests() {
        return get("/pulls?state=open&per_page=100").values().stream()
                .map(GitHubJson::toPullRequest)
                .toList();
    }

    @Override
    public PullRequest pullRequest(PullRequestNumber number) {
        return GitHubJson.toPullRequest(get("/pulls/{number}", number.value()));
    }

    @Override
    public ActiveRuns activeAgentRuns() {
        return activeRuns("agent.yml", AGENT_RUN);
    }

    @Override
    public ActiveRuns activeRefineRuns() {
        return activeRuns("refine.yml", REFINE_RUN);
    }

    @Override
    public List<Comment> comments(ThreadNumber number) {
        return get("/issues/{number}/comments?per_page=100", number.value()).values().stream()
                .map(item -> new Comment(new CommentBody(item.path("body").asString(""))))
                .toList();
    }

    private ActiveRuns activeRuns(String workflow, Pattern runName) {
        JsonNode runs = get("/actions/workflows/{workflow}/runs?per_page=30", workflow);
        Set<ThreadNumber> numbers = new HashSet<>();
        for (JsonNode run : runs.get("workflow_runs").values()) {
            Matcher matcher = runName.matcher(run.path("display_title").asString(""));
            if (!"completed".equals(run.path("status").asString()) && matcher.matches()) {
                numbers.add(new ThreadNumber(Integer.parseInt(matcher.group(1))));
            }
        }
        return new ActiveRuns(numbers);
    }

    @Override
    public Checks checks(CommitSha sha) {
        return GitHubJson.toChecks(get("/commits/{sha}/check-runs?per_page=100", sha.value()));
    }

    @Override
    public void comment(ThreadNumber number, CommentBody body) {
        call(() ->
                rest.post()
                        .uri("/issues/{number}/comments", number.value())
                        .body(Map.of("body", body.value()))
                        .retrieve()
                        .toBodilessEntity());
    }

    @Override
    public void release(IssueNumber number) {
        call(() ->
                rest.post()
                        .uri("/issues/{number}/labels", number.value())
                        .body(Map.of("labels", List.of("agent")))
                        .retrieve()
                        .toBodilessEntity());
        call(() ->
                rest.delete()
                        .uri("/issues/{number}/labels/refine", number.value())
                        .retrieve()
                        .toBodilessEntity());
    }

    @Override
    public void merge(PullRequestNumber number, CommitSha sha) {
        call(() ->
                rest.put()
                        .uri("/pulls/{number}/merge", number.value())
                        .body(Map.of("sha", sha.value(), "merge_method", "squash"))
                        .retrieve()
                        .toBodilessEntity());
    }

    private JsonNode get(String uri, Object... variables) {
        return call(() -> rest.get().uri(uri, variables).retrieve().body(JsonNode.class));
    }

    private <T> T call(Supplier<T> request) {
        if (!properties.configured()) {
            throw new DomainException(DomainException.Kind.UNAVAILABLE, "GitHub is not configured");
        }
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            throw failure(e.getStatusCode().value());
        } catch (RestClientException e) {
            throw failure(0);
        }
    }

    /**
     * 405: not mergeable, 409: the head changed. Both mean "look again". Anything else is not
     * passed on: GitHub's response is not meant for the browser.
     */
    private static DomainException failure(int status) {
        if (status == 405 || status == 409) {
            return new DomainException(DomainException.Kind.CONFLICT, "GitHub refused");
        }
        return new DomainException(DomainException.Kind.UPSTREAM_FAILED, "GitHub request failed");
    }
}
