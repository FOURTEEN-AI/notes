import type { components } from './api';

// The types of the API come from the backend (frontend/src/api.d.ts, .github/api-types.sh).
type Schemas = components['schemas'];
export type Idea = Schemas['IdeaResponse'];
export type Message = Schemas['ChatMessageResponse'];
export type Scenario = Schemas['ScenarioResponse'];

export const statusLabels: Record<Idea['status'], string> = {
  REFINING: 'Refine-Agent arbeitet',
  WAITING_FOR_ANSWER: 'Rückfrage an dich',
  AGENT_WORKING: 'Agent arbeitet',
  REVIEW_RUNNING: 'Review läuft',
  READY_FOR_DEMO: 'Bereit für die Demo',
  WAITING_FOR_HUMAN: 'Wartet auf dich',
};
