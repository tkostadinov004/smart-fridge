import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import type { Session } from "../api/types";
import { Field } from "../ui/Field";
import { Vessel } from "../ui/Vessel";

type Mode = "login" | "create" | "join";

export function AuthPage({ onSignIn }: { onSignIn: (session: Session) => void }) {
  const [mode, setMode] = useState<Mode>("login");
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name) ?? "");
    setBusy(true);
    setError(undefined);
    try {
      const session = mode === "login"
        ? await api.post<Session>("/auth/login", { email: text("email"), password: text("password") })
        : await api.post<Session>("/auth/register", {
            name: text("name"),
            email: text("email"),
            password: text("password"),
            householdName: text("householdName") || null,
            address: text("address") || null,
            inviteCode: text("inviteCode") || null,
            sampleData: form.get("sampleData") === "on",
          });
      onSignIn(session);
    } catch (failure) {
      setError((failure as Error).message);
      setBusy(false);
    }
  }

  const choose = (next: Mode) => () => {
    setMode(next);
    setError(undefined);
  };

  return (
    <main className="auth">
      <section className="auth-door">
        <h1>The fridge knows when the milk runs out</h1>
        <p>You set minimums, a budget and rules. It compares merchants, prepares the order and pays only within the limits you allow.</p>
        <div className="auth-shelf">
          <Vessel shape="CARTON" category="DAIRY" fill={0.3} minimum={0.34} />
          <Vessel shape="TRAY" category="EGGS" fill={0.7} minimum={0.3} />
          <Vessel shape="JAR" category="PANTRY" fill={0.85} minimum={null} />
          <Vessel shape="BOTTLE" category="DRINKS" fill={0.55} minimum={0.2} />
        </div>
      </section>
      <section className="auth-form">
        <h2>{mode === "login" ? "Sign in" : mode === "create" ? "New fridge" : "Join a household"}</h2>
        <form onSubmit={submit} className="stack" key={mode}>
          {mode !== "login" && (
            <Field label="Your name"><input name="name" autoComplete="name" required maxLength={80} /></Field>
          )}
          <Field label="Email"><input name="email" type="email" autoComplete="email" required /></Field>
          <Field label="Password" hint={mode === "login" ? undefined : "At least 8 characters. You will also use it to confirm changes to limits and payments."}>
            <input name="password" type="password" required minLength={mode === "login" ? undefined : 8}
              autoComplete={mode === "login" ? "current-password" : "new-password"} />
          </Field>
          {mode === "create" && (
            <>
              <Field label="Household name"><input name="householdName" required placeholder="For example: Home" maxLength={120} /></Field>
              <Field label="Delivery address"><input name="address" autoComplete="street-address" required maxLength={300} /></Field>
              <label className="check">
                <input type="checkbox" name="sampleData" defaultChecked />
                <span>Fill with sample products, recipes and a €150 test balance</span>
              </label>
            </>
          )}
          {mode === "join" && (
            <Field label="Invite code" hint="The owner can find it under “Household”.">
              <input name="inviteCode" required maxLength={12} autoCapitalize="characters" />
            </Field>
          )}
          {error && <p className="notice notice-error" role="alert">{error}</p>}
          <button className="button" disabled={busy}>
            {mode === "login" ? "Sign in" : mode === "create" ? "Create fridge" : "Join"}
          </button>
        </form>
        <div className="auth-switch">
          {mode !== "login" && <button type="button" onClick={choose("login")}>I have an account</button>}
          {mode !== "create" && <button type="button" onClick={choose("create")}>New fridge</button>}
          {mode !== "join" && <button type="button" onClick={choose("join")}>I have an invite code</button>}
        </div>
      </section>
    </main>
  );
}
