package de.fourteen.notes.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The acceptance criteria of an idea: the Gherkin block the refine agent proposes and the human
 * approves. The approved block is posted as the comment `## Acceptance criteria`.
 */
public final class AcceptanceCriteria {

    private static final String MARKER = "## Acceptance criteria";
    private static final Pattern BLOCK =
            Pattern.compile("```gherkin\\R(.*?)(?:\\R```|\\s*\\z)", Pattern.DOTALL);

    private static final Pattern REPLACES = Pattern.compile("@ersetzt\\(\"(.*)\"\\)");
    private static final Pattern SCENARIO =
            Pattern.compile("^(?:Szenario|Szenariogrundriss):\\s*(.+)$", Pattern.CASE_INSENSITIVE);

    private AcceptanceCriteria() {}

    /**
     * The content of the first ```gherkin block of a text, if it has a non-blank one. A block the
     * agent left unclosed runs to the end of the text, so the button the chat shows for it works.
     */
    public static Optional<Gherkin> gherkinBlock(CommentBody text) {
        Matcher matcher = BLOCK.matcher(text.value());
        return matcher.find() && !matcher.group(1).isBlank()
                ? Optional.of(new Gherkin(matcher.group(1)))
                : Optional.empty();
    }

    /**
     * The gherkin block of the newest `## Refine` comment, as long as no `## Acceptance criteria`
     * comment follows it (it is released already) and no `## Idea chat` answer (the human asked for
     * another round, the agent works on it): a proposal that the human can release now.
     */
    public static Optional<Gherkin> pendingProposal(List<Comment> comments) {
        for (Comment comment : comments.reversed()) {
            String body = comment.body().value();
            if (body.startsWith(MARKER) || body.startsWith(ChatMessage.HUMAN_MARKER)) {
                return Optional.empty();
            }
            if (body.startsWith("## Refine")) {
                return gherkinBlock(comment.body());
            }
        }
        return Optional.empty();
    }

    /**
     * The titles of the scenarios of {@code main} that a delta changes or removes: the title in
     * {@code @ersetzt("<old title>")}, and the title of a scenario tagged {@code @entfällt}.
     */
    public static List<ScenarioTitle> oldTitles(Gherkin gherkin) {
        List<ScenarioTitle> titles = new ArrayList<>();
        Tags tags = new Tags();
        for (String raw : gherkin.value().lines().toList()) {
            String line = raw.strip();
            tags.read(line);
            Matcher header = SCENARIO.matcher(line);
            if (header.find()) {
                tags.oldTitle(new ScenarioTitle(header.group(1).strip())).ifPresent(titles::add);
                tags = new Tags();
            }
        }
        return titles;
    }

    /** The tags above one scenario: the old scenario it replaces, and whether it is removed. */
    private static final class Tags {

        private @Nullable ScenarioTitle replaced;
        private boolean removed;

        void read(String line) {
            Matcher replaces = REPLACES.matcher(line);
            if (replaces.find()) {
                replaced = new ScenarioTitle(replaces.group(1));
            }
            removed |= line.startsWith("@") && line.contains("@entfällt");
        }

        /** The old title the scenario stands for: the one it replaces, or its own if removed. */
        Optional<ScenarioTitle> oldTitle(ScenarioTitle own) {
            if (replaced != null) {
                return Optional.of(replaced);
            }
            return removed ? Optional.of(own) : Optional.empty();
        }
    }

    public static CommentBody toComment(Gherkin gherkin) {
        return new CommentBody(MARKER + "\n\n```gherkin\n" + gherkin.value() + "\n```");
    }
}
