package de.fourteen.notes.infrastructure;

import de.fourteen.notes.domain.DomainException;
import de.fourteen.notes.domain.Scenario;
import de.fourteen.notes.domain.ScenarioReport;
import de.fourteen.notes.domain.ScenarioTitle;
import de.fourteen.notes.domain.Step;
import de.fourteen.notes.domain.Steps;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The port {@link ScenarioReport} on the JGiven HTML report in the jar. Its data files ({@code
 * jgivenReport.addZippedScenarios('<base64 of gzipped JSON>')}) hold the scenarios.
 */
@Component
class JGivenReport implements ScenarioReport {

    private static final Pattern ZIPPED = Pattern.compile("addZippedScenarios\\('([^']*)'\\)");
    private static final Map<String, String> KEYWORDS =
            Map.of(
                    "given", "Gegeben sei",
                    "when", "Wenn",
                    "then", "Dann",
                    "and", "Und",
                    "but", "Aber");

    private final JsonMapper json;
    private final String location;

    JGivenReport(
            JsonMapper json,
            @Value("${notes.report-data:classpath*:static/jgiven/data/*.js}") String location) {
        this.json = json;
        this.location = location;
    }

    @Override
    public Optional<Scenario> find(ScenarioTitle title) {
        return scenarios().stream().filter(scenario -> scenario.title().equals(title)).findFirst();
    }

    // Without a report (tests, bootTestRun) there is nothing to show.
    private List<Scenario> scenarios() {
        try {
            List<Scenario> scenarios = new ArrayList<>();
            for (Resource file : new PathMatchingResourcePatternResolver().getResources(location)) {
                scenarios.addAll(scenariosIn(file));
            }
            return scenarios;
        } catch (IOException e) {
            throw new DomainException(
                    DomainException.Kind.UPSTREAM_FAILED, "the acceptance report is unreadable");
        }
    }

    /** A data file holds one or more zipped blocks of scenarios. */
    private List<Scenario> scenariosIn(Resource file) throws IOException {
        String data = new String(file.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        List<Scenario> scenarios = new ArrayList<>();
        Matcher zipped = ZIPPED.matcher(data);
        while (zipped.find()) {
            scenarios.addAll(unzipped(zipped.group(1)));
        }
        return scenarios;
    }

    private List<Scenario> unzipped(String base64) throws IOException {
        try (InputStream in =
                new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(base64)))) {
            List<Scenario> scenarios = new ArrayList<>();
            for (JsonNode test : json.readTree(in).path("scenarios")) {
                for (JsonNode scenario : test.path("scenarios")) {
                    scenarios.add(toScenario(scenario));
                }
            }
            return scenarios;
        }
    }

    private static Scenario toScenario(JsonNode scenario) {
        List<Step> steps = new ArrayList<>();
        for (JsonNode step : scenario.path("scenarioCases").path(0).path("steps")) {
            if (step.path("depth").asInt() == 0) {
                steps.add(toStep(step.path("words")));
            }
        }
        return new Scenario(
                new ScenarioTitle(scenario.path("description").asString("")), new Steps(steps));
    }

    /** The keyword in German, then the words; an argument is quoted. */
    private static Step toStep(JsonNode words) {
        String keyword = words.path(0).path("value").asString("");
        StringBuilder line =
                new StringBuilder(KEYWORDS.getOrDefault(keyword.toLowerCase(Locale.ROOT), keyword));
        for (int i = 1; i < words.size(); i++) {
            line.append(' ').append(word(words.get(i)));
        }
        return new Step(line.toString());
    }

    private static String word(JsonNode word) {
        String value = word.path("value").asString("");
        return word.has("argumentInfo") ? "\"" + value + "\"" : value;
    }
}
