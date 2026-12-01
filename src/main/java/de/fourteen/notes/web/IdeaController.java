package de.fourteen.notes.web;

import de.fourteen.notes.application.IdeaService;
import de.fourteen.notes.domain.ChatAuthor;
import de.fourteen.notes.domain.ChatMessage;
import de.fourteen.notes.domain.Idea;
import de.fourteen.notes.domain.IdeaPreview;
import de.fourteen.notes.domain.IdeaStatus;
import de.fourteen.notes.domain.Scenario;
import de.fourteen.notes.domain.Step;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ideas")
class IdeaController {

    record NewIdea(String title, String description) {}

    record NewMessage(String text) {}

    /**
     * An idea with its preview as the frontend reads it: the address once a pull request exists,
     * and whether the preview app is deployed.
     */
    record IdeaResponse(
            int number,
            String title,
            String description,
            IdeaStatus status,
            @Nullable String previewUrl,
            boolean previewReady) {

        static IdeaResponse of(Idea idea) {
            return switch (idea.preview()) {
                case IdeaPreview.None none -> response(idea, null, false);
                case IdeaPreview.Deploying deploying ->
                        response(idea, deploying.url().value(), false);
                case IdeaPreview.Ready ready -> response(idea, ready.url().value(), true);
            };
        }

        private static IdeaResponse response(Idea idea, @Nullable String url, boolean ready) {
            return new IdeaResponse(
                    idea.number().value(),
                    idea.title().value(),
                    idea.description().value(),
                    idea.status(),
                    url,
                    ready);
        }
    }

    /** The steps as a plain list, as the idea chat shows them. */
    record ScenarioResponse(String title, List<String> steps) {

        static ScenarioResponse of(Scenario scenario) {
            return new ScenarioResponse(
                    scenario.title().value(),
                    scenario.steps().values().stream().map(Step::value).toList());
        }
    }

    /** A message of the idea chat. */
    record ChatMessageResponse(ChatAuthor author, String text) {

        static ChatMessageResponse of(ChatMessage message) {
            return new ChatMessageResponse(message.author(), message.text().value());
        }
    }

    private final IdeaService ideas;

    IdeaController(IdeaService ideas) {
        this.ideas = ideas;
    }

    @GetMapping
    List<IdeaResponse> list() {
        return ideas.list().stream().map(IdeaResponse::of).toList();
    }

    // JSON only, like all writes (see SecurityConfiguration).
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    IdeaResponse create(@RequestBody NewIdea idea) {
        return IdeaResponse.of(ideas.create(idea.title(), idea.description()));
    }

    @GetMapping("/{number}/messages")
    List<ChatMessageResponse> messages(@PathVariable int number) {
        return ideas.messages(number).stream().map(ChatMessageResponse::of).toList();
    }

    @GetMapping("/{number}/previous-scenarios")
    List<ScenarioResponse> previousScenarios(@PathVariable int number) {
        return ideas.previousScenarios(number).stream().map(ScenarioResponse::of).toList();
    }

    @PostMapping(value = "/{number}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ChatMessageResponse reply(@PathVariable int number, @RequestBody NewMessage message) {
        return ChatMessageResponse.of(ideas.reply(number, message.text()));
    }

    @PostMapping(value = "/{number}/approval", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@PathVariable int number) {
        ideas.approve(number);
    }
}
