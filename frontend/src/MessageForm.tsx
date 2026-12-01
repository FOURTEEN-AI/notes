import { useState, type FormEvent } from 'react';

// One input at the bottom of a chat: Enter sends, Shift+Enter adds a line. The text stays if
// sending fails.
export function MessageForm({
  placeholder,
  onSend,
}: {
  placeholder: string;
  onSend: (text: string) => Promise<boolean>;
}) {
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const trimmed = text.trim();
    if (busy || trimmed === '') return;
    setBusy(true);
    if (await onSend(trimmed)) setText('');
    setBusy(false);
  }

  return (
    <form className="chat-form" onSubmit={submit}>
      <textarea
        value={text}
        onChange={(event) => setText(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === 'Enter' && !event.shiftKey) {
            event.preventDefault();
            event.currentTarget.form?.requestSubmit();
          }
        }}
        placeholder={placeholder}
        rows={2}
      />
      <button type="submit" disabled={busy || text.trim() === ''}>
        Senden
      </button>
    </form>
  );
}
