import type { RefObject } from 'react';
import type { Idea, Message, Scenario } from './ideaTypes';
import { statusLabels } from './ideaTypes';
import { MessageForm } from './MessageForm';

// The chat of one idea: its description, the messages, the old scenarios that the last proposal
// changes, the button that releases it and the input for an answer.
export function IdeaChat({
  idea,
  messages,
  previous,
  error,
  chat,
  onApprove,
  onReply,
}: {
  idea: Idea;
  messages: Message[];
  previous: Scenario[];
  error: string | null;
  chat: RefObject<HTMLUListElement | null>;
  onApprove: () => void;
  onReply: (text: string) => Promise<boolean>;
}) {
  const last = messages.at(-1);
  const proposed = last?.author === 'AGENT' && last.text.includes('```gherkin');
  return (
    <>
      <h2 className="idea-title">
        #{idea.number} {idea.title}
      </h2>
      <p className="idea-status">
        <span className={`status ${idea.status.toLowerCase()}`}>{statusLabels[idea.status]}</span>
        {idea.previewUrl && !idea.previewReady && (
          <span className="status"> · Preview wird vorbereitet</span>
        )}
      </p>
      <ul className="chat" ref={chat}>
        <li>
          <p className="bubble me">{idea.description || idea.title}</p>
        </li>
        {messages.map((message, index) => (
          <li key={index}>
            <p className={`bubble ${message.author.toLowerCase()}`}>{message.text}</p>
          </li>
        ))}
        {idea.previewUrl && idea.previewReady && (
          <li>
            <p className="bubble agent">
              Die Preview ist bereit:{' '}
              <a href={idea.previewUrl} target="_blank" rel="noreferrer">
                {idea.previewUrl}
              </a>
            </p>
          </li>
        )}
      </ul>
      {previous.length > 0 && (
        <details className="previous" open>
          <summary>Bisher (aus dem Report von main)</summary>
          {previous.map((scenario) => (
            <section key={scenario.title}>
              <h3>{scenario.title}</h3>
              <ul>
                {scenario.steps.map((step, index) => (
                  <li key={index}>{step}</li>
                ))}
              </ul>
            </section>
          ))}
        </details>
      )}
      {error && <p className="error">{error}</p>}
      {idea.status === 'WAITING_FOR_ANSWER' && proposed && (
        <button type="button" className="approve" onClick={onApprove}>
          Freigeben
        </button>
      )}
      {(idea.status === 'REFINING' || idea.status === 'WAITING_FOR_ANSWER') && (
        <MessageForm placeholder="Antworte dem Refine-Agent …" onSend={onReply} />
      )}
    </>
  );
}
