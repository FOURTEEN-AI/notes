// Reads the German Gherkin of an `## Acceptance criteria` comment into scenarios.

const KEYWORDS = {
  'gegeben sei': 'given',
  angenommen: 'given',
  wenn: 'when',
  dann: 'then',
  und: 'and',
  aber: 'but',
};
const STEP = new RegExp(`^(${Object.keys(KEYWORDS).join('|')})\\s+(.*)$`, 'i');

// A step text with its values as placeholders: `ich speichere "x"` -> text `ich speichere $`,
// params ['x']. Same shape as a step of the JGiven report.
export function parameterize(text) {
  const params = [];
  const replaced = text.replace(/"([^"]*)"/g, (_, value) => {
    params.push(value);
    return '$';
  });
  return { text: replaced.trim(), params };
}

// Returns scenarios: { title, tags: { manual, removed, replaces }, steps: [{ keyword, text, params }],
// cases }. A plain scenario has one case, its steps. A `Szenariogrundriss` has one case per row of
// its `Beispiele:` table: `<column>` in a step becomes the value of the row, as a parameter. `steps`
// are the steps of the first case.
// `manual` is the reason of `@manuell("<reason>")`, else null. `replaces` is the old title of a changed scenario (`@ersetzt("<old title>")`), else null.
export function parseGherkin(source) {
  const scenarios = [];
  let tags = [];
  let current = null;
  let columns = null; // the header of the Beispiele table that is being read, else null
  for (const raw of source.split(/\r?\n/)) {
    const line = raw.trim();
    if (line === '' || line.startsWith('#')) continue;
    if (current && /^Beispiele:/i.test(line)) {
      columns = [];
      continue;
    }
    if (columns && line.startsWith('|')) {
      const cells = line.slice(1, line.lastIndexOf('|')).split('|').map((cell) => cell.trim());
      if (columns.length === 0) columns.push(...cells);
      else current.examples.push(Object.fromEntries(columns.map((name, i) => [name, cells[i] ?? ''])));
      continue;
    }
    if (line.startsWith('@')) {
      tags.push(...line.match(/@[^\s(]+(\([^)]*\))?/g));
      continue;
    }
    const header = line.match(/^(?:Szenario|Szenariogrundriss):\s*(.+)$/i);
    if (header) {
      current = { title: header[1].trim(), tags: readTags(tags), steps: [], examples: [] };
      columns = null;
      scenarios.push(current);
      tags = [];
      continue;
    }
    const step = line.match(STEP);
    if (step && current) {
      current.steps.push({ keyword: KEYWORDS[step[1].toLowerCase()], text: step[2] });
    }
    // Everything else (Funktionalität, Hintergrund, descriptions) is not a scenario.
  }
  return scenarios.map(expand);
}

// The cases of a scenario: one per example row (a row is the values of its `<column>` placeholders).
function expand({ examples, steps, ...scenario }) {
  const rows = examples.length > 0 ? examples : [{}];
  const cases = rows.map((row) =>
    steps.map(({ keyword, text }) => ({
      keyword,
      ...parameterize(text.replace(/<([^>]+)>/g, (whole, name) => (name in row ? `"${row[name]}"` : whole))),
    })),
  );
  return { ...scenario, steps: cases[0], cases };
}

function readTags(tags) {
  const replaces = tags.find((tag) => tag.startsWith('@ersetzt('));
  const manual = tags.find((tag) => tag.startsWith('@manuell'));
  return {
    manual: manual ? manual.match(/^@manuell\("(.*)"\)$/)?.[1] ?? '' : null,
    removed: tags.includes('@entfällt'),
    replaces: replaces ? replaces.match(/^@ersetzt\("(.*)"\)$/)?.[1] ?? null : null,
  };
}
