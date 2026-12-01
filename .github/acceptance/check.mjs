// The deterministic part of the check `acceptance`: do the acceptance tests of the pull request
// match the approved scenarios, as a delta against the tests of `main`?

import { parseGherkin } from './gherkin.mjs';
import { readReport } from './report.mjs';

const show = (step) => `${step.keyword} ${step.text} [${step.params.join(' | ')}]`;

function sameSteps(expected, actual) {
  return expected.length === actual.length && expected.every((s, i) => show(s) === show(actual[i]));
}

// A scenario or test without `cases` has just one, its steps.
const casesOf = (scenario) => scenario.cases ?? [scenario.steps];

// Same cases (one per example row of an outline) with the same steps.
function sameCases(expected, actual) {
  return expected.length === actual.length && expected.every((steps, i) => sameSteps(steps, actual[i]));
}

// Returns a list of findings (strings); empty means the tests match.
export function check({ criteria, base, head }) {
  const findings = [];
  const byTitle = (scenarios, where) => {
    const map = new Map();
    for (const scenario of scenarios) {
      if (map.has(scenario.title)) findings.push(`The title "${scenario.title}" exists twice ${where}`);
      map.set(scenario.title, scenario);
    }
    return map;
  };
  const before = byTitle(base, 'on main');
  const after = byTitle(head, 'in the pull request');
  const approved = parseGherkin(criteria);

  const expectedAdded = new Set();
  const expectedGone = new Set();
  for (const scenario of approved) {
    const { manual, removed, replaces } = scenario.tags;
    if (removed) {
      if (!before.has(scenario.title)) findings.push(`"${scenario.title}" is removed but does not exist on main`);
      expectedGone.add(scenario.title);
      continue;
    }
    if (replaces) {
      if (!before.has(replaces)) findings.push(`"${replaces}" is replaced but does not exist on main`);
      // A scenario that keeps its title and only changes its steps replaces itself.
      if (replaces !== scenario.title) expectedGone.add(replaces);
    } else if (before.has(scenario.title)) {
      findings.push(`"${scenario.title}" is new but exists on main already`);
    }
    expectedAdded.add(scenario.title);
    const test = after.get(scenario.title);
    if (!test) {
      findings.push(`"${scenario.title}" has no test`);
    } else if (manual !== null && !test.pending) {
      findings.push(`"${scenario.title}" is @manuell and its test must be @Pending`);
    } else if (manual !== null && test.reason !== manual) {
      findings.push(`The reason of "${scenario.title}" is "${manual}", the test says "${test.reason ?? ''}"`);
    } else if (manual === null && test.pending) {
      findings.push(`The test "${scenario.title}" is pending, but the scenario is not @manuell`);
    } else if (!sameCases(casesOf(scenario), casesOf(test))) {
      const [approvedCases, testCases] = [casesOf(scenario), casesOf(test)];
      const i = approvedCases.findIndex((steps, n) => !sameSteps(steps, testCases[n] ?? []));
      const note =
        approvedCases.length > 1 || testCases.length > 1
          ? ` (example ${i + 1}, ${approvedCases.length} approved, ${testCases.length} in the test)`
          : '';
      findings.push(
        `The steps of "${scenario.title}" differ from the approved ones${note}.\n` +
          `  approved: ${(approvedCases[i] ?? []).map(show).join(' / ')}\n  test:     ${(testCases[i] ?? []).map(show).join(' / ')}`,
      );
    }
  }

  for (const title of after.keys()) {
    if (!before.has(title) && !expectedAdded.has(title)) findings.push(`The test "${title}" is not an approved scenario`);
  }
  for (const [title, scenario] of before) {
    if (expectedAdded.has(title)) continue; // changed in place, compared with the approved steps above
    if (expectedGone.has(title)) {
      if (after.has(title)) findings.push(`The test "${title}" must be gone`);
    } else if (!after.has(title)) {
      findings.push(`The test "${title}" was removed outside the approved delta`);
    } else if (!sameCases(casesOf(scenario), casesOf(after.get(title)))) {
      findings.push(`The steps of "${title}" changed outside the approved delta`);
    } else if (Boolean(scenario.pending) !== Boolean(after.get(title).pending) || scenario.reason !== after.get(title).reason) {
      findings.push(`The test "${title}" became ${after.get(title).pending ? 'pending' : 'not pending'} outside the approved delta`);
    }
  }
  return findings;
}

// node check.mjs <criteria file> <report dir of main> <report dir of the pull request>
if (import.meta.main) {
  const { readFileSync } = await import('node:fs');
  const [criteria, base, head] = process.argv.slice(2);
  const findings = check({
    criteria: readFileSync(criteria, 'utf8'),
    base: readReport(base),
    head: readReport(head),
  });
  for (const finding of findings) console.log(`- ${finding}`);
  process.exit(findings.length === 0 ? 0 : 1);
}
