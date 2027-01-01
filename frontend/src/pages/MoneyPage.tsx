import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { api, newRequestId } from "../api/client";
import { useAction, useMoney, usePolicy } from "../api/queries";
import type { Money, PaymentType, Policy } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded, NumberInput } from "../ui/Field";
import { dateTime, money, monthName, orderCode, parseNumber } from "../ui/format";
import { OPERATIONS, PAYMENT_TYPES } from "../ui/labels";

export function MoneyPage({ owner }: { owner: boolean }) {
  const data = useMoney();
  const policy = usePolicy().data;
  const [dialog, setDialog] = useState<"topUp" | "method" | null>(null);

  return (
    <>
      <header className="page-header">
        <div><h1>Spending</h1><p>Test mode: no real money is moved.</p></div>
      </header>
      <Loaded query={data}>
        {(view) => (
          <div className="columns">
            <div className="stack-wide">
              <section className="panel">
                <h2>Budget</h2>
                <Meter label="This month" spent={view.spentThisMonth} limit={view.monthlyBudget} />
                <Meter label="Today" spent={view.spentToday} limit={view.dailyBudget} />
              </section>
              <section className="panel">
                <h2>By category this month</h2>
                {view.byCategory.length === 0 ? <p>No spending yet this month.</p>
                  : <Bars rows={view.byCategory.map((row) => ({ label: row.category, value: row.amount }))} />}
              </section>
              <section className="panel">
                <h2>Last six months</h2>
                <Bars rows={view.byMonth.map((row) => ({ label: monthName(row.month), value: row.amount }))} />
              </section>
            </div>
            <div className="stack-wide">
              <section className="panel">
                <h2>Wallet</h2>
                <p className="balance">{money(view.wallet.available)}</p>
                <p>Available{view.wallet.held > 0 && `. Another ${money(view.wallet.held)} is held for orders in progress`}.</p>
                {owner && <div className="actions"><button type="button" className="button" onClick={() => setDialog("topUp")}>Top up</button></div>}
              </section>
              {policy && (
                <section className="panel">
                  <h2>Payment method</h2>
                  <p>{policy.cardLabel ?? PAYMENT_TYPES[policy.paymentType]}</p>
                  {owner && <div className="actions"><button type="button" className="button button-quiet" onClick={() => setDialog("method")}>Change</button></div>}
                </section>
              )}
              <Movements payments={view.payments} />
            </div>
          </div>
        )}
      </Loaded>
      {dialog === "topUp" && <TopUpDialog onClose={() => setDialog(null)} />}
      {dialog === "method" && policy && <MethodDialog policy={policy} onClose={() => setDialog(null)} />}
    </>
  );
}

function Meter({ label, spent, limit }: { label: string; spent: number; limit: number }) {
  const share = limit > 0 ? spent / limit : spent > 0 ? 1 : 0;
  return (
    <div className={share >= 0.8 ? "meter meter-high" : "meter"}>
      <div className="meter-label"><span>{label}</span><span>{money(spent)} of {money(limit)}</span></div>
      <div className="meter-track" role="meter" aria-label={label} aria-valuemin={0} aria-valuemax={limit} aria-valuenow={Math.min(spent, limit)}>
        <div style={{ width: `${Math.min(100, share * 100)}%` }} />
      </div>
      {share >= 0.8 && <p className="field-hint">{share > 1 ? "Over the limit. Automatic orders wait for approval." : "You have passed 80% of the limit."}</p>}
    </div>
  );
}

function Bars({ rows }: { rows: { label: string; value: number }[] }) {
  const max = Math.max(...rows.map((row) => row.value), 0.01);
  return (
    <dl className="bars">
      {rows.map((row) => (
        <div key={row.label}>
          <dt>{row.label}</dt>
          <dd><span className="bar" style={{ width: `${(row.value / max) * 100}%` }} /><span>{money(row.value)}</span></dd>
        </div>
      ))}
    </dl>
  );
}

function Movements({ payments }: { payments: Money["payments"] }) {
  return (
    <section className="panel">
      <h2>Transactions</h2>
      {payments.length === 0 ? <p>No transactions yet.</p> : (
        <ul className="rows rows-scroll">
          {payments.map((payment) => (
            <li key={payment.id}>
              <span className="rows-main">
                <strong>{OPERATIONS[payment.operation]}{!payment.succeeded && ", declined"}</strong>
                <small>{payment.orderId && <><Link to={`/orders/${payment.orderId}`}>Order #{orderCode(payment.orderId)}</Link>, </>}{dateTime(payment.at)}</small>
              </span>
              <span className="rows-total">{money(payment.amount)}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function TopUpDialog({ onClose }: { onClose: () => void }) {
  const [value, setValue] = useState("50");
  const [requestId] = useState(newRequestId);
  const amount = parseNumber(value);
  const valid = amount >= 1 && amount <= 1000 && Number.isInteger(Math.round(amount * 1e6) / 1e4);
  const topUp = useAction(() => api.post("/money/top-up", { amount, requestId }), { success: `Wallet topped up with ${money(amount)}.` });
  return (
    <Dialog title="Top up wallet" onClose={onClose}>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); topUp.mutate(undefined, { onSuccess: onClose }); }}>
        <Field label="Amount" error={value && !valid ? "Enter an amount between €1 and €1000, to the cent." : undefined}>
          <NumberInput value={value} onChange={setValue} suffix="€" autoFocus />
        </Field>
        <div className="actions"><button className="button" disabled={!valid || topUp.isPending}>Top up</button></div>
      </form>
    </Dialog>
  );
}

const CARDS = [
  { id: "ok", label: "•••• 4242, accepts everything" },
  { id: "limited", label: "•••• 0020, accepts up to €20" },
  { id: "declined", label: "•••• 0002, always declines" },
];

function MethodDialog({ policy, onClose }: { policy: Policy; onClose: () => void }) {
  const [type, setType] = useState<PaymentType>(policy.paymentType);
  const [cardId, setCardId] = useState("ok");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string>();
  const change = useAction(() => api.put("/policy/payment", { type, cardId: type === "CARD" ? cardId : null, password }), {
    success: "Payment method changed.", quiet: true,
  });

  function submit(event: FormEvent) {
    event.preventDefault();
    change.mutate(undefined, { onSuccess: onClose, onError: (failure) => setError(failure.message) });
  }

  return (
    <Dialog title="Payment method" onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <div className="levels">
          {(Object.keys(PAYMENT_TYPES) as PaymentType[]).map((value) => (
            <label key={value} className="level">
              <input type="radio" name="type" checked={type === value} onChange={() => setType(value)} />
              <span><strong>{PAYMENT_TYPES[value]}</strong></span>
            </label>
          ))}
        </div>
        {type === "CARD" && (
          <Field label="Test card" hint="The app does not accept real cards and stores only a token.">
            <select value={cardId} onChange={(event) => setCardId(event.target.value)}>
              {CARDS.map((card) => <option key={card.id} value={card.id}>{card.label}</option>)}
            </select>
          </Field>
        )}
        <Field label="Your password" error={error}>
          <input type="password" autoComplete="current-password" required value={password} onChange={(event) => setPassword(event.target.value)} />
        </Field>
        <div className="actions"><button className="button" disabled={!password || change.isPending}>Change payment method</button></div>
      </form>
    </Dialog>
  );
}
