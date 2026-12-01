package de.fourteen.notes.domain;

import java.util.Optional;

/**
 * A message in the chat of an idea: an issue comment that starts with one of two markers. The
 * author is the human or the refine agent.
 */
public record ChatMessage(ChatAuthor author, ChatText text) {

    // The refine agent starts on comments with the human marker (refine.yml) and writes the other.
    static final String HUMAN_MARKER = "## Idea chat";
    private static final String REFINE_MARKER = "## Refine";

    public static ChatMessage fromHuman(ChatText text) {
        return new ChatMessage(ChatAuthor.ME, text);
    }

    /** Empty for a comment that is not part of the chat. */
    public static Optional<ChatMessage> of(Comment comment) {
        String body = comment.body().value();
        if (body.startsWith(HUMAN_MARKER)) {
            return message(ChatAuthor.ME, body.substring(HUMAN_MARKER.length()));
        }
        if (body.startsWith(REFINE_MARKER)) {
            return message(ChatAuthor.AGENT, body.substring(REFINE_MARKER.length()));
        }
        return Optional.empty();
    }

    /** A marker without a text says nothing and is no message. */
    private static Optional<ChatMessage> message(ChatAuthor author, String text) {
        return text.isBlank()
                ? Optional.empty()
                : Optional.of(new ChatMessage(author, ChatText.of(text)));
    }

    /** The comment body that posts a message of the human. */
    public CommentBody toComment() {
        return new CommentBody(HUMAN_MARKER + "\n\n" + text.value());
    }
}
