import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api/client";
import { useAction, useProducts, useShopping } from "../api/queries";
import type { FridgeChange, Product, ShoppingList } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded, NumberInput } from "../ui/Field";
import { amount, count, dateTime, money, parseNumber } from "../ui/format";
import { ProductPicker } from "../ui/ProductPicker";

export function ListPage({ owner }: { owner: boolean }) {
  const list = useShopping();
  const [adding, setAdding] = useState(false);
  return (
    <>
      <header className="page-header">
        <div>
          <h1>Shopping list</h1>
          <p>Products that run low are added automatically. You add everything else.</p>
        </div>
        <button type="button" className="button" onClick={() => setAdding(true)}>{owner ? "Add to list" : "Suggest a product"}</button>
      </header>
      <Loaded query={list}>{(data) => <Content data={data} owner={owner} />}</Loaded>
      {adding && <AddToList owner={owner} onClose={() => setAdding(false)} />}
    </>
  );
}

function Content({ data, owner }: { data: ShoppingList; owner: boolean }) {
  const accept = useAction((id: number) => api.post(`/shopping/${id}/accept`), { success: "Suggestion accepted." });
  const remove = useAction((id: number) => api.delete(`/shopping/${id}`), { success: "Removed from the list." });

  if (data.low.length === 0 && data.items.length === 0) {
    return <div className="panel"><p>Nothing is running low and the list is empty.</p></div>;
  }
  return (
    <div className="columns">
      <div className="stack-wide">
        {data.low.length > 0 && (
          <section className="panel">
            <h2>At minimum</h2>
            <ul className="rows">
              {data.low.map((item) => (
                <li key={item.productId}>
                  <span className="rows-main">
                    <strong>{item.product}</strong>
                    <small>
                      {item.onOrder > 0 ? `${amount(item.onOrder, item.unit)} already on order`
                        : item.snoozedUntil ? `Automatic ordering postponed until ${dateTime(item.snoozedUntil)}`
                        : "Will be included in the next order"}
                    </small>
                  </span>
                  {item.onOrder === 0 && <span>{amount(item.quantity, item.unit)}</span>}
                </li>
              ))}
            </ul>
          </section>
        )}
        {data.items.length > 0 && (
          <section className="panel">
            <h2>Added manually</h2>
            <ul className="rows">
              {data.items.map((item) => (
                <li key={item.id}>
                  <span className="rows-main">
                    <strong>{item.product}</strong>
                    <small>{item.status === "PROPOSED" ? "Suggested by" : "Added by"} {item.addedBy}{item.note && `, ${item.note}`}</small>
                  </span>
                  <span>{amount(item.quantity, item.unit)}</span>
                  {item.status === "ORDERED" && item.orderId ? <Link to={`/orders/${item.orderId}`}>Order #{item.orderId}</Link> : (
                    <span className="rows-actions">
                      {item.status === "PROPOSED" && owner && (
                        <button type="button" className="button button-small" onClick={() => accept.mutate(item.id)}>Accept</button>
                      )}
                      {(owner || item.status === "PROPOSED") && (
                        <button type="button" className="link-button" onClick={() => remove.mutate(item.id)}>Remove</button>
                      )}
                    </span>
                  )}
                </li>
              ))}
            </ul>
          </section>
        )}
      </div>
      {data.quotes.length > 0 && <Quotes quotes={data.quotes} owner={owner} />}
    </div>
  );
}

function Quotes({ quotes, owner }: { quotes: ShoppingList["quotes"]; owner: boolean }) {
  const navigate = useNavigate();
  const [cap, setCap] = useState("");
  const capValue = cap.trim() ? parseNumber(cap) : null;
  const order = useAction(() => api.post<FridgeChange>("/shopping/order", { maxTotal: capValue }));
  const wanted = quotes[0].found + quotes[0].missing.length;

  return (
    <section className="panel">
      <h2>What it will cost</h2>
      <ol className="quotes">
        {quotes.map((quote, index) => {
          const best = index === 0 && quote.found > 0 && !quote.belowMinimum;
          return (
            <li key={quote.merchantId} className={best ? "quote quote-best" : "quote"}>
              <span className="rows-main">
                <strong>{quote.merchant}</strong>
                <small>
                  {quote.found === 0 ? "Sells nothing from the list"
                    : quote.belowMinimum ? `Minimum order is ${money(quote.minOrder)}`
                    : `Delivery ${quote.fee === 0 ? "free" : money(quote.fee)}, within ${quote.deliveryHours} h`}
                </small>
                {quote.found > 0 && quote.missing.length > 0 && <small>Missing: {quote.missing.join(", ")}</small>}
              </span>
              <span className="quote-total">{quote.found > 0 ? money(quote.total) : ""}</span>
            </li>
          );
        })}
      </ol>
      {owner ? (
        <form className="stack" onSubmit={(event) => {
          event.preventDefault();
          order.mutate(undefined, { onSuccess: (result) => navigate(`/orders/${result.newOrderIds[0]}`) });
        }}>
          <Field label="Total budget for this shop (optional)"
            hint="If it doesn't cover everything, products that have run out go first."
            error={capValue !== null && !(capValue >= 1) ? "Enter an amount of at least €1." : undefined}>
            <NumberInput value={cap} onChange={setCap} suffix="€" />
          </Field>
          <button className="button" disabled={order.isPending || (capValue !== null && !(capValue >= 1))}>
            Prepare order for {count(wanted, "product", "products")}
          </button>
          <p className="field-hint">You'll see it first. Nothing is paid until you approve.</p>
        </form>
      ) : <p className="field-hint">The household owner places the order.</p>}
    </section>
  );
}

function AddToList({ owner, onClose }: { owner: boolean; onClose: () => void }) {
  const products = useProducts();
  const [product, setProduct] = useState<Product>();
  const [quantity, setQuantity] = useState("1");
  const [note, setNote] = useState("");
  const add = useAction(
    () => api.post("/shopping", { productId: product!.id, quantity: parseNumber(quantity), note: note || null }),
    { success: owner ? "Added to the list." : "Suggestion sent to the owner." },
  );
  const valid = parseNumber(quantity) > 0;

  function submit(event: FormEvent) {
    event.preventDefault();
    add.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title={product ? product.name : "What should be bought?"} onClose={onClose}>
      {!product ? (
        <Loaded query={products}>
          {(all) => <ProductPicker products={all.filter((item) => item.brands.length > 0)} onPick={setProduct} autoFocus />}
        </Loaded>
      ) : (
        <form className="stack" onSubmit={submit}>
          <Field label="Quantity" error={quantity && !valid ? "Enter a number, for example 1.5." : undefined}>
            <NumberInput value={quantity} onChange={setQuantity} suffix={product.unit} autoFocus />
          </Field>
          <Field label="Note (optional)"><input value={note} maxLength={200} onChange={(event) => setNote(event.target.value)} /></Field>
          <div className="actions"><button className="button" disabled={!valid || add.isPending}>{owner ? "Add" : "Suggest"}</button></div>
        </form>
      )}
    </Dialog>
  );
}
