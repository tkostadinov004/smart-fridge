import { Link } from "react-router-dom";
import { useOrders } from "../api/queries";
import type { OrderStatus, OrderSummary } from "../api/types";
import { Loaded } from "../ui/Field";
import { dateTime, money, timeLeft } from "../ui/format";
import { statusLabel } from "../ui/labels";

const GROUPS: { title: string; statuses: OrderStatus[] }[] = [
  { title: "Needs your decision", statuses: ["AWAITING_APPROVAL", "PAYMENT_FAILED"] },
  { title: "In progress", statuses: ["SCHEDULED", "PAID", "SHIPPED"] },
  { title: "Completed", statuses: ["DELIVERED", "CANCELLED"] },
];

export function OrdersPage() {
  const orders = useOrders();
  return (
    <>
      <header className="page-header"><div><h1>Orders</h1></div></header>
      <Loaded query={orders}>
        {(all) => all.length === 0 ? (
          <div className="panel">
            <p>No orders yet. The first one will appear when a product reaches its minimum, or when you prepare one from the <Link to="/list">list</Link>.</p>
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
            #{order.id} from {order.merchant}, {order.origin === "AUTO" ? "created automatically" : "created by you"} {dateTime(order.createdAt)}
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
        ? `Goes out on its own ${timeLeft(order.reviewUntil)}`
        : statusLabel(order.status, order.paymentType)}
    </span>
  );
}
