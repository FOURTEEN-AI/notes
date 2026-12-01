package de.fourteen.notes.application;

import de.fourteen.notes.domain.AcceptanceCriteria;
import de.fourteen.notes.domain.ActiveRuns;
import de.fourteen.notes.domain.Branch;
import de.fourteen.notes.domain.ChatMessage;
import de.fourteen.notes.domain.CheckState;
import de.fourteen.notes.domain.Checks;
import de.fourteen.notes.domain.Comment;
import de.fourteen.notes.domain.DomainException;
import de.fourteen.notes.domain.GitHub;
import de.fourteen.notes.domain.Idea;
import de.fourteen.notes.domain.IdeaPreview;
import de.fourteen.notes.domain.IdeaStatus;
import de.fourteen.notes.domain.Issue;
import de.fourteen.notes.domain.IssueNumber;
import de.fourteen.notes.domain.PullRequest;
import de.fourteen.notes.domain.Scenario;
import de.fourteen.notes.domain.ScenarioReport;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Feature ideas and their chats, all kept on GitHub. */
@Service
public class IdeaService {

    private final GitHub github;
    private final ScenarioReport report;

    IdeaService(GitHub github, ScenarioReport report) {
        this.github = github;
        this.report = report;
    }

    public List<Idea> list() {
        List<Issue> issues = github.openIdeaIssues();
        Map<Branch, PullRequest> pullRequests =
                github.openPullRequests().stream()
                        .collect(
                                Collectors.toMap(
                                        PullRequest::branch, Function.identity(), (a, b) -> a));
        ActiveRuns agentRuns = github.activeAgentRuns();
        ActiveRuns refineRuns = github.activeRefineRuns();
        return issues.stream()
                .map(issue -> {
                    if (issue.refining()) {
                        return new Idea(
                                issue.number(),
                                issue.title(),
                                issue.body(),
                                IdeaStatus.refine(refineRuns.includes(issue.number())),
                                new IdeaPreview.None());
                    }
                    PullRequest pr = pullRequests.get(issue.branch());
                    if (pr == null) {
                        return new Idea(
                                issue.number(),
                                issue.title(),
                                issue.body(),
                                IdeaStatus.withoutPullRequest(agentRuns.includes(issue.number())),
                                new IdeaPreview.None());
                    }
                    boolean running =
                            agentRuns.includes(issue.number()) || agentRuns.includes(pr.number());
                    Checks checks = github.checks(pr.sha());
                    return new Idea(
                            issue.number(),
                            issue.title(),
                            issue.body(),
                            IdeaStatus.of(running, checks),
                            checks.preview() == CheckState.SUCCESS
                                    ? new IdeaPreview.Ready(issue.previewUrl())
                                    : new IdeaPreview.Deploying(issue.previewUrl()));
                })
                .toList();
    }

    public Idea create(String title, String description) {
        if (title == null || title.isBlank()) {
            throw new DomainException(DomainException.Kind.INVALID, "title must not be blank");
        }
        String body = description == null ? "" : description;
        Issue issue = github.createIssue(title.strip(), body);
        return new Idea(
                issue.number(), issue.title(), body, IdeaStatus.REFINING, new IdeaPreview.None());
    }

    public List<ChatMessage> messages(int number) {
        return github.comments(new IssueNumber(number).thread()).stream()
                .map(ChatMessage::of)
                .flatMap(Optional::stream)
                .toList();
    }

    public ChatMessage reply(int number, String text) {
        if (text == null || text.isBlank()) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
        ChatMessage message = ChatMessage.fromHuman(text.strip());
        github.comment(new IssueNumber(number).thread(), message.toComment());
        return message;
    }

    /**
     * The old versions, from the report of {@code main}, of the scenarios that the newest proposal
     * of the refine agent changes or removes.
     */
    public List<Scenario> previousScenarios(int number) {
        return github.comments(new IssueNumber(number).thread()).stream()
                .map(Comment::body)
                .filter(body -> body.startsWith("## Refine"))
                .reduce((first, second) -> second)
                .flatMap(AcceptanceCriteria::gherkinBlock)
                .stream()
                .flatMap(gherkin -> AcceptanceCriteria.oldTitles(gherkin).stream())
                .flatMap(title -> report.find(title).stream())
                .toList();
    }

    /**
     * Releases the idea with the acceptance criteria the refine agent proposed last: copies its
     * gherkin block into a comment `## Acceptance criteria`, then swaps `refine` for `agent`. The
     * scenarios stay in that comment; they never land in the repository. Refused when there is no
     * pending proposal: none yet, already released (a second click), or an answer in the chat is
     * newer than it.
     */
    public void approve(int number) {
        String proposal =
                AcceptanceCriteria.pendingProposal(
                                github.comments(new IssueNumber(number).thread()))
                        .orElseThrow(() ->
                                new DomainException(
                                        DomainException.Kind.CONFLICT,
                                        "there is no pending proposal to approve"));
        github.comment(new IssueNumber(number).thread(), AcceptanceCriteria.toComment(proposal));
        github.release(new IssueNumber(number));
    }
}
