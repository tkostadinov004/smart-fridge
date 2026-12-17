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
          <h1>Хладилник</h1>
          {stock.data && <p>{summary(stock.data)}</p>}
        </div>
        <button type="button" className="button" onClick={() => setAdding(true)}>Сложи продукт</button>
      </header>

      {policy?.vacationUntil && daysUntil(policy.vacationUntil) >= 0 && (
        <p className="notice">Режим „ваканция“ до {day(policy.vacationUntil)}: нищо не се поръчва автоматично. <Link to="/rules">Промени</Link></p>
      )}

      <Loaded query={stock}>
        {(items) => items.length === 0 ? (
          <div className="shelf shelf-empty">
            <p>Рафтовете са празни. Сложете първия продукт и му задайте минимум, за да се поръчва сам.</p>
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
    { success: `Извадихте ${amount(step, item.unit)} „${item.name}“.` },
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
        onClick={() => consume.mutate()} aria-label={`Извади ${amount(step || stepFor(item.unit), item.unit)} ${item.name}`}>
        −{amount(step || stepFor(item.unit), item.unit)}
      </button>
    </li>
  );
}

function noteFor(item: Stock): { text: string; urgent: boolean } {
  const days = item.nearestExpiry ? daysUntil(item.nearestExpiry) : null;
  if (days !== null && days < 0) return { text: "С изтекъл срок", urgent: true };
  if (item.onOrder > 0) return { text: `Поръчани ${amount(item.onOrder, item.unit)}`, urgent: false };
  if (item.quantity === 0) return { text: "Свърши", urgent: true };
  if (item.low) return { text: "На минимума", urgent: true };
  if (days === 0) return { text: "Изтича днес", urgent: true };
  if (days === 1) return { text: "Изтича утре", urgent: true };
  if (days !== null && days <= 14) return { text: `До ${day(item.nearestExpiry!)}`, urgent: false };
  return { text: "", urgent: false };
}

function summary(items: Stock[]): string {
  const inside = items.filter((item) => item.quantity > 0);
  const low = items.filter((item) => item.low).length;
  const expiring = inside.filter((item) => item.nearestExpiry && daysUntil(item.nearestExpiry) <= 2).length;
  return [
    count(inside.length, "продукт вътре", "продукта вътре"),
    low > 0 && count(low, "е на минимума", "са на минимума"),
    expiring > 0 && count(expiring, "изтича до два дни", "изтичат до два дни"),
  ].filter(Boolean).join(", ") + ".";
}

function byCategory(items: Stock[]): [Category, Stock[]][] {
  return (Object.keys(CATEGORIES) as Category[])
    .map((category): [Category, Stock[]] => [category, items.filter((item) => item.category === category)])
    .filter(([, products]) => products.length > 0);
}
