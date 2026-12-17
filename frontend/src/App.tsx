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
        <h1>Хладилникът не се отваря</h1>
        <p>{me.error.message}</p>
        <div className="actions">
          <button type="button" className="button" onClick={() => me.refetch()}>Опитай пак</button>
          <button type="button" className="button button-quiet" onClick={signOut}>Изход</button>
        </div>
      </main>
    );
  }
  if (!me.data) return <p className="lonely loading" role="status">Отваряне</p>;
  return <Shell me={me.data} onSignOut={signOut} />;
}

const LINKS = [
  { to: "/", label: "Хладилник" },
  { to: "/list", label: "Списък" },
  { to: "/orders", label: "Поръчки" },
  { to: "/recipes", label: "Рецепти" },
  { to: "/rules", label: "Правила" },
  { to: "/money", label: "Разходи" },
  { to: "/history", label: "История" },
  { to: "/household", label: "Домакинство" },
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
      <a className="skip" href="#content">Към съдържанието</a>
      <aside className={menuOpen ? "door door-open" : "door"}>
        <div className="door-top">
          <Link to="/" className="brand">{me.householdName}</Link>
          <button type="button" className="menu-button" aria-expanded={menuOpen} onClick={() => setMenuOpen(!menuOpen)}>
            {menuOpen ? "Затвори" : "Меню"}
          </button>
        </div>
        <div className="door-inside">
          <nav aria-label="Основна навигация">
            {LINKS.map((link) => (
              <NavLink key={link.to} to={link.to} end={link.to === "/"}>{link.label}</NavLink>
            ))}
          </nav>
          <DoorNote owner={owner} />
          <div className="door-user">
            <span>{me.name}</span>
            <button type="button" onClick={onSignOut}>Изход</button>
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

/** Бележката с магнит на вратата: най-спешната поръчка, за която трябва човек. */
function DoorNote({ owner }: { owner: boolean }) {
  const orders = useOrders().data ?? [];
  const waiting = orders.filter((order) => order.status === "AWAITING_APPROVAL" || order.status === "PAYMENT_FAILED");
  const scheduled = orders.filter((order) => order.status === "SCHEDULED");
  const shipped = orders.filter((order) => order.status === "SHIPPED");
  const order = waiting[0] ?? scheduled[0] ?? shipped[0];
  if (!order) return null;

  const others = waiting.length + scheduled.length + shipped.length - 1;
  const title = waiting.length > 0
    ? order.status === "PAYMENT_FAILED" ? "Плащането не мина" : owner ? "Чака вашето „да“" : "Чака собственика"
    : scheduled.length > 0 ? `Тръгва сама ${timeLeft(order.reviewUntil!)}` : "Доставката пътува";
  return (
    <Link to={`/orders/${order.id}`} className="door-note">
      <strong>{title}</strong>
      <span>{order.triggerNote}</span>
      <span className="door-note-total">{money(order.total)}</span>
      {others > 0 && <small>и още {count(others, "поръчка", "поръчки")}</small>}
    </Link>
  );
}

function Bell() {
  const [open, setOpen] = useState(false);
  const notifications = useNotifications().data ?? [];
  const unread = notifications.filter((item) => !item.read).length;
  const markRead = useAction(() => api.post("/notifications/read"), { quiet: true });
  const { pathname } = useLocation();
  useEffect(() => setOpen(false), [pathname]);

  function toggle() {
    if (open && unread > 0) markRead.mutate();
    setOpen(!open);
  }

  return (
    <div className="bell" onKeyDown={(event) => event.key === "Escape" && open && toggle()}>
      <button type="button" aria-expanded={open} onClick={toggle} className="bell-button">
        Известия{unread > 0 && <span className="badge" aria-label={`${unread} непрочетени`}>{unread}</span>}
      </button>
      {open && (
        <div className="bell-panel">
          {notifications.length === 0 && <p>Няма известия. Тук ще видите поръчки, плащания и изтичащи срокове.</p>}
          <ul>
            {notifications.map((item) => (
              <li key={item.id} className={item.read ? "" : "unread"}>
                {item.orderId ? <Link to={`/orders/${item.orderId}`}>{item.title}</Link> : <strong>{item.title}</strong>}
                <p>{item.body}</p>
                <time dateTime={item.createdAt}>{dateTime(item.createdAt)}</time>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
