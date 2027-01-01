import { useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api, newRequestId } from "../api/client";
import { useAction, useOrder, usePolicy } from "../api/queries";
import type { Me, Order, OrderLine, OrderStatus } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded } from "../ui/Field";
import { amount, dateTime, money, orderCode } from "../ui/format";
import { creatorLabel, OPERATIONS, PAYMENT_TYPES } from "../ui/labels";
import { Status } from "./OrdersPage";

type Packs = Record<string, number>;
const linePacks = (packs: Packs) => Object.entries(packs).map(([lineId, count]) => ({ lineId, packs: count }));

export function OrderPage({ me }: { me: Me }) {
  const id = useParams().id!;
  const order = useOrder(id);
  return <Loaded query={order}>{(data) => <Details key={id} order={data} me={me} />}</Loaded>;
}

function Details({ order, me }: { order: Order; me: Me }) {
  const { summary } = order;
  const owner = me.role === "OWNER";
  const pending = ["AWAITING_APPROVAL", "SCHEDULED", "PAYMENT_FAILED"].includes(summary.status);
  const inTransit = summary.status === "PAID" || summary.status === "SHIPPED";
  const policy = usePolicy().data;
  const [packs, setPacks] = useState<Packs | null>(null);
  const [dialog, setDialog] = useState<"cancel" | "deliver" | "refund" | null>(null);

  const approve = useAction(() => api.post<Order>(`/orders/${summary.id}/approve`), {
    success: (result) => result.failureNote ?? `Order #${orderCode(summary.id)} approved.`,
  });
  const edit = useAction((changes: Packs) => api.put<Order>(`/orders/${summary.id}`, { lines: linePacks(changes) }), {
    success: "Order updated.",
  });
  const paymentType = summary.paymentType ?? policy?.paymentType;

  return (
    <>
      <header className="page-header">
        <div>
          <h1>Order #{orderCode(summary.id)}</h1>
          <p>{summary.merchant}, {creatorLabel(summary)} {dateTime(summary.createdAt)}</p>
        </div>
        <Status order={summary} />
      </header>

      {order.failureNote && pending && (
        <p className="notice notice-error">
          {order.failureNote}{" "}
          {summary.status === "PAYMENT_FAILED" && <>Attempt {order.paymentAttempts} of 3. <Link to="/money">Go to wallet</Link></>}
        </p>
      )}

      <div className="columns">
        <div className="stack-wide">
          <section className="panel">
            <h2>Products</h2>
            <ul className="rows">
              {order.lines.map((line) => (
                <li key={line.id}>
                  <span className="rows-main">
                    <strong>{line.product}</strong>
                    <small>{line.brand}, {amount(line.packSize, line.unit)} for {money(line.packPrice)}</small>
                    <small>{line.reason}</small>
                  </span>
                  {packs && pending
                    ? <Stepper label={line.product} value={packs[line.id] ?? line.packs} onChange={(value) => setPacks({ ...packs, [line.id]: value })} />
                    : <span>{lineCount(line)}</span>}
                  <span className="rows-total">{money((packs?.[line.id] ?? line.deliveredPacks ?? line.packs) * line.packPrice)}</span>
                </li>
              ))}
            </ul>
            {packs && pending ? (
              <div className="actions">
                <button type="button" className="button" disabled={edit.isPending}
                  onClick={() => edit.mutate(packs, { onSuccess: () => setPacks(null) })}>Save changes</button>
                <button type="button" className="button button-quiet" onClick={() => setPacks(null)}>Back</button>
              </div>
            ) : <Totals order={order} />}
          </section>

          {pending && owner && !packs && (
            <section className="approve">
              <div>
                <strong>{summary.status === "SCHEDULED" ? "It will go out on its own, but you can send it right away." : "Will you be at the address for the delivery?"}</strong>
                <p>{me.address}, within {order.deliveryHours} h of shipping. {paymentType && `Payment: ${PAYMENT_TYPES[paymentType].toLowerCase()}.`}</p>
              </div>
              <div className="actions">
                <button type="button" className="button button-approve" disabled={approve.isPending} onClick={() => approve.mutate()}>
                  {summary.status === "PAYMENT_FAILED" ? "Retry payment" : `Approve ${money(summary.total)}`}
                </button>
                <button type="button" className="button button-quiet" onClick={() => setPacks({})}>Edit</button>
                <button type="button" className="button button-quiet" onClick={() => setDialog("cancel")}>Cancel or postpone</button>
              </div>
            </section>
          )}
          {pending && !owner && <p className="notice">Only the owner can approve or change the order.</p>}

          {inTransit && (
            <section className="approve">
              <div>
                <strong>Has the delivery arrived?</strong>
                <p>Check what's in the bag. Only what you received is charged, and the products go into the fridge.</p>
              </div>
              <div className="actions">
                <button type="button" className="button button-approve" onClick={() => setDialog("deliver")}>Accept delivery</button>
                {summary.status === "PAID" && owner && (
                  <button type="button" className="button button-quiet" onClick={() => setDialog("cancel")}>Cancel before shipping</button>
                )}
              </div>
            </section>
          )}

          {summary.status === "DELIVERED" && <Receipt order={order} owner={owner} onRefund={() => setDialog("refund")} />}
        </div>

        <div className="stack-wide">
          <Progress order={order} />
          <section className="panel">
            <h2>How it was decided</h2>
            {!order.checks.some((check) => !check.passed && order.decisionNote.includes(check.message)) && <p>{order.decisionNote}</p>}
            <ul className="checks">
              {order.checks.map((check) => (
                <li key={check.code} className={check.passed ? "check-ok" : "check-fail"}>
                  <span className="sr-only">{check.passed ? "Passed:" : "Failed:"}</span>{check.message}
                  {check.code === "MANDATE" && !check.passed && owner && pending && <> <Link to="/rules">Go to rules</Link></>}
                </li>
              ))}
            </ul>
          </section>
        </div>
      </div>

      {dialog === "cancel" && <CancelDialog id={summary.id} onClose={() => setDialog(null)} />}
      {dialog === "deliver" && <DeliverDialog order={order} onClose={() => setDialog(null)} />}
      {dialog === "refund" && <RefundDialog order={order} onClose={() => setDialog(null)} />}
    </>
  );
}

function lineCount(line: OrderLine): string {
  if (line.deliveredPacks !== null && line.deliveredPacks < line.packs) return `${line.deliveredPacks} of ${line.packs}`;
  return `× ${line.packs}`;
}

function Totals({ order }: { order: Order }) {
  const { summary } = order;
  const charged = summary.chargedTotal;
  return (
    <dl className="totals">
      <div><dt>Products</dt><dd>{money(order.subtotal)}</dd></div>
      <div><dt>Delivery</dt><dd>{order.deliveryFee === 0 ? "free" : money(order.deliveryFee)}</dd></div>
      <div className="totals-main"><dt>Total</dt><dd>{money(summary.total)}</dd></div>
      {charged !== null && charged !== summary.total && <div><dt>Charged for what was delivered</dt><dd>{money(charged)}</dd></div>}
      {summary.refundedTotal > 0 && <div><dt>Refunded</dt><dd>{money(summary.refundedTotal)}</dd></div>}
    </dl>
  );
}

const STEPS: { status: OrderStatus; label: string }[] = [
  { status: "AWAITING_APPROVAL", label: "Created" },
  { status: "PAID", label: "Paid" },
  { status: "SHIPPED", label: "Shipped" },
  { status: "DELIVERED", label: "Delivered" },
];

function Progress({ order }: { order: Order }) {
  const { summary } = order;
  const times = [summary.createdAt, order.placedAt, order.shippedAt, summary.deliveredAt];
  if (summary.status === "CANCELLED") {
    return (
      <section className="panel">
        <h2>Cancelled</h2>
        <p>{order.closedAt && dateTime(order.closedAt)}. No amounts are held.{order.failureNote && ` Last reason: ${order.failureNote}`}</p>
      </section>
    );
  }
  return (
    <section className="panel">
      <h2>Progress</h2>
      <ol className="progress">
        {STEPS.map((step, index) => {
          const done = times[index] !== null || (step.status === "SHIPPED" && summary.status === "DELIVERED");
          const label = step.status === "PAID" && summary.paymentType === "CASH" ? "Confirmed" : step.label;
          return (
            <li key={step.status} className={done ? "done" : ""}>
              <span>{label}{index === 0 && summary.createdBy ? ` by ${summary.createdBy}` : ""}{index === 1 && order.approvedBy ? `, approved by ${order.approvedBy}` : ""}</span>
              {times[index] && <time dateTime={times[index]!}>{dateTime(times[index]!)}</time>}
            </li>
          );
        })}
      </ol>
    </section>
  );
}

function Receipt({ order, owner, onRefund }: { order: Order; owner: boolean; onRefund: () => void }) {
  const canRefund = owner && order.lines.some((line) => (line.deliveredPacks ?? 0) > line.refundedPacks);
  return (
    <section className="panel">
      <h2>Receipt {order.receiptNumber}</h2>
      <ul className="rows">
        {order.payments.map((payment) => (
          <li key={payment.id}>
            <span className="rows-main">
              <strong>{OPERATIONS[payment.operation]}{!payment.succeeded && ", declined"}</strong>
              <small>{PAYMENT_TYPES[payment.method]}, {dateTime(payment.at)}</small>
            </span>
            <span className="rows-total">{money(payment.amount)}</span>
          </li>
        ))}
      </ul>
      {canRefund && <div className="actions"><button type="button" className="button button-quiet" onClick={onRefund}>Something is spoiled or wrong</button></div>}
    </section>
  );
}

function Stepper({ label, value, max = 99, onChange }: { label: string; value: number; max?: number; onChange: (value: number) => void }) {
  return (
    <span className="stepper" role="group" aria-label={label}>
      <button type="button" aria-label="Fewer" disabled={value <= 0} onClick={() => onChange(value - 1)}>−</button>
      <output>{value}</output>
      <button type="button" aria-label="More" disabled={value >= max} onClick={() => onChange(value + 1)}>+</button>
    </span>
  );
}

function CancelDialog({ id, onClose }: { id: string; onClose: () => void }) {
  const [days, setDays] = useState("1");
  const cancel = useAction(() => api.post(`/orders/${id}/cancel`, { snoozeDays: Number(days) }), { success: `Order #${orderCode(id)} cancelled.` });
  return (
    <Dialog title={`Cancel order #${orderCode(id)}`} onClose={onClose}>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); cancel.mutate(undefined, { onSuccess: onClose }); }}>
        <Field label="When should the system try again" hint="Until then the products stay on the list but are not ordered automatically.">
          <select value={days} onChange={(event) => setDays(event.target.value)}>
            <option value="1">Tomorrow</option>
            <option value="3">In 3 days</option>
            <option value="7">In a week</option>
            <option value="30">In a month</option>
          </select>
        </Field>
        <div className="actions">
          <button className="button button-stop" disabled={cancel.isPending}>Cancel order</button>
          <button type="button" className="button button-quiet" onClick={onClose}>Back</button>
        </div>
      </form>
    </Dialog>
  );
}

function DeliverDialog({ order, onClose }: { order: Order; onClose: () => void }) {
  const [packs, setPacks] = useState<Packs>(() => Object.fromEntries(order.lines.map((line) => [line.id, line.packs])));
  const products = order.lines.reduce((sum, line) => sum + packs[line.id] * line.packPrice, 0);
  const total = products > 0 ? products + order.deliveryFee : 0;
  const deliver = useAction(() => api.post<Order>(`/orders/${order.summary.id}/deliver`, { lines: linePacks(packs) }), {
    success: "Delivery accepted and the products are in the fridge.",
  });
  return (
    <Dialog title="What did you receive?" onClose={onClose}>
      <ul className="rows">
        {order.lines.map((line) => (
          <li key={line.id}>
            <span className="rows-main"><strong>{line.product}</strong><small>{line.brand}, {amount(line.packSize, line.unit)}</small></span>
            <Stepper label={line.product} value={packs[line.id]} max={line.packs} onChange={(value) => setPacks({ ...packs, [line.id]: value })} />
          </li>
        ))}
      </ul>
      <p>You will be charged <strong>{money(total)}</strong> of {money(order.summary.total)}.</p>
      <div className="actions">
        <button type="button" className="button" disabled={deliver.isPending} onClick={() => deliver.mutate(undefined, { onSuccess: onClose })}>Accept delivery</button>
      </div>
    </Dialog>
  );
}

function RefundDialog({ order, onClose }: { order: Order; onClose: () => void }) {
  const [packs, setPacks] = useState<Packs>({});
  const [reason, setReason] = useState("");
  const [requestId] = useState(newRequestId);
  const total = order.lines.reduce((sum, line) => sum + (packs[line.id] ?? 0) * line.packPrice, 0);
  const refund = useAction(
    () => api.post<Order>(`/orders/${order.summary.id}/refund`, { lines: linePacks(packs), reason, requestId }),
    { success: "Amount refunded." },
  );

  function submit(event: FormEvent) {
    event.preventDefault();
    refund.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title="Refund" onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <ul className="rows">
          {order.lines.filter((line) => (line.deliveredPacks ?? 0) > line.refundedPacks).map((line) => (
            <li key={line.id}>
              <span className="rows-main"><strong>{line.product}</strong><small>{money(line.packPrice)} per pack</small></span>
              <Stepper label={line.product} value={packs[line.id] ?? 0} max={(line.deliveredPacks ?? 0) - line.refundedPacks}
                onChange={(value) => setPacks({ ...packs, [line.id]: value })} />
            </li>
          ))}
        </ul>
        <Field label="What is the problem"><input value={reason} maxLength={200} required onChange={(event) => setReason(event.target.value)} /></Field>
        <p className="field-hint">A refund doesn't remove the product from the fridge. If you threw it out, record that there.</p>
        <div className="actions"><button className="button" disabled={total === 0 || !reason.trim() || refund.isPending}>Refund {money(total)}</button></div>
      </form>
    </Dialog>
  );
}
