package de.fourteen.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GitHubNumbersTest {

    @Test
    void the_branch_of_an_idea_names_its_issue_and_back() {
        Branch branch = Branch.ofAgent(new IssueNumber(16));

        assertThat(branch.name()).isEqualTo("agent/issue-16");
        assertThat(branch.agentIssue()).contains(new IssueNumber(16));
    }

    @Test
    void a_branch_of_somebody_else_has_no_idea() {
        assertThat(new Branch("main").agentIssue()).isEqualTo(Optional.empty());
        assertThat(new Branch("dependabot/gradle/foo-1.2").agentIssue()).isEmpty();
        assertThat(new Branch("agent/issue-16-fix").agentIssue()).isEmpty();
    }

    @Test
    void a_pull_request_knows_the_idea_of_its_branch() {
        PullRequest pr =
                new PullRequest(
                        new PullRequestNumber(17),
                        new PullRequestTitle("feat"),
                        new PullRequestBody(""),
                        new Url("https://example.test/pull/17"),
                        Branch.ofAgent(new IssueNumber(16)),
                        new CommitSha("abc"),
                        PullRequestState.OPEN);

        assertThat(pr.issue()).contains(new IssueNumber(16));
    }

    @Test
    void active_runs_name_an_issue_or_a_pull_request_by_its_number() {
        ActiveRuns runs = new ActiveRuns(Set.of(new ThreadNumber(16), new ThreadNumber(17)));

        assertThat(runs.includes(new IssueNumber(16))).isTrue();
        assertThat(runs.includes(new PullRequestNumber(17))).isTrue();
        assertThat(runs.includes(new IssueNumber(18))).isFalse();
    }

    @Test
    void an_issue_number_and_a_pull_request_number_are_different_things() {
        assertThat((Object) new IssueNumber(5)).isNotEqualTo(new PullRequestNumber(5));
        assertThat(new IssueNumber(5).thread()).isEqualTo(new PullRequestNumber(5).thread());
    }
}
