import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import { useAction, usePolicy, useStock } from "../api/queries";
import type { Category, FridgeChange, Stock } from "../api/types";
import { Loaded } from "../ui/Field";
import { amount, count, day, daysUntil, stepFor } from "../ui/format";
import { CATEGORIES } from "../ui/labels";
import { Vessel } from "../ui/Vessel";
import { AddDialog } from "./AddDialog";
import { ProductDialog } from "./ProductDialog";

export function FridgePage({ owner }: { owner: boolean }) {
  const stock = useStock();
  const policy = usePolicy().data;
  const [adding, setAdding] = useState(false);
  const [openId, setOpenId] = useState<number | null>(null);
  const opened = stock.data?.find((item) => item.productId === openId);

  return (
    <>
      <header className="page-header">
        <div>
          <h1>Fridge</h1>
          {stock.data && <p>{summary(stock.data)}</p>}
        </div>
        <button type="button" className="button" onClick={() => setAdding(true)}>Add product</button>
      </header>

      {policy?.vacationUntil && daysUntil(policy.vacationUntil) >= 0 && (
        <p className="notice">Vacation mode until {day(policy.vacationUntil)}: nothing is ordered automatically. <Link to="/rules">Change</Link></p>
      )}

      <Loaded query={stock}>
        {(items) => items.length === 0 ? (
          <div className="shelf shelf-empty">
            <p>The shelves are empty. Add your first product and set a minimum so it gets reordered automatically.</p>
          </div>
        ) : (
          <div className="shelves">
            {byCategory(items).map(([category, products]) => (
              <section key={category} className="shelf" style={{ flexGrow: products.length }}>
                <ul>
                  {products.map((item) => <ShelfItem key={item.productId} item={item} onOpen={() => setOpenId(item.productId)} />)}
                </ul>
                <h2>{CATEGORIES[category]}</h2>
              </section>
            ))}
          </div>
        )}
      </Loaded>

      {adding && <AddDialog onClose={() => setAdding(false)} />}
      {opened && <ProductDialog item={opened} owner={owner} onClose={() => setOpenId(null)} />}
    </>
  );
}

function ShelfItem({ item, onOpen }: { item: Stock; onOpen: () => void }) {
  const step = Math.min(stepFor(item.unit), item.quantity);
  const consume = useAction(
    () => api.post<FridgeChange>("/fridge/consume", { productId: item.productId, quantity: step, thrownAway: false }),
    { success: `You took out ${amount(step, item.unit)} of “${item.name}”.` },
  );
  const minimum = item.rule && item.rule.minQuantity > 0 ? item.rule.minQuantity / item.fullQuantity : null;
  const note = noteFor(item);

  return (
    <li className={item.low ? "item item-low" : "item"}>
      <button type="button" className="item-open" onClick={onOpen}>
        <Vessel shape={item.vessel} category={item.category} fill={item.quantity / item.fullQuantity} minimum={minimum} />
        <span className="item-name">{item.name}</span>
        <span className="item-quantity">{amount(item.quantity, item.unit)}</span>
        <span className={note.urgent ? "item-note urgent" : "item-note"}>{note.text}</span>
      </button>
      <button type="button" className="item-take" disabled={item.quantity === 0 || consume.isPending}
        onClick={() => consume.mutate()} aria-label={`Take out ${amount(step || stepFor(item.unit), item.unit)} of ${item.name}`}>
        −{amount(step || stepFor(item.unit), item.unit)}
      </button>
    </li>
  );
}

function noteFor(item: Stock): { text: string; urgent: boolean } {
  const days = item.nearestExpiry ? daysUntil(item.nearestExpiry) : null;
  if (days !== null && days < 0) return { text: "Expired", urgent: true };
  if (item.onOrder > 0) return { text: `${amount(item.onOrder, item.unit)} on order`, urgent: false };
  if (item.quantity === 0) return { text: "Out", urgent: true };
  if (item.low) return { text: "At minimum", urgent: true };
  if (days === 0) return { text: "Expires today", urgent: true };
  if (days === 1) return { text: "Expires tomorrow", urgent: true };
  if (days !== null && days <= 14) return { text: `Until ${day(item.nearestExpiry!)}`, urgent: false };
  return { text: "", urgent: false };
}

function summary(items: Stock[]): string {
  const inside = items.filter((item) => item.quantity > 0);
  const low = items.filter((item) => item.low).length;
  const expiring = inside.filter((item) => item.nearestExpiry && daysUntil(item.nearestExpiry) <= 2).length;
  return [
    count(inside.length, "product inside", "products inside"),
    low > 0 && count(low, "at minimum", "at minimum"),
    expiring > 0 && count(expiring, "expiring within two days", "expiring within two days"),
  ].filter(Boolean).join(", ") + ".";
}

function byCategory(items: Stock[]): [Category, Stock[]][] {
  return (Object.keys(CATEGORIES) as Category[])
    .map((category): [Category, Stock[]] => [category, items.filter((item) => item.category === category)])
    .filter(([, products]) => products.length > 0);
}
