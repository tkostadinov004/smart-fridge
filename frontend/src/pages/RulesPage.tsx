import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, usePolicy } from "../api/queries";
import type { Allergen, AutonomyLevel, Category, FridgeChange, GroupingMode, Policy } from "../api/types";
import { PasswordDialog } from "../ui/Dialog";
import { Choices, Field, Loaded, NumberInput } from "../ui/Field";
import { dateTime, day, daysUntil, money, parseNumber, toInput, today } from "../ui/format";
import { ALLERGENS, CATEGORIES, LEVELS } from "../ui/labels";

export function RulesPage({ owner }: { owner: boolean }) {
  const policy = usePolicy();
  return (
    <>
      <header className="page-header">
        <div>
          <h1>Правила</h1>
          <p>Системата действа само вътре в тези граници. Минимумите по продукти се задават от хладилника.</p>
        </div>
      </header>
      <Loaded query={policy}>
        {(data) => (
          <div className="stack-wide">
            <Consent policy={data} owner={owner} />
            <Vacation policy={data} owner={owner} />
            <fieldset disabled={!owner} className="plain-fieldset"><PolicyForm policy={data} owner={owner} /></fieldset>
          </div>
        )}
      </Loaded>
    </>
  );
}

function Consent({ policy, owner }: { policy: Policy; owner: boolean }) {
  const [confirming, setConfirming] = useState(false);
  const stop = useAction(() => api.post("/policy/stop"), { success: "Автоматичните плащания са спрени." });
  const give = useAction((password: string) => api.post("/policy/mandate", { password }), {
    success: "Съгласието е записано.", quiet: true,
  });
  return (
    <section className={policy.mandateActive ? "consent consent-on" : "consent"}>
      <div>
        <h2>{policy.mandateActive ? "Автоматичните плащания са разрешени" : "Автоматичните плащания са спрени"}</h2>
        <p>
          {policy.mandateActive
            ? `Съгласие от ${dateTime(policy.mandateGivenAt!)}. Можете да го оттеглите по всяко време, без парола.`
            : "Без вашето съгласие всяка поръчка чака одобрение, независимо от нивото по-долу."}
        </p>
      </div>
      {owner && (policy.mandateActive
        ? <button type="button" className="button button-stop" disabled={stop.isPending} onClick={() => stop.mutate()}>Спри плащанията</button>
        : <button type="button" className="button" onClick={() => setConfirming(true)}>Дай съгласие</button>)}
      {confirming && (
        <PasswordDialog title="Съгласие за автоматични плащания" action="Давам съгласие"
          text={`Системата ще може да плаща сама: до ${money(policy.orderLimit)} за поръчка, ${money(policy.dailyBudget)} на ден и ${money(policy.monthlyBudget)} на месец.`}
          onConfirm={(password) => give.mutateAsync(password)} onClose={() => setConfirming(false)} />
      )}
    </section>
  );
}

function Vacation({ policy, owner }: { policy: Policy; owner: boolean }) {
  const active = policy.vacationUntil !== null && daysUntil(policy.vacationUntil) >= 0;
  const [until, setUntil] = useState("");
  const save = useAction((date: string | null) => api.put<FridgeChange>("/policy/vacation", { until: date }), {
    success: (_, date) => (date ? "Режим „ваканция“ е включен." : "Автоматичните поръчки са възобновени."),
  });
  return (
    <section className="panel">
      <h2>Ваканция</h2>
      {active ? (
        <div className="actions">
          <p>Нищо не се поръчва автоматично до {day(policy.vacationUntil!)} включително.</p>
          {owner && <button type="button" className="button button-quiet" onClick={() => save.mutate(null)}>Върнах се</button>}
        </div>
      ) : owner ? (
        <form className="row" onSubmit={(event) => { event.preventDefault(); save.mutate(until); }}>
          <Field label="Няма ме до"><input type="date" min={today()} value={until} onChange={(event) => setUntil(event.target.value)} /></Field>
          <div className="actions"><button className="button button-quiet" disabled={!until}>Спри поръчките дотогава</button></div>
        </form>
      ) : <p>Не е включена.</p>}
    </section>
  );
}

const WINDOWS = [
  { minutes: 0, label: "Без изчакване" },
  { minutes: 1, label: "1 минута (за проба)" },
  { minutes: 30, label: "30 минути" },
  { minutes: 120, label: "2 часа" },
  { minutes: 360, label: "6 часа" },
  { minutes: 1440, label: "1 ден" },
];

function PolicyForm({ policy, owner }: { policy: Policy; owner: boolean }) {
  const [form, setForm] = useState(() => ({
    autonomyLevel: policy.autonomyLevel,
    semiAutoLimit: toInput(policy.semiAutoLimit),
    orderLimit: toInput(policy.orderLimit),
    dailyBudget: toInput(policy.dailyBudget),
    monthlyBudget: toInput(policy.monthlyBudget),
    maxPriceIncreasePct: toInput(policy.maxPriceIncreasePct),
    groupingMode: policy.groupingMode,
    groupMinItems: toInput(policy.groupMinItems),
    groupMinTotal: toInput(policy.groupMinTotal),
    reviewWindowMinutes: policy.reviewWindowMinutes,
    instantDelivery: policy.instantDelivery,
    allowedMerchantIds: policy.allowedMerchantIds,
    allowedCategories: policy.allowedCategories,
    avoidedAllergens: policy.avoidedAllergens,
  }));
  const [confirming, setConfirming] = useState(false);
  const set = <K extends keyof typeof form>(key: K, value: (typeof form)[K]) => setForm({ ...form, [key]: value });
  const save = useAction((password: string) => api.put("/policy", {
    ...form,
    semiAutoLimit: parseNumber(form.semiAutoLimit),
    orderLimit: parseNumber(form.orderLimit),
    dailyBudget: parseNumber(form.dailyBudget),
    monthlyBudget: parseNumber(form.monthlyBudget),
    maxPriceIncreasePct: parseNumber(form.maxPriceIncreasePct),
    groupMinItems: parseNumber(form.groupMinItems),
    groupMinTotal: form.groupMinTotal.trim() ? parseNumber(form.groupMinTotal) : null,
    password,
  }), { success: "Правилата са запазени.", quiet: true });

  const bad = (text: string) => (Number.isNaN(parseNumber(text)) ? "Въведете число." : undefined);
  const badWhole = (text: string) => (Number.isInteger(parseNumber(text)) ? undefined : "Въведете цяло число.");
  const valid = ![form.semiAutoLimit, form.orderLimit, form.dailyBudget, form.monthlyBudget].some(bad)
    && !badWhole(form.maxPriceIncreasePct) && !badWhole(form.groupMinItems) && parseNumber(form.groupMinItems) >= 1
    && (!form.groupMinTotal.trim() || !bad(form.groupMinTotal));

  function submit(event: FormEvent) {
    event.preventDefault();
    setConfirming(true);
  }

  return (
    <>
      <form onSubmit={submit} className="stack-wide">
        <section className="panel">
          <h2>Колко да решава сама</h2>
          <div className="levels">
            {(Object.keys(LEVELS) as AutonomyLevel[]).map((level) => (
              <label key={level} className="level">
                <input type="radio" name="level" checked={form.autonomyLevel === level} onChange={() => set("autonomyLevel", level)} />
                <span><strong>{LEVELS[level].label}</strong><small>{LEVELS[level].text}</small></span>
              </label>
            ))}
          </div>
          <div className="form-grid">
            {form.autonomyLevel === "SEMI_AUTO" && (
              <Field label="Без одобрение до" error={bad(form.semiAutoLimit)}>
                <NumberInput value={form.semiAutoLimit} onChange={(value) => set("semiAutoLimit", value)} suffix="€" />
              </Field>
            )}
            {form.autonomyLevel !== "MANUAL" && (
              <Field label="Време за преглед преди плащане">
                <select value={form.reviewWindowMinutes} onChange={(event) => set("reviewWindowMinutes", Number(event.target.value))}>
                  {WINDOWS.some((item) => item.minutes === form.reviewWindowMinutes) ? null
                    : <option value={form.reviewWindowMinutes}>{form.reviewWindowMinutes} минути</option>}
                  {WINDOWS.map((item) => <option key={item.minutes} value={item.minutes}>{item.label}</option>)}
                </select>
              </Field>
            )}
          </div>
        </section>

        <section className="panel">
          <h2>Бюджет</h2>
          <p>Поръчка над някоя от тези граници спира и чака вас.</p>
          <div className="form-grid">
            <Field label="За една поръчка" error={bad(form.orderLimit)}><NumberInput value={form.orderLimit} onChange={(value) => set("orderLimit", value)} suffix="€" /></Field>
            <Field label="На ден" error={bad(form.dailyBudget)}><NumberInput value={form.dailyBudget} onChange={(value) => set("dailyBudget", value)} suffix="€" /></Field>
            <Field label="На месец" error={bad(form.monthlyBudget)}><NumberInput value={form.monthlyBudget} onChange={(value) => set("monthlyBudget", value)} suffix="€" /></Field>
            <Field label="Допустимо поскъпване" error={badWhole(form.maxPriceIncreasePct)}><NumberInput value={form.maxPriceIncreasePct} onChange={(value) => set("maxPriceIncreasePct", value)} suffix="%" /></Field>
          </div>
        </section>

        <section className="panel">
          <h2>Кога да поръчва</h2>
          <div className="levels levels-two">
            {([
              ["IMMEDIATE", "Веднага", "Щом дори един продукт стигне минимума си."],
              ["GROUPED", "Групово", "Изчаква да се съберат повече продукти за една доставка."],
            ] as [GroupingMode, string, string][]).map(([mode, label, text]) => (
              <label key={mode} className="level">
                <input type="radio" name="grouping" checked={form.groupingMode === mode} onChange={() => set("groupingMode", mode)} />
                <span><strong>{label}</strong><small>{text}</small></span>
              </label>
            ))}
          </div>
          {form.groupingMode === "GROUPED" && (
            <div className="form-grid">
              <Field label="Поне толкова продукта" error={badWhole(form.groupMinItems)}><NumberInput value={form.groupMinItems} onChange={(value) => set("groupMinItems", value)} /></Field>
              <Field label="Или сума от поне (по желание)"><NumberInput value={form.groupMinTotal} onChange={(value) => set("groupMinTotal", value)} suffix="€" /></Field>
            </div>
          )}
          <label className="check">
            <input type="checkbox" checked={form.instantDelivery} onChange={(event) => set("instantDelivery", event.target.checked)} />
            <span>Симулирай мигновена доставка: плащането, складът и хладилникът се обновяват в една стъпка</span>
          </label>
        </section>

        <section className="panel">
          <h2>Какво и откъде</h2>
          <Choices legend="Разрешени търговци" options={policy.merchants.map((merchant) => ({ value: merchant.id, label: merchant.name }))}
            selected={form.allowedMerchantIds} onChange={(value) => set("allowedMerchantIds", value)} />
          <Choices<Category> legend="Разрешени категории" options={(Object.keys(CATEGORIES) as Category[]).map((value) => ({ value, label: CATEGORIES[value] }))}
            selected={form.allowedCategories} onChange={(value) => set("allowedCategories", value)} />
          <Choices<Allergen> legend="Алергени, които избягвате" options={(Object.keys(ALLERGENS) as Allergen[]).map((value) => ({ value, label: ALLERGENS[value] }))}
            selected={form.avoidedAllergens} onChange={(value) => set("avoidedAllergens", value)} />
          <p className="field-hint">Алкохол и тютюн никога не се купуват автоматично, дори категорията да е разрешена.</p>
        </section>

        {owner && <div className="actions save-bar"><button className="button" disabled={!valid}>Запази правилата</button></div>}
      </form>
      {confirming && (
        <PasswordDialog title="Запазване на правилата" text="Промяната на лимити се потвърждава с парола." action="Запази правилата"
          onConfirm={(password) => save.mutateAsync(password)} onClose={() => setConfirming(false)} />
      )}
    </>
  );
}
