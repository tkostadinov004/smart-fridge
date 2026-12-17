import { useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from "react";
import { Field } from "./Field";
import { CloseIcon } from "./Toast";

export function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (dialog && !dialog.open) dialog.showModal();
    return () => dialog?.close();
  }, []);

  return (
    <dialog
      ref={ref}
      className="dialog"
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onMouseDown={(event) => event.target === ref.current && onClose()}
    >
      <div className="dialog-body">
        <header className="dialog-header">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="icon-button" aria-label="Затвори" onClick={onClose}>
            <CloseIcon />
          </button>
        </header>
        {children}
      </div>
    </dialog>
  );
}

/** Потвърждение с парола при промяна на пари, лимити, съгласие или адрес. */
export function PasswordDialog({ title, text, action, onConfirm, onClose }: {
  title: string;
  text: string;
  action: string;
  onConfirm: (password: string) => Promise<unknown>;
  onClose: () => void;
}) {
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      await onConfirm(password);
      onClose();
    } catch (failure) {
      setError((failure as Error).message);
      setBusy(false);
    }
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <form onSubmit={submit} className="stack">
        <p>{text}</p>
        <Field label="Вашата парола" error={error}>
          <input type="password" autoComplete="current-password" autoFocus required value={password}
            onChange={(event) => setPassword(event.target.value)} />
        </Field>
        <div className="actions">
          <button className="button" disabled={busy || !password}>{action}</button>
          <button type="button" className="button button-quiet" onClick={onClose}>Назад</button>
        </div>
      </form>
    </Dialog>
  );
}
