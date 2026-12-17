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
        <h1>Хладилникът знае кога млякото свършва</h1>
        <p>Задавате минимуми, бюджет и правила. Той сравнява търговците, подготвя поръчката и плаща само в границите, които сте разрешили.</p>
        <div className="auth-shelf">
          <Vessel shape="CARTON" category="DAIRY" fill={0.3} minimum={0.34} />
          <Vessel shape="TRAY" category="EGGS" fill={0.7} minimum={0.3} />
          <Vessel shape="JAR" category="PANTRY" fill={0.85} minimum={null} />
          <Vessel shape="BOTTLE" category="DRINKS" fill={0.55} minimum={0.2} />
        </div>
      </section>
      <section className="auth-form">
        <h2>{mode === "login" ? "Вход" : mode === "create" ? "Нов хладилник" : "Присъединяване"}</h2>
        <form onSubmit={submit} className="stack" key={mode}>
          {mode !== "login" && (
            <Field label="Вашето име"><input name="name" autoComplete="name" required maxLength={80} /></Field>
          )}
          <Field label="Имейл"><input name="email" type="email" autoComplete="email" required /></Field>
          <Field label="Парола" hint={mode === "login" ? undefined : "Поне 8 знака. С нея ще потвърждавате и промени на лимити и плащания."}>
            <input name="password" type="password" required minLength={mode === "login" ? undefined : 8}
              autoComplete={mode === "login" ? "current-password" : "new-password"} />
          </Field>
          {mode === "create" && (
            <>
              <Field label="Име на домакинството"><input name="householdName" required placeholder="Например: Вкъщи" maxLength={120} /></Field>
              <Field label="Адрес за доставка"><input name="address" autoComplete="street-address" required maxLength={300} /></Field>
              <label className="check">
                <input type="checkbox" name="sampleData" defaultChecked />
                <span>Напълни с примерни продукти, рецепти и 150 € тестов баланс</span>
              </label>
            </>
          )}
          {mode === "join" && (
            <Field label="Код за покана" hint="Собственикът го вижда в „Домакинство“.">
              <input name="inviteCode" required maxLength={12} autoCapitalize="characters" />
            </Field>
          )}
          {error && <p className="notice notice-error" role="alert">{error}</p>}
          <button className="button" disabled={busy}>
            {mode === "login" ? "Влез" : mode === "create" ? "Създай хладилник" : "Присъедини се"}
          </button>
        </form>
        <div className="auth-switch">
          {mode !== "login" && <button type="button" onClick={choose("login")}>Имам профил</button>}
          {mode !== "create" && <button type="button" onClick={choose("create")}>Нов хладилник</button>}
          {mode !== "join" && <button type="button" onClick={choose("join")}>Имам код за покана</button>}
        </div>
      </section>
    </main>
  );
}
