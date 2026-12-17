import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, useProducts } from "../api/queries";
import type { Batch, FridgeChange, RefillMode, Stock } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Choices, Field, NumberInput } from "../ui/Field";
import { amount, count, dateTime, day, parseNumber, stepFor, toInput } from "../ui/format";

type Tab = "take" | "batches" | "rule";

export function ProductDialog({ item, owner, onClose }: { item: Stock; owner: boolean; onClose: () => void }) {
  const [tab, setTab] = useState<Tab>(item.quantity > 0 ? "take" : "rule");
  return (
    <Dialog title={item.name} onClose={onClose}>
      <p className="dialog-lead">
        {amount(item.quantity, item.unit)} в хладилника
        {item.onOrder > 0 && `, ${amount(item.onOrder, item.unit)} поръчани`}
        {item.daysLeft !== null && item.quantity > 0 && `. Ще стигне за около ${count(item.daysLeft, "ден", "дни")}`}.
      </p>
      <div className="tabs" role="tablist">
        {([["take", "Извади"], ["batches", "Партиди"], ["rule", "Зареждане"]] as [Tab, string][]).map(([value, label]) => (
          <button key={value} type="button" role="tab" aria-selected={tab === value} onClick={() => setTab(value)}>{label}</button>
        ))}
      </div>
      {tab === "take" && <TakeForm item={item} onClose={onClose} />}
      {tab === "batches" && (
        item.batches.length === 0 ? <p>Няма партиди. Продуктът е свършил.</p> : (
          <ul className="batches">
            {item.batches.map((batch) => <BatchRow key={batch.id} batch={batch} unit={item.unit} />)}
          </ul>
        )
      )}
      {tab === "rule" && (owner ? <RuleForm item={item} onClose={onClose} /> : <RuleText item={item} />)}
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
    { success: (_, thrownAway) => `${thrownAway ? "Изхвърлихте" : "Извадихте"} ${amount(value, item.unit)} „${item.name}“.` },
  );
  const run = (thrownAway: boolean) => consume.mutate(thrownAway, { onSuccess: onClose });

  if (item.quantity === 0) return <p>Няма какво да се извади.</p>;
  return (
    <form className="stack" onSubmit={(event) => { event.preventDefault(); run(false); }}>
      <Field label="Количество"
        error={quantity && !valid ? `Въведете число до ${amount(item.quantity, item.unit)}.` : undefined}>
        <NumberInput value={quantity} onChange={setQuantity} suffix={item.unit} autoFocus />
      </Field>
      <button type="button" className="link-button" onClick={() => setQuantity(toInput(item.quantity))}>Всичко налично</button>
      <div className="actions">
        <button className="button" disabled={!valid || consume.isPending}>Извади</button>
        <button type="button" className="button button-quiet" disabled={!valid || consume.isPending} onClick={() => run(true)}>
          Изхвърли като развалено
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
    { success: "Партидата е коригирана." },
  );

  if (!editing) {
    return (
      <li>
        <div>
          <strong>{amount(batch.quantity, unit)}</strong> {batch.brand}
          <small>Сложено {dateTime(batch.addedAt)}{batch.expiresOn && `, годно до ${day(batch.expiresOn)}`}</small>
        </div>
        <button type="button" className="link-button" onClick={() => setEditing(true)}>Коригирай</button>
      </li>
    );
  }
  return (
    <li>
      <form className="row" onSubmit={(event) => { event.preventDefault(); save.mutate(undefined, { onSuccess: () => setEditing(false) }); }}>
        <Field label="Количество" hint="0 премахва партидата"><NumberInput value={quantity} onChange={setQuantity} suffix={unit} /></Field>
        <Field label="Годно до"><input type="date" value={expiresOn} onChange={(event) => setExpiresOn(event.target.value)} /></Field>
        <div className="actions">
          <button className="button" disabled={Number.isNaN(parseNumber(quantity)) || save.isPending}>Запази</button>
          <button type="button" className="button button-quiet" onClick={() => setEditing(false)}>Назад</button>
        </div>
      </form>
    </li>
  );
}

function RuleText({ item }: { item: Stock }) {
  const rule = item.rule;
  if (!rule || rule.minQuantity === 0) return <p>Продуктът не се поръчва автоматично. Собственикът може да зададе минимум.</p>;
  return (
    <p>
      Когато останат {amount(rule.minQuantity, item.unit)} или по-малко, {rule.refillMode === "UP_TO"
        ? `се допълва до ${amount(rule.refillAmount, item.unit)}` : `се добавят ${amount(rule.refillAmount, item.unit)}`}.
    </p>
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
    { success: `Правилото за „${item.name}“ е запазено.` },
  );
  const valid = !Number.isNaN(parseNumber(minimum)) && !Number.isNaN(parseNumber(refill))
    && (!maxPrice.trim() || parseNumber(maxPrice) > 0);

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate(undefined, { onSuccess: onClose });
  }

  if (products && brands.length === 0) {
    return <p>Никой търговец не предлага този продукт, затова не може да се поръчва автоматично.</p>;
  }
  return (
    <form className="stack" onSubmit={submit}>
      <Field label="Поръчай, когато останат" hint="0 означава, че продуктът не се поръчва автоматично.">
        <NumberInput value={minimum} onChange={setMinimum} suffix={`${item.unit} или по-малко`} />
      </Field>
      <div className="row">
        <Field label="Как да се зареди">
          <select value={mode} onChange={(event) => setMode(event.target.value as RefillMode)}>
            <option value="UP_TO">Допълни до</option>
            <option value="FIXED">Добави точно</option>
          </select>
        </Field>
        <Field label="Количество"><NumberInput value={refill} onChange={setRefill} suffix={item.unit} /></Field>
      </div>
      <Field label="Най-висока цена (по желание)" hint="По-скъпите оферти ще чакат вашето одобрение.">
        <NumberInput value={maxPrice} onChange={setMaxPrice} suffix={`€ за ${item.unit}`} />
      </Field>
      <Choices legend={accepted.length === 0 ? "Марки: без значение, избира се най-евтината" : "Избира се най-евтината от отбелязаните марки"}
        options={brands.map((brand) => ({ value: brand, label: brand }))} selected={accepted} onChange={setAccepted} />
      <div className="actions"><button className="button" disabled={!valid || save.isPending}>Запази правилото</button></div>
    </form>
  );
}
