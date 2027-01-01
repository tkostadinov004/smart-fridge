import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useState } from "react";
import { Link, NavLink, Navigate, Route, Routes, useLocation } from "react-router-dom";
import { api, setSessionExpiredHandler, token } from "./api/client";
import { useAction, useMe, useNotifications, useOrders } from "./api/queries";
import type { Me, Session } from "./api/types";
import { AuthPage } from "./pages/AuthPage";
import { FridgePage } from "./pages/FridgePage";
import { HistoryPage } from "./pages/HistoryPage";
import { HouseholdPage } from "./pages/HouseholdPage";
import { ListPage } from "./pages/ListPage";
import { MoneyPage } from "./pages/MoneyPage";
import { OrderPage } from "./pages/OrderPage";
import { OrdersPage } from "./pages/OrdersPage";
import { RecipesPage } from "./pages/RecipesPage";
import { RulesPage } from "./pages/RulesPage";
import { count, dateTime, money, timeLeft } from "./ui/format";

export function App() {
  const client = useQueryClient();
  const [signedIn, setSignedIn] = useState(() => token.get() !== null);
  const me = useMe(signedIn);

  const signOut = useCallback(() => {
    token.clear();
    setSignedIn(false);
    client.clear();
  }, [client]);
  useEffect(() => setSessionExpiredHandler(signOut), [signOut]);

  function signIn(session: Session) {
    client.clear();
    token.set(session.token);
    client.setQueryData(["me"], session.me);
    setSignedIn(true);
  }

  if (!signedIn) return <AuthPage onSignIn={signIn} />;
  if (me.error && !me.data) {
    return (
      <main className="lonely">
        <h1>The fridge won't open</h1>
        <p>{me.error.message}</p>
        <div className="actions">
          <button type="button" className="button" onClick={() => me.refetch()}>Try again</button>
          <button type="button" className="button button-quiet" onClick={signOut}>Sign out</button>
        </div>
      </main>
    );
  }
  if (!me.data) return <p className="lonely loading" role="status">Opening</p>;
  return <Shell me={me.data} onSignOut={signOut} />;
}

const LINKS = [
  { to: "/", label: "Fridge" },
  { to: "/list", label: "List" },
  { to: "/orders", label: "Orders" },
  { to: "/recipes", label: "Recipes" },
  { to: "/rules", label: "Rules" },
  { to: "/money", label: "Spending" },
  { to: "/history", label: "History" },
  { to: "/household", label: "Household" },
];

function Shell({ me, onSignOut }: { me: Me; onSignOut: () => void }) {
  const [menuOpen, setMenuOpen] = useState(false);
  const { pathname } = useLocation();
  useEffect(() => {
    setMenuOpen(false);
    window.scrollTo(0, 0);
  }, [pathname]);
  const owner = me.role === "OWNER";

  return (
    <div className="app">
      <a className="skip" href="#content">Skip to content</a>
      <aside className={menuOpen ? "door door-open" : "door"}>
        <div className="door-top">
          <Link to="/" className="brand">{me.householdName}</Link>
          <button type="button" className="menu-button" aria-expanded={menuOpen} onClick={() => setMenuOpen(!menuOpen)}>
            {menuOpen ? "Close" : "Menu"}
          </button>
        </div>
        <div className="door-inside">
          <nav aria-label="Main navigation">
            {LINKS.map((link) => (
              <NavLink key={link.to} to={link.to} end={link.to === "/"}>{link.label}</NavLink>
            ))}
          </nav>
          <DoorNote owner={owner} />
          <div className="door-user">
            <span>{me.name}</span>
            <button type="button" onClick={onSignOut}>Sign out</button>
          </div>
        </div>
      </aside>
      <main id="content" className="interior" tabIndex={-1}>
        <Bell />
        <Routes>
          <Route path="/" element={<FridgePage owner={owner} />} />
          <Route path="/list" element={<ListPage owner={owner} />} />
          <Route path="/orders" element={<OrdersPage />} />
          <Route path="/orders/:id" element={<OrderPage me={me} />} />
          <Route path="/recipes" element={<RecipesPage owner={owner} />} />
          <Route path="/rules" element={<RulesPage owner={owner} />} />
          <Route path="/money" element={<MoneyPage owner={owner} />} />
          <Route path="/history" element={<HistoryPage />} />
          <Route path="/household" element={<HouseholdPage owner={owner} />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  );
}

function DoorNote({ owner }: { owner: boolean }) {
  const orders = useOrders().data ?? [];
  const waiting = orders.filter((order) => order.status === "AWAITING_APPROVAL" || order.status === "PAYMENT_FAILED");
  const scheduled = orders.filter((order) => order.status === "SCHEDULED");
  const shipped = orders.filter((order) => order.status === "SHIPPED");
  const order = waiting[0] ?? scheduled[0] ?? shipped[0];
  if (!order) return null;

  const others = waiting.length + scheduled.length + shipped.length - 1;
  const title = waiting.length > 0
    ? order.status === "PAYMENT_FAILED" ? "Payment failed" : owner ? "Waiting for your approval" : "Waiting for the owner"
    : scheduled.length > 0 ? `Goes out on its own ${timeLeft(order.reviewUntil!)}` : "Delivery on the way";
  return (
    <Link to={`/orders/${order.id}`} className="door-note">
      <strong>{title}</strong>
      <span>{order.triggerNote}</span>
      <span className="door-note-total">{money(order.total)}</span>
      {others > 0 && <small>and {count(others, "more order", "more orders")}</small>}
    </Link>
  );
}

function Bell() {
  const [open, setOpen] = useState(false);
  const notifications = useNotifications().data ?? [];
  const unread = notifications.filter((item) => !item.read).length;
  const markAllRead = useAction(() => api.post("/notifications/read"));
  const markRead = useAction((id: string) => api.post(`/notifications/${id}/read`));
  const remove = useAction((id: string) => api.delete(`/notifications/${id}`));
  const { pathname } = useLocation();
  useEffect(() => setOpen(false), [pathname]);

  return (
    <div className="bell" onKeyDown={(event) => event.key === "Escape" && setOpen(false)}>
      <button type="button" aria-expanded={open} onClick={() => setOpen(!open)} className="bell-button">
        Notifications{unread > 0 && <span className="badge" aria-label={`${unread} unread`}>{unread}</span>}
      </button>
      {open && (
        <div className="bell-panel">
          {notifications.length === 0 && <p>No notifications. Orders, payments and expiry dates will show up here.</p>}
          {unread > 0 && (
            <button type="button" className="link-button" disabled={markAllRead.isPending} onClick={() => markAllRead.mutate()}>
              Mark all as read
            </button>
          )}
          <ul>
            {notifications.map((item) => (
              <li key={item.id} className={item.read ? "" : "unread"}>
                {item.orderId ? <Link to={`/orders/${item.orderId}`}>{item.title}</Link> : <strong>{item.title}</strong>}
                <p>{item.body}</p>
                <time dateTime={item.createdAt}>{dateTime(item.createdAt)}</time>
                <div className="actions">
                  {!item.read && (
                    <button type="button" className="link-button" disabled={markRead.isPending}
                      aria-label={`Mark as read: ${item.title}`} onClick={() => markRead.mutate(item.id)}>Mark as read</button>
                  )}
                  <button type="button" className="link-button" disabled={remove.isPending}
                    aria-label={`Remove: ${item.title}`} onClick={() => remove.mutate(item.id)}>Remove</button>
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
