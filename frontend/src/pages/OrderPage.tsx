import { useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api, newRequestId } from "../api/client";
import { useAction, useOrder, usePolicy } from "../api/queries";
import type { Me, Order, OrderLine, OrderStatus } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded } from "../ui/Field";
import { amount, dateTime, money } from "../ui/format";
import { OPERATIONS, PAYMENT_TYPES } from "../ui/labels";
import { Status } from "./OrdersPage";

type Packs = Record<number, number>;
const linePacks = (packs: Packs) => Object.entries(packs).map(([lineId, count]) => ({ lineId: Number(lineId), packs: count }));

export function OrderPage({ me }: { me: Me }) {
  const id = Number(useParams().id);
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
    success: (result) => result.failureNote ?? `Поръчка №${summary.id} е одобрена.`,
  });
  const edit = useAction((changes: Packs) => api.put<Order>(`/orders/${summary.id}`, { lines: linePacks(changes) }), {
    success: "Поръчката е променена.",
  });
  const paymentType = summary.paymentType ?? policy?.paymentType;

  return (
    <>
      <header className="page-header">
        <div>
          <h1>Поръчка №{summary.id}</h1>
          <p>{summary.merchant}, {summary.origin === "AUTO" ? "създадена автоматично" : "създадена от човек"} {dateTime(summary.createdAt)}</p>
        </div>
        <Status order={summary} />
      </header>

      {order.failureNote && pending && (
        <p className="notice notice-error">
          {order.failureNote}{" "}
          {summary.status === "PAYMENT_FAILED" && <>Опит {order.paymentAttempts} от 3. <Link to="/money">Към портфейла</Link></>}
        </p>
      )}

      <div className="columns">
        <div className="stack-wide">
          <section className="panel">
            <h2>Продукти</h2>
            <ul className="rows">
              {order.lines.map((line) => (
                <li key={line.id}>
                  <span className="rows-main">
                    <strong>{line.product}</strong>
                    <small>{line.brand}, {amount(line.packSize, line.unit)} за {money(line.packPrice)}</small>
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
                  onClick={() => edit.mutate(packs, { onSuccess: () => setPacks(null) })}>Запази промените</button>
                <button type="button" className="button button-quiet" onClick={() => setPacks(null)}>Назад</button>
              </div>
            ) : <Totals order={order} />}
          </section>

          {pending && owner && !packs && (
            <section className="approve">
              <div>
                <strong>{summary.status === "SCHEDULED" ? "Ще тръгне сама, но можете да я пуснете веднага." : "Ще сте ли на адреса за доставката?"}</strong>
                <p>{me.address}, до {order.deliveryHours} ч след изпращането. {paymentType && `Плащане: ${PAYMENT_TYPES[paymentType].toLowerCase()}.`}</p>
              </div>
              <div className="actions">
                <button type="button" className="button button-approve" disabled={approve.isPending} onClick={() => approve.mutate()}>
                  {summary.status === "PAYMENT_FAILED" ? "Опитай плащането пак" : `Одобри ${money(summary.total)}`}
                </button>
                <button type="button" className="button button-quiet" onClick={() => setPacks({})}>Промени</button>
                <button type="button" className="button button-quiet" onClick={() => setDialog("cancel")}>Откажи или отложи</button>
              </div>
            </section>
          )}
          {pending && !owner && <p className="notice">Само собственикът може да одобри или промени поръчката.</p>}

          {inTransit && (
            <section className="approve">
              <div>
                <strong>Доставката дойде?</strong>
                <p>Проверете какво е в плика. Таксува се само полученото, а продуктите влизат в хладилника.</p>
              </div>
              <div className="actions">
                <button type="button" className="button button-approve" onClick={() => setDialog("deliver")}>Приеми доставката</button>
                {summary.status === "PAID" && owner && (
                  <button type="button" className="button button-quiet" onClick={() => setDialog("cancel")}>Откажи преди изпращане</button>
                )}
              </div>
            </section>
          )}

          {summary.status === "DELIVERED" && <Receipt order={order} owner={owner} onRefund={() => setDialog("refund")} />}
        </div>

        <div className="stack-wide">
          <Progress order={order} />
          <section className="panel">
            <h2>Как беше решено</h2>
            {!order.checks.some((check) => !check.passed && order.decisionNote.includes(check.message)) && <p>{order.decisionNote}</p>}
            <ul className="checks">
              {order.checks.map((check) => (
                <li key={check.code} className={check.passed ? "check-ok" : "check-fail"}>
                  <span className="sr-only">{check.passed ? "Спазено:" : "Нарушено:"}</span>{check.message}
                  {check.code === "MANDATE" && !check.passed && owner && pending && <> <Link to="/rules">Към правилата</Link></>}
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
  if (line.deliveredPacks !== null && line.deliveredPacks < line.packs) return `${line.deliveredPacks} от ${line.packs}`;
  return `× ${line.packs}`;
}

function Totals({ order }: { order: Order }) {
  const { summary } = order;
  const charged = summary.chargedTotal;
  return (
    <dl className="totals">
      <div><dt>Продукти</dt><dd>{money(order.subtotal)}</dd></div>
      <div><dt>Доставка</dt><dd>{order.deliveryFee === 0 ? "безплатна" : money(order.deliveryFee)}</dd></div>
      <div className="totals-main"><dt>Общо</dt><dd>{money(summary.total)}</dd></div>
      {charged !== null && charged !== summary.total && <div><dt>Таксувано за доставеното</dt><dd>{money(charged)}</dd></div>}
      {summary.refundedTotal > 0 && <div><dt>Върнато</dt><dd>{money(summary.refundedTotal)}</dd></div>}
    </dl>
  );
}

const STEPS: { status: OrderStatus; label: string }[] = [
  { status: "AWAITING_APPROVAL", label: "Създадена" },
  { status: "PAID", label: "Платена" },
  { status: "SHIPPED", label: "Изпратена" },
  { status: "DELIVERED", label: "Доставена" },
];

function Progress({ order }: { order: Order }) {
  const { summary } = order;
  const times = [summary.createdAt, order.placedAt, order.shippedAt, summary.deliveredAt];
  if (summary.status === "CANCELLED") {
    return (
      <section className="panel">
        <h2>Отказана</h2>
        <p>{order.closedAt && dateTime(order.closedAt)}. Блокирани суми няма.{order.failureNote && ` Последна причина: ${order.failureNote}`}</p>
      </section>
    );
  }
  return (
    <section className="panel">
      <h2>Докъде е стигнала</h2>
      <ol className="progress">
        {STEPS.map((step, index) => {
          const done = times[index] !== null || (step.status === "SHIPPED" && summary.status === "DELIVERED");
          const label = step.status === "PAID" && summary.paymentType === "CASH" ? "Потвърдена" : step.label;
          return (
            <li key={step.status} className={done ? "done" : ""}>
              <span>{label}{index === 1 && order.approvedBy ? `, одобри ${order.approvedBy}` : ""}</span>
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
      <h2>Касова бележка {order.receiptNumber}</h2>
      <ul className="rows">
        {order.payments.map((payment) => (
          <li key={payment.id}>
            <span className="rows-main">
              <strong>{OPERATIONS[payment.operation]}{!payment.succeeded && ", отказано"}</strong>
              <small>{PAYMENT_TYPES[payment.method]}, {dateTime(payment.at)}</small>
            </span>
            <span className="rows-total">{money(payment.amount)}</span>
          </li>
        ))}
      </ul>
      {canRefund && <div className="actions"><button type="button" className="button button-quiet" onClick={onRefund}>Нещо е развалено или сгрешено</button></div>}
    </section>
  );
}

function Stepper({ label, value, max = 99, onChange }: { label: string; value: number; max?: number; onChange: (value: number) => void }) {
  return (
    <span className="stepper" role="group" aria-label={label}>
      <button type="button" aria-label="По-малко" disabled={value <= 0} onClick={() => onChange(value - 1)}>−</button>
      <output>{value}</output>
      <button type="button" aria-label="Повече" disabled={value >= max} onClick={() => onChange(value + 1)}>+</button>
    </span>
  );
}

function CancelDialog({ id, onClose }: { id: number; onClose: () => void }) {
  const [days, setDays] = useState("1");
  const cancel = useAction(() => api.post(`/orders/${id}/cancel`, { snoozeDays: Number(days) }), { success: `Поръчка №${id} е отказана.` });
  return (
    <Dialog title={`Отказ на поръчка №${id}`} onClose={onClose}>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); cancel.mutate(undefined, { onSuccess: onClose }); }}>
        <Field label="Кога системата да опита пак" hint="Дотогава продуктите остават в списъка, но не се поръчват сами.">
          <select value={days} onChange={(event) => setDays(event.target.value)}>
            <option value="1">Утре</option>
            <option value="3">След 3 дни</option>
            <option value="7">След седмица</option>
            <option value="30">След месец</option>
          </select>
        </Field>
        <div className="actions">
          <button className="button button-stop" disabled={cancel.isPending}>Откажи поръчката</button>
          <button type="button" className="button button-quiet" onClick={onClose}>Назад</button>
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
    success: "Доставката е приета и продуктите са в хладилника.",
  });
  return (
    <Dialog title="Какво получихте?" onClose={onClose}>
      <ul className="rows">
        {order.lines.map((line) => (
          <li key={line.id}>
            <span className="rows-main"><strong>{line.product}</strong><small>{line.brand}, {amount(line.packSize, line.unit)}</small></span>
            <Stepper label={line.product} value={packs[line.id]} max={line.packs} onChange={(value) => setPacks({ ...packs, [line.id]: value })} />
          </li>
        ))}
      </ul>
      <p>Ще се таксуват <strong>{money(total)}</strong> от {money(order.summary.total)}.</p>
      <div className="actions">
        <button type="button" className="button" disabled={deliver.isPending} onClick={() => deliver.mutate(undefined, { onSuccess: onClose })}>Приеми доставката</button>
      </div>
    </Dialog>
  );
}

function RefundDialog({ order, onClose }: { order: Order; onClose: () => void }) {
  const [packs, setPacks] = useState<Packs>({});
  const [reason, setReason] = useState("");
  // Един и същ номер за целия диалог: повторно натискане не връща парите два пъти.
  const [requestId] = useState(newRequestId);
  const total = order.lines.reduce((sum, line) => sum + (packs[line.id] ?? 0) * line.packPrice, 0);
  const refund = useAction(
    () => api.post<Order>(`/orders/${order.summary.id}/refund`, { lines: linePacks(packs), reason, requestId }),
    { success: "Сумата е върната." },
  );

  function submit(event: FormEvent) {
    event.preventDefault();
    refund.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title="Връщане на пари" onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <ul className="rows">
          {order.lines.filter((line) => (line.deliveredPacks ?? 0) > line.refundedPacks).map((line) => (
            <li key={line.id}>
              <span className="rows-main"><strong>{line.product}</strong><small>{money(line.packPrice)} за опаковка</small></span>
              <Stepper label={line.product} value={packs[line.id] ?? 0} max={(line.deliveredPacks ?? 0) - line.refundedPacks}
                onChange={(value) => setPacks({ ...packs, [line.id]: value })} />
            </li>
          ))}
        </ul>
        <Field label="Какъв е проблемът"><input value={reason} maxLength={200} required onChange={(event) => setReason(event.target.value)} /></Field>
        <p className="field-hint">Връщането не вади продукта от хладилника. Ако сте го изхвърлили, отбележете го там.</p>
        <div className="actions"><button className="button" disabled={total === 0 || !reason.trim() || refund.isPending}>Върни {money(total)}</button></div>
      </form>
    </Dialog>
  );
}
