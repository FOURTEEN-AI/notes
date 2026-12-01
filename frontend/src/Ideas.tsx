import { useEffect, useRef, useState } from 'react';
import { IdeaChat } from './IdeaChat';
import { IdeaList } from './IdeaList';
import type { Idea, Message, Scenario } from './ideaTypes';

// Each idea is a GitHub issue with the label `refine` or `agent`. Hidden when GitHub is not configured (503)
// and in a preview app (/api/preview answers there): ideas are submitted in production only.
// A button opens them in a dialog, so they stay apart from the notes.
export function Ideas() {
  const [ideas, setIdeas] = useState<Idea[] | null>(null);
  const [messages, setMessages] = useState<Message[]>([]);
  const [previous, setPrevious] = useState<Scenario[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [open, setOpen] = useState(false);
  // The idea whose chat is shown; null shows the list of all ideas.
  const [selected, setSelected] = useState<number | null>(null);
  const dialog = useRef<HTMLDialogElement>(null);
  const chat = useRef<HTMLUListElement>(null);

  async function load() {
    const response = await fetch('/api/ideas');
    if (response.status === 503) return;
    if (!response.ok) {
      setError('Ideen konnten nicht geladen werden.');
      return;
    }
    setError(null);
    setIdeas((await response.json()) as Idea[]);
  }

  // Loaded once for the count on the button, polled only while the dialog is open. `?idee=<n>`
  // (the link in the preview bar) opens the chat of that idea right away.
  useEffect(() => {
    fetch('/api/preview')
      .then((preview) => {
        if (preview.status === 200) return;
        load().catch(() => setError('Ideen konnten nicht geladen werden.'));
        const linked = Number(new URLSearchParams(location.search).get('idee'));
        if (Number.isInteger(linked) && linked > 0) {
          dialog.current?.showModal();
          setOpen(true);
          setSelected(linked);
        }
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    if (!open) return;
    load().catch(() => {});
    const timer = setInterval(() => load().catch(() => {}), 10000);
    return () => clearInterval(timer);
  }, [open]);

  // The messages of the chat that is open, polled like the ideas.
  useEffect(() => {
    setMessages([]);
    setPrevious([]);
    if (!open || selected === null) return;
    async function loadMessages() {
      const response = await fetch(`/api/ideas/${selected}/messages`);
      if (!response.ok) return;
      const loaded = (await response.json()) as Message[];
      setMessages(loaded);
      // The old versions of the scenarios that the last proposal changes or removes.
      const last = loaded.at(-1);
      const old =
        last?.author === 'AGENT' && last.text.includes('```gherkin')
          ? await fetch(`/api/ideas/${selected}/previous-scenarios`)
          : null;
      setPrevious(old?.ok ? ((await old.json()) as Scenario[]) : []);
    }
    loadMessages().catch(() => {});
    const timer = setInterval(() => loadMessages().catch(() => {}), 10000);
    return () => clearInterval(timer);
  }, [open, selected]);

  // The newest message is at the bottom, like in a chat. Only a new message (or another chat)
  // scrolls: a poll that brings the same messages must not pull the reader down again.
  const loading = ideas === null;
  useEffect(() => {
    chat.current?.scrollTo({ top: chat.current.scrollHeight });
  }, [loading, open, selected, messages.length]);

  if (ideas === null && error === null) return null;

  async function submit(text: string) {
    setError(null);
    const response = await fetch('/api/ideas', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: (text.split('\n')[0] ?? '').slice(0, 80), description: text }),
    });
    if (!response.ok) {
      setError('Idee konnte nicht eingereicht werden.');
      return false;
    }
    const idea = (await response.json()) as Idea;
    setIdeas((current) => [idea, ...(current ?? [])]);
    setSelected(idea.number);
    return true;
  }

  async function reply(text: string) {
    setError(null);
    const response = await fetch(`/api/ideas/${selected}/messages`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ text }),
    });
    if (!response.ok) {
      setError('Nachricht konnte nicht gesendet werden.');
      return false;
    }
    const message = (await response.json()) as Message;
    setMessages((current) => [...current, message]);
    // The agent starts now; show it right away instead of waiting for the next poll.
    setIdeas((current) =>
      (current ?? []).map((idea) =>
        idea.number === selected ? { ...idea, status: 'REFINING' } : idea,
      ),
    );
    return true;
  }

  // The button releases the idea with the scenarios of the agent's last message, if it has any.
  async function approve() {
    setError(null);
    const response = await fetch(`/api/ideas/${selected}/approval`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
    if (!response.ok) {
      setError('Idee konnte nicht freigegeben werden.');
      return;
    }
    setIdeas((current) =>
      (current ?? []).map((idea) =>
        idea.number === selected ? { ...idea, status: 'AGENT_WORKING' } : idea,
      ),
    );
  }

  // An idea that is closed meanwhile (merged) leaves the list; its chat then shows the list again.
  const current = ideas?.find((idea) => idea.number === selected) ?? null;

  return (
    <>
      <button
        type="button"
        className="ideas-button"
        onClick={() => {
          dialog.current?.showModal();
          setOpen(true);
        }}
      >
        Ideen{ideas && ideas.length > 0 && ` (${ideas.length})`}
      </button>
      <dialog ref={dialog} className="ideas" closedby="any" onClose={() => setOpen(false)}>
        <div className="ideas-header">
          {current ? (
            <button type="button" className="icon-button back" onClick={() => setSelected(null)}>
              ← Ideen
            </button>
          ) : (
            <h2>Ideen</h2>
          )}
          <button type="button" className="icon-button" onClick={() => dialog.current?.close()}>
            Schließen
          </button>
        </div>
        {current ? (
          <IdeaChat
            idea={current}
            messages={messages}
            previous={previous}
            error={error}
            chat={chat}
            onApprove={() =>
              approve().catch(() => setError('Idee konnte nicht freigegeben werden.'))
            }
            onReply={reply}
          />
        ) : (
          <IdeaList ideas={ideas ?? []} error={error} onSelect={setSelected} onSubmit={submit} />
        )}
      </dialog>
    </>
  );
}
