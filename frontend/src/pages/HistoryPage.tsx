import { useState } from "react";
import { Link } from "react-router-dom";
import { useAudit, useEvents } from "../api/queries";
import { Loaded } from "../ui/Field";
import { amount, dateTime, orderCode } from "../ui/format";
import { EVENTS } from "../ui/labels";

export function HistoryPage() {
  const [tab, setTab] = useState<"fridge" | "decisions">("fridge");
  const events = useEvents();
  const audit = useAudit();
  return (
    <>
      <header className="page-header">
        <div><h1>History</h1><p>Who did what, and why the system decided as it did.</p></div>
      </header>
      <div className="tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === "fridge"} onClick={() => setTab("fridge")}>Products</button>
        <button type="button" role="tab" aria-selected={tab === "decisions"} onClick={() => setTab("decisions")}>Decisions and payments</button>
      </div>
      <section className="panel">
        {tab === "fridge" ? (
          <Loaded query={events}>
            {(all) => all.length === 0 ? <p>Nothing has been added or taken out in the last 30 days.</p> : (
              <ul className="rows">
                {all.map((event) => (
                  <li key={event.id}>
                    <span className="rows-main">
                      <span><strong>{event.actor}</strong> {EVENTS[event.type]} {amount(event.quantity, event.unit)} of “{event.product}”</span>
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
                      <small>{entry.detail} {entry.orderId && entry.action !== "Draft merged" && <Link to={`/orders/${entry.orderId}`}>Order #{orderCode(entry.orderId)}</Link>}</small>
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
