import { Link } from "react-router-dom";
import { useOrders } from "../api/queries";
import type { OrderStatus, OrderSummary } from "../api/types";
import { Loaded } from "../ui/Field";
import { dateTime, money, timeLeft } from "../ui/format";
import { statusLabel } from "../ui/labels";

const GROUPS: { title: string; statuses: OrderStatus[] }[] = [
  { title: "Трябва ви решение", statuses: ["AWAITING_APPROVAL", "PAYMENT_FAILED"] },
  { title: "В движение", statuses: ["SCHEDULED", "PAID", "SHIPPED"] },
  { title: "Приключени", statuses: ["DELIVERED", "CANCELLED"] },
];

export function OrdersPage() {
  const orders = useOrders();
  return (
    <>
      <header className="page-header"><div><h1>Поръчки</h1></div></header>
      <Loaded query={orders}>
        {(all) => all.length === 0 ? (
          <div className="panel">
            <p>Още няма поръчки. Първата ще се появи, когато продукт стигне минимума си, или когато я подготвите от <Link to="/list">списъка</Link>.</p>
          </div>
        ) : (
          <div className="stack-wide">
            {GROUPS.map(({ title, statuses }) => {
              const group = all.filter((order) => statuses.includes(order.status));
              return group.length > 0 && (
                <section key={title} className="panel">
                  <h2>{title}</h2>
                  <ul className="rows">{group.map((order) => <Row key={order.id} order={order} />)}</ul>
                </section>
              );
            })}
          </div>
        )}
      </Loaded>
    </>
  );
}

function Row({ order }: { order: OrderSummary }) {
  return (
    <li>
      <Link to={`/orders/${order.id}`} className="rows-link">
        <span className="rows-main">
          <strong>{order.triggerNote}</strong>
          <small>
            №{order.id} от {order.merchant}, {order.origin === "AUTO" ? "създадена автоматично" : "създадена от вас"} {dateTime(order.createdAt)}
          </small>
        </span>
        <Status order={order} />
        <span className="rows-total">{money((order.chargedTotal ?? order.total) - order.refundedTotal)}</span>
      </Link>
    </li>
  );
}

export function Status({ order }: { order: OrderSummary }) {
  return (
    <span className={`status status-${order.status.toLowerCase().replace("_", "-")}`}>
      {order.status === "SCHEDULED" && order.reviewUntil
        ? `Тръгва сама ${timeLeft(order.reviewUntil)}`
        : statusLabel(order.status, order.paymentType)}
    </span>
  );
}
