import { cloneElement, isValidElement, useId, type ReactElement, type ReactNode } from "react";

/** Етикет, поле, помощен текст и грешка, свързани за екранни четци. */
export function Field({ label, hint, error, children }: {
  label: string;
  hint?: ReactNode;
  error?: string;
  children: ReactElement<{ id?: string; "aria-describedby"?: string; "aria-invalid"?: boolean }>;
}) {
  const id = useId();
  const noteId = `${id}-note`;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {isValidElement(children) &&
        cloneElement(children, {
          id,
          "aria-describedby": hint || error ? noteId : undefined,
          "aria-invalid": error ? true : undefined,
        })}
      {(error || hint) && (
        <p id={noteId} className={error ? "field-error" : "field-hint"}>{error ?? hint}</p>
      )}
    </div>
  );
}

/** Число с мярка в края. Приема запетая. */
export function NumberInput({ value, onChange, suffix, ...rest }: {
  value: string;
  onChange: (value: string) => void;
  suffix?: string;
  id?: string;
  autoFocus?: boolean;
  required?: boolean;
  placeholder?: string;
  "aria-label"?: string;
}) {
  return (
    <span className="number-input">
      <input {...rest} inputMode="decimal" value={value} autoComplete="off"
        onChange={(event) => onChange(event.target.value)} />
      {suffix && <span aria-hidden="true">{suffix}</span>}
    </span>
  );
}

export function Choices<T extends string | number>({ legend, options, selected, onChange }: {
  legend: string;
  options: { value: T; label: string }[];
  selected: T[];
  onChange: (selected: T[]) => void;
}) {
  return (
    <fieldset className="choices">
      <legend>{legend}</legend>
      <div>
        {options.map((option) => (
          <label key={option.value} className="chip">
            <input
              type="checkbox"
              checked={selected.includes(option.value)}
              onChange={(event) =>
                onChange(event.target.checked
                  ? [...selected, option.value]
                  : selected.filter((value) => value !== option.value))
              }
            />
            <span>{option.label}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}

/** Общият вид на зареждане и грешка за всяка страница. */
export function Loaded<T>({ query, children }: {
  query: { data?: T; error: Error | null; refetch: () => unknown };
  children: (data: T) => ReactNode;
}) {
  if (query.data !== undefined) return <>{children(query.data)}</>;
  if (query.error) {
    return (
      <div className="notice notice-error">
        <p>{query.error.message}</p>
        <button type="button" className="button button-quiet" onClick={() => query.refetch()}>Опитай пак</button>
      </div>
    );
  }
  return <p className="loading" role="status">Зареждане</p>;
}
