import { useState } from "react";
import { Link } from "react-router-dom";
import { useAudit, useEvents } from "../api/queries";
import { Loaded } from "../ui/Field";
import { amount, dateTime } from "../ui/format";
import { EVENTS } from "../ui/labels";

export function HistoryPage() {
  const [tab, setTab] = useState<"fridge" | "decisions">("fridge");
  const events = useEvents();
  const audit = useAudit();
  return (
    <>
      <header className="page-header">
        <div><h1>История</h1><p>Кой какво е свършил и защо системата е решила така.</p></div>
      </header>
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === "fridge"} onClick={() => setTab("fridge")}>Продукти</button>
        <button type="button" role="tab" aria-selected={tab === "decisions"} onClick={() => setTab("decisions")}>Решения и плащания</button>
      </div>
      <section className="panel">
        {tab === "fridge" ? (
          <Loaded query={events}>
            {(all) => all.length === 0 ? <p>През последните 30 дни нищо не е слагано или вадено.</p> : (
              <ul className="rows">
                {all.map((event) => (
                  <li key={event.id}>
                    <span className="rows-main">
                      <span><strong>{event.actor}</strong> {EVENTS[event.type]} {amount(event.quantity, event.unit)} „{event.product}“</span>
                      {event.note && <small>{event.note}</small>}
                    </span>
                    <time dateTime={event.at}>{dateTime(event.at)}</time>
                  </li>
                ))}
              </ul>
            )}
          </Loaded>
        ) : (
          <Loaded query={audit}>
            {(all) => (
              <ul className="rows">
                {all.map((entry) => (
                  <li key={entry.id}>
                    <span className="rows-main">
                      <span><strong>{entry.action}</strong>, {entry.actor}</span>
                      <small>{entry.detail} {entry.orderId && entry.action !== "Обединена чернова" && <Link to={`/orders/${entry.orderId}`}>Поръчка №{entry.orderId}</Link>}</small>
                    </span>
                    <time dateTime={entry.at}>{dateTime(entry.at)}</time>
                  </li>
                ))}
              </ul>
            )}
          </Loaded>
        )}
      </section>
    </>
  );
}
