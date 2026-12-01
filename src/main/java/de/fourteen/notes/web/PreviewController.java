package de.fourteen.notes.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import de.fourteen.notes.application.PreviewService;
import de.fourteen.notes.domain.CheckState;
import de.fourteen.notes.domain.CssSelector;
import de.fourteen.notes.domain.DemoStep;
import de.fourteen.notes.domain.DemoText;
import de.fourteen.notes.domain.PullRequestState;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The bar of a preview app. Outside a preview app everything here is 404, except the GET, which is
 * 204.
 */
@RestController
@RequestMapping("/api/preview")
class PreviewController {

    record PreviewResponse(
            int number,
            String title,
            PullRequestState state,
            @Nullable String deployedSha,
            CheckState build,
            CheckState review,
            CheckState acceptance,
            boolean mergeable,
            List<DemoStepResponse> demo,
            @Nullable Integer issue,
            @Nullable String proposal) {}

    /** Named like in the ```demo block, which the frontend shows as it is. */
    record DemoStepResponse(
            @JsonProperty("do") String action, @Nullable String expect, @Nullable String selector) {

        static DemoStepResponse of(DemoStep step) {
            DemoText expect = step.expect();
            CssSelector selector = step.selector();
            return new DemoStepResponse(
                    step.action().value(),
                    expect == null ? null : expect.value(),
                    selector == null ? null : selector.value());
        }
    }

    record Feedback(String text) {}

    private final PreviewService preview;

    PreviewController(PreviewService preview) {
        this.preview = preview;
    }

    @GetMapping
    ResponseEntity<PreviewResponse> get() {
        // 204 instead of 404: the browser logs every 404, and every production page asks.
        if (!preview.isPreview()) return ResponseEntity.noContent().build();
        PreviewService.Preview p = preview.get();
        return ResponseEntity.ok(
                new PreviewResponse(
                        p.number(),
                        p.title(),
                        p.state(),
                        p.deployedSha(),
                        p.build(),
                        p.review(),
                        p.acceptance(),
                        p.mergeable(),
                        p.demo().stream().map(DemoStepResponse::of).toList(),
                        p.issue(),
                        p.proposal()));
    }

    @PostMapping(path = "/feedback", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    void feedback(@RequestBody Feedback feedback) {
        preview.feedback(feedback.text());
    }

    @PostMapping(path = "/merge", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void merge() {
        preview.merge();
    }
}
