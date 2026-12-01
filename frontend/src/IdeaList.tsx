import type { Idea } from './ideaTypes';
import { statusLabels } from './ideaTypes';
import { MessageForm } from './MessageForm';

// All ideas, and the input for a new one.
export function IdeaList({
  ideas,
  error,
  onSelect,
  onSubmit,
}: {
  ideas: Idea[];
  error: string | null;
  onSelect: (number: number) => void;
  onSubmit: (text: string) => Promise<boolean>;
}) {
  return (
    <>
      <p className="hint">
        Schreib deine Idee als Nachricht: Sie wird ein Issue, ein Agent setzt sie um.
      </p>
      <ul className="idea-list">
        {ideas.map((idea) => (
          <li key={idea.number}>
            <button type="button" onClick={() => onSelect(idea.number)}>
              <span>
                #{idea.number} {idea.title}
              </span>
              <span className={`status ${idea.status.toLowerCase()}`}>
                {statusLabels[idea.status]}
              </span>
            </button>
          </li>
        ))}
      </ul>
      {error && <p className="error">{error}</p>}
      <MessageForm placeholder="Neue Idee …" onSend={onSubmit} />
    </>
  );
}
