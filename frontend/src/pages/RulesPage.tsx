import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, usePolicy, useStock } from "../api/queries";
import type { Allergen, AutonomyLevel, Category, FridgeChange, GroupingMode, Policy, Stock } from "../api/types";
import { PasswordDialog } from "../ui/Dialog";
import { Choices, Field, Loaded, NumberInput } from "../ui/Field";
import { amount, dateTime, day, daysUntil, money, parseNumber, toInput, today } from "../ui/format";
import { ALLERGENS, CATEGORIES, LEVELS } from "../ui/labels";
import { ProductDialog } from "./ProductDialog";

export function RulesPage({ owner }: { owner: boolean }) {
  const policy = usePolicy();
  return (
    <>
      <header className="page-header">
        <div>
          <h1>Rules</h1>
          <p>The system acts only within these limits. Select a product below to see its restocking rule.</p>
        </div>
      </header>
      <Loaded query={policy}>
        {(data) => (
          <div className="stack-wide">
            <Consent policy={data} owner={owner} />
            <Vacation policy={data} owner={owner} />
            <ProductRules owner={owner} />
            <fieldset disabled={!owner} className="plain-fieldset"><PolicyForm policy={data} owner={owner} /></fieldset>
          </div>
        )}
      </Loaded>
    </>
  );
}

function Consent({ policy, owner }: { policy: Policy; owner: boolean }) {
  const [confirming, setConfirming] = useState(false);
  const stop = useAction(() => api.post("/policy/stop"), { success: "Automatic payments stopped." });
  const give = useAction((password: string) => api.post("/policy/mandate", { password }), {
    success: "Consent recorded.", quiet: true,
  });
  return (
    <section className={policy.mandateActive ? "consent consent-on" : "consent"}>
      <div>
        <h2>{policy.mandateActive ? "Automatic payments are allowed" : "Automatic payments are stopped"}</h2>
        <p>
          {policy.mandateActive
            ? `Consent given ${dateTime(policy.mandateGivenAt!)}. You can withdraw it at any time, without a password.`
            : "Without your consent every order waits for approval, regardless of the level below."}
        </p>
      </div>
      {owner && (policy.mandateActive
        ? <button type="button" className="button button-stop" disabled={stop.isPending} onClick={() => stop.mutate()}>Stop payments</button>
        : <button type="button" className="button" onClick={() => setConfirming(true)}>Give consent</button>)}
      {confirming && (
        <PasswordDialog title="Consent to automatic payments" action="I consent"
          text={`The system will be able to pay on its own: up to ${money(policy.orderLimit)} per order, ${money(policy.dailyBudget)} per day and ${money(policy.monthlyBudget)} per month.`}
          onConfirm={(password) => give.mutateAsync(password)} onClose={() => setConfirming(false)} />
      )}
    </section>
  );
}

function Vacation({ policy, owner }: { policy: Policy; owner: boolean }) {
  const active = policy.vacationUntil !== null && daysUntil(policy.vacationUntil) >= 0;
  const [until, setUntil] = useState("");
  const save = useAction((date: string | null) => api.put<FridgeChange>("/policy/vacation", { until: date }), {
    success: (_, date) => (date ? "Vacation mode is on." : "Automatic orders resumed."),
  });
  return (
    <section className="panel">
      <h2>Vacation</h2>
      {active ? (
        <div className="actions">
          <p>Nothing is ordered automatically until {day(policy.vacationUntil!)} inclusive.</p>
          {owner && <button type="button" className="button button-quiet" onClick={() => save.mutate(null)}>I'm back</button>}
        </div>
      ) : owner ? (
        <form className="row" onSubmit={(event) => { event.preventDefault(); save.mutate(until); }}>
          <Field label="Away until"><input type="date" min={today()} value={until} onChange={(event) => setUntil(event.target.value)} /></Field>
          <div className="actions"><button className="button button-quiet" disabled={!until}>Pause orders until then</button></div>
        </form>
      ) : <p>Not active.</p>}
    </section>
  );
}

function ProductRules({ owner }: { owner: boolean }) {
  const stock = useStock();
  const [openId, setOpenId] = useState<string | null>(null);
  const opened = stock.data?.find((item) => item.productId === openId);
  return (
    <section className="panel">
      <h2>Restocking rules by product</h2>
      <Loaded query={stock}>
        {(items) => items.length === 0 ? <p>No products yet. Add one from the fridge first.</p> : (
          <ul className="rows rows-scroll">
            {sortedByRule(items).map((item) => (
              <li key={item.productId}>
                <button type="button" className="rows-button" onClick={() => setOpenId(item.productId)}>
                  <strong>{item.name}</strong>
                  <small>{ruleText(item)}</small>
                </button>
              </li>
            ))}
          </ul>
        )}
      </Loaded>
      {opened && <ProductDialog item={opened} owner={owner} editRule onClose={() => setOpenId(null)} />}
    </section>
  );
}

const isAutomatic = (item: Stock) => item.rule !== null && item.rule.minQuantity > 0;

function sortedByRule(items: Stock[]): Stock[] {
  return [...items].sort((a, b) => Number(isAutomatic(b)) - Number(isAutomatic(a)) || a.name.localeCompare(b.name));
}

function ruleText({ rule, unit }: Stock): string {
  if (!rule || rule.minQuantity === 0) return "Not ordered automatically";
  const snoozed = rule.snoozedUntil && new Date(rule.snoozedUntil).getTime() > Date.now();
  return [
    `At ${amount(rule.minQuantity, unit)} or less, ${rule.refillMode === "UP_TO" ? "top up to" : "add exactly"} ${amount(rule.refillAmount, unit)}`,
    rule.maxUnitPrice !== null && `Up to ${money(rule.maxUnitPrice)} per ${unit}`,
    rule.brands.length > 0 && `Brands: ${rule.brands.join(", ")}`,
    snoozed && `Paused until ${dateTime(rule.snoozedUntil!)}`,
  ].filter(Boolean).join(" · ");
}

const WINDOWS = [
  { minutes: 0, label: "No waiting" },
  { minutes: 1, label: "1 minute (for testing)" },
  { minutes: 30, label: "30 minutes" },
  { minutes: 120, label: "2 hours" },
  { minutes: 360, label: "6 hours" },
  { minutes: 1440, label: "1 day" },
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
  }), { success: "Rules saved.", quiet: true });

  const bad = (text: string) => (Number.isNaN(parseNumber(text)) ? "Enter a number." : undefined);
  const badWhole = (text: string) => (Number.isInteger(parseNumber(text)) ? undefined : "Enter a whole number.");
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
          <h2>How much it decides on its own</h2>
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
              <Field label="Without approval up to" error={bad(form.semiAutoLimit)}>
                <NumberInput value={form.semiAutoLimit} onChange={(value) => set("semiAutoLimit", value)} suffix="€" />
              </Field>
            )}
            {form.autonomyLevel !== "MANUAL" && (
              <Field label="Review time before payment">
                <select value={form.reviewWindowMinutes} onChange={(event) => set("reviewWindowMinutes", Number(event.target.value))}>
                  {WINDOWS.some((item) => item.minutes === form.reviewWindowMinutes) ? null
                    : <option value={form.reviewWindowMinutes}>{form.reviewWindowMinutes} minutes</option>}
                  {WINDOWS.map((item) => <option key={item.minutes} value={item.minutes}>{item.label}</option>)}
                </select>
              </Field>
            )}
          </div>
        </section>

        <section className="panel">
          <h2>Budget</h2>
          <p>An order above any of these limits stops and waits for you.</p>
          <div className="form-grid">
            <Field label="Per order" error={bad(form.orderLimit)}><NumberInput value={form.orderLimit} onChange={(value) => set("orderLimit", value)} suffix="€" /></Field>
            <Field label="Per day" error={bad(form.dailyBudget)}><NumberInput value={form.dailyBudget} onChange={(value) => set("dailyBudget", value)} suffix="€" /></Field>
            <Field label="Per month" error={bad(form.monthlyBudget)}><NumberInput value={form.monthlyBudget} onChange={(value) => set("monthlyBudget", value)} suffix="€" /></Field>
            <Field label="Allowed price increase" error={badWhole(form.maxPriceIncreasePct)}><NumberInput value={form.maxPriceIncreasePct} onChange={(value) => set("maxPriceIncreasePct", value)} suffix="%" /></Field>
          </div>
        </section>

        <section className="panel">
          <h2>When to order</h2>
          <div className="levels levels-two">
            {([
              ["IMMEDIATE", "Immediately", "As soon as even one product reaches its minimum."],
              ["GROUPED", "Grouped", "Waits until more products add up for a single delivery."],
            ] as [GroupingMode, string, string][]).map(([mode, label, text]) => (
              <label key={mode} className="level">
                <input type="radio" name="grouping" checked={form.groupingMode === mode} onChange={() => set("groupingMode", mode)} />
                <span><strong>{label}</strong><small>{text}</small></span>
              </label>
            ))}
          </div>
          {form.groupingMode === "GROUPED" && (
            <div className="form-grid">
              <Field label="At least this many products" error={badWhole(form.groupMinItems)}><NumberInput value={form.groupMinItems} onChange={(value) => set("groupMinItems", value)} /></Field>
              <Field label="Or a total of at least (optional)"><NumberInput value={form.groupMinTotal} onChange={(value) => set("groupMinTotal", value)} suffix="€" /></Field>
            </div>
          )}
          <label className="check">
            <input type="checkbox" checked={form.instantDelivery} onChange={(event) => set("instantDelivery", event.target.checked)} />
            <span>Simulate instant delivery: payment, warehouse and fridge are updated in one step</span>
          </label>
        </section>

        <section className="panel">
          <h2>What and from where</h2>
          <Choices legend="Allowed merchants" options={policy.merchants.map((merchant) => ({ value: merchant.id, label: merchant.name }))}
            selected={form.allowedMerchantIds} onChange={(value) => set("allowedMerchantIds", value)} />
          <Choices<Category> legend="Allowed categories" options={(Object.keys(CATEGORIES) as Category[]).map((value) => ({ value, label: CATEGORIES[value] }))}
            selected={form.allowedCategories} onChange={(value) => set("allowedCategories", value)} />
          <Choices<Allergen> legend="Allergens you avoid" options={(Object.keys(ALLERGENS) as Allergen[]).map((value) => ({ value, label: ALLERGENS[value] }))}
            selected={form.avoidedAllergens} onChange={(value) => set("avoidedAllergens", value)} />
          <p className="field-hint">Alcohol and tobacco are never bought automatically, even if the category is allowed.</p>
        </section>

        {owner && <div className="actions save-bar"><button className="button" disabled={!valid}>Save rules</button></div>}
      </form>
      {confirming && (
        <PasswordDialog title="Save rules" text="Changing limits requires your password." action="Save rules"
          onConfirm={(password) => save.mutateAsync(password)} onClose={() => setConfirming(false)} />
      )}
    </>
  );
}
