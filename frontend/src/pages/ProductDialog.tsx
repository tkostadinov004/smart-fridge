import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, useProducts } from "../api/queries";
import type { Batch, FridgeChange, RefillMode, Stock } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Choices, Field, NumberInput } from "../ui/Field";
import { amount, count, dateTime, day, money, parseNumber, stepFor, toInput } from "../ui/format";

type Tab = "take" | "batches" | "rule";

export function ProductDialog({ item, owner, editRule = false, onClose }: {
  item: Stock; owner: boolean; editRule?: boolean; onClose: () => void;
}) {
  const [tab, setTab] = useState<Tab>(owner && (editRule || item.quantity === 0) ? "rule" : "take");
  const tabs: [Tab, string][] = [["take", "Take out"], ["batches", "Batches"]];
  if (owner) tabs.push(["rule", "Change rule"]);
  return (
    <Dialog title={item.name} onClose={onClose}>
      <p className="dialog-lead">
        {amount(item.quantity, item.unit)} in the fridge
        {item.onOrder > 0 && `, ${amount(item.onOrder, item.unit)} on order`}
        {item.daysLeft !== null && item.quantity > 0 && `. Will last about ${count(item.daysLeft, "day", "days")}`}.
      </p>
      <RuleSummary item={item} />
      <div className="tabs" role="tablist">
        {tabs.map(([value, label]) => (
          <button key={value} type="button" role="tab" aria-selected={tab === value} onClick={() => setTab(value)}>{label}</button>
        ))}
      </div>
      {tab === "take" && <TakeForm item={item} onClose={onClose} />}
      {tab === "batches" && (
        item.batches.length === 0 ? <p>No batches. The product has run out.</p> : (
          <ul className="batches">
            {item.batches.map((batch) => <BatchRow key={batch.id} batch={batch} unit={item.unit} />)}
          </ul>
        )
      )}
      {tab === "rule" && <RuleForm item={item} onClose={onClose} />}
    </Dialog>
  );
}

function TakeForm({ item, onClose }: { item: Stock; onClose: () => void }) {
  const [quantity, setQuantity] = useState(toInput(Math.min(stepFor(item.unit), item.quantity)));
  const value = parseNumber(quantity);
  const valid = value > 0 && value <= item.quantity;
  const consume = useAction(
    (thrownAway: boolean) =>
      api.post<FridgeChange>("/fridge/consume", { productId: item.productId, quantity: value, thrownAway }),
    { success: (_, thrownAway) => `You ${thrownAway ? "threw out" : "took out"} ${amount(value, item.unit)} of “${item.name}”.` },
  );
  const run = (thrownAway: boolean) => consume.mutate(thrownAway, { onSuccess: onClose });

  if (item.quantity === 0) return <p>There is nothing to take out.</p>;
  return (
    <form className="stack" onSubmit={(event) => { event.preventDefault(); run(false); }}>
      <Field label="Quantity"
        error={quantity && !valid ? `Enter a number up to ${amount(item.quantity, item.unit)}.` : undefined}>
        <NumberInput value={quantity} onChange={setQuantity} suffix={item.unit} autoFocus />
      </Field>
      <button type="button" className="link-button" onClick={() => setQuantity(toInput(item.quantity))}>Everything available</button>
      <div className="actions">
        <button className="button" disabled={!valid || consume.isPending}>Take out</button>
        <button type="button" className="button button-quiet" disabled={!valid || consume.isPending} onClick={() => run(true)}>
          Throw out as spoiled
        </button>
      </div>
    </form>
  );
}

function BatchRow({ batch, unit }: { batch: Batch; unit: string }) {
  const [editing, setEditing] = useState(false);
  const [quantity, setQuantity] = useState(toInput(batch.quantity));
  const [expiresOn, setExpiresOn] = useState(batch.expiresOn ?? "");
  const save = useAction(
    () => api.put<FridgeChange>(`/fridge/items/${batch.id}`, { quantity: parseNumber(quantity), expiresOn: expiresOn || null }),
    { success: "Batch corrected." },
  );

  if (!editing) {
    return (
      <li>
        <div>
          <strong>{amount(batch.quantity, unit)}</strong> {batch.brand}
          <small>Added {dateTime(batch.addedAt)}{batch.expiresOn && `, best before ${day(batch.expiresOn)}`}</small>
        </div>
        <button type="button" className="link-button" onClick={() => setEditing(true)}>Correct</button>
      </li>
    );
  }
  return (
    <li>
      <form className="row" onSubmit={(event) => { event.preventDefault(); save.mutate(undefined, { onSuccess: () => setEditing(false) }); }}>
        <Field label="Quantity" hint="0 removes the batch"><NumberInput value={quantity} onChange={setQuantity} suffix={unit} /></Field>
        <Field label="Best before"><input type="date" value={expiresOn} onChange={(event) => setExpiresOn(event.target.value)} /></Field>
        <div className="actions">
          <button className="button" disabled={Number.isNaN(parseNumber(quantity)) || save.isPending}>Save</button>
          <button type="button" className="button button-quiet" onClick={() => setEditing(false)}>Back</button>
        </div>
      </form>
    </li>
  );
}

function RuleSummary({ item }: { item: Stock }) {
  const rule = item.rule;
  const snoozed = rule?.snoozedUntil && new Date(rule.snoozedUntil).getTime() > Date.now() ? rule.snoozedUntil : null;
  return (
    <section className="rule-summary">
      <h3>Restocking rules</h3>
      {!rule || rule.minQuantity === 0 ? <p>Not ordered automatically. The owner can set a minimum.</p> : (
        <dl>
          <div><dt>Order when there is</dt><dd>{amount(rule.minQuantity, item.unit)} or less</dd></div>
          <div>
            <dt>{rule.refillMode === "UP_TO" ? "Top up to" : "Add exactly"}</dt>
            <dd>{amount(rule.refillAmount, item.unit)}</dd>
          </div>
          <div>
            <dt>Highest price</dt>
            <dd>{rule.maxUnitPrice === null ? "No limit" : `${money(rule.maxUnitPrice)} per ${item.unit}`}</dd>
          </div>
          <div><dt>Brands</dt><dd>{rule.brands.length === 0 ? "Any" : rule.brands.join(", ")}</dd></div>
          {snoozed && <div><dt>Paused until</dt><dd>{dateTime(snoozed)}</dd></div>}
        </dl>
      )}
    </section>
  );
}

function RuleForm({ item, onClose }: { item: Stock; onClose: () => void }) {
  const products = useProducts().data;
  const brands = products?.find((product) => product.id === item.productId)?.brands ?? [];
  const [minimum, setMinimum] = useState(toInput(item.rule?.minQuantity ?? 1));
  const [mode, setMode] = useState<RefillMode>(item.rule?.refillMode ?? "UP_TO");
  const [refill, setRefill] = useState(toInput(item.rule?.refillAmount ?? Math.max(2, item.fullQuantity)));
  const [maxPrice, setMaxPrice] = useState(toInput(item.rule?.maxUnitPrice));
  const [accepted, setAccepted] = useState<string[]>(item.rule?.brands ?? []);
  const save = useAction(
    () => api.put<FridgeChange>(`/rules/${item.productId}`, {
      minQuantity: parseNumber(minimum),
      refillMode: mode,
      refillAmount: parseNumber(refill),
      maxUnitPrice: maxPrice.trim() ? parseNumber(maxPrice) : null,
      brands: accepted,
    }),
    { success: `Rule for “${item.name}” saved.`, quiet: true },
  );
  const automatic = parseNumber(minimum) > 0;
  const refillError = automatic && mode === "UP_TO" && parseNumber(refill) <= parseNumber(minimum)
    ? `Must be more than the minimum of ${amount(parseNumber(minimum), item.unit)}.`
    : automatic && mode === "FIXED" && parseNumber(refill) === 0 ? "Enter how much to add with each order." : undefined;
  const valid = !Number.isNaN(parseNumber(minimum)) && !Number.isNaN(parseNumber(refill)) && !refillError
    && (!maxPrice.trim() || parseNumber(maxPrice) > 0);

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate(undefined, { onSuccess: onClose });
  }

  if (products && brands.length === 0) {
    return <p>No merchant sells this product, so it cannot be ordered automatically.</p>;
  }
  return (
    <form className="stack" onSubmit={submit}>
      <Field label="Order when there is" hint="0 means the product is not ordered automatically.">
        <NumberInput value={minimum} onChange={setMinimum} suffix={`${item.unit} or less`} />
      </Field>
      <div className="row">
        <Field label="How to restock">
          <select value={mode} onChange={(event) => setMode(event.target.value as RefillMode)}>
            <option value="UP_TO">Top up to</option>
            <option value="FIXED">Add exactly</option>
          </select>
        </Field>
        <Field label="Quantity" error={refillError}><NumberInput value={refill} onChange={setRefill} suffix={item.unit} /></Field>
      </div>
      <Field label="Highest price (optional)" hint="More expensive offers will wait for your approval.">
        <NumberInput value={maxPrice} onChange={setMaxPrice} suffix={`€ per ${item.unit}`} />
      </Field>
      <Choices legend={accepted.length === 0 ? "Brands: any, the cheapest is chosen" : "The cheapest of the selected brands is chosen"}
        options={brands.map((brand) => ({ value: brand, label: brand }))} selected={accepted} onChange={setAccepted} />
      {save.error && <p className="field-error" role="alert">{save.error.message}</p>}
      <div className="actions"><button className="button" disabled={!valid || save.isPending}>Save rule</button></div>
    </form>
  );
}
