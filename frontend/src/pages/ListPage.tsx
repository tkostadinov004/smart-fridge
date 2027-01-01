import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api/client";
import { useAction, useProducts, useShopping } from "../api/queries";
import type { FridgeChange, Product, ShoppingList } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded, NumberInput } from "../ui/Field";
import { amount, count, dateTime, money, orderCode, parseNumber } from "../ui/format";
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
  const accept = useAction((id: string) => api.post(`/shopping/${id}/accept`), { success: "Suggestion accepted." });
  const remove = useAction((id: string) => api.delete(`/shopping/${id}`), { success: "Removed from the list." });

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
                  {item.status === "ORDERED" && item.orderId ? <Link to={`/orders/${item.orderId}`}>Order #{orderCode(item.orderId)}</Link> : (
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
      {data.quotes.length > 0 && <Quotes quotes={data.quotes} recommendation={data.recommendation} owner={owner} />}
    </div>
  );
}

type Quote = ShoppingList["quotes"][number];
const canOrder = (quote: Quote) => quote.found > 0 && !quote.belowMinimum;

function Quotes({ quotes, recommendation, owner }: {
  quotes: Quote[]; recommendation: string | null; owner: boolean;
}) {
  const navigate = useNavigate();
  const [manual, setManual] = useState(false);
  const [pickedId, setPickedId] = useState<string | null>(null);
  const [openId, setOpenId] = useState<string | null>(null);
  const [cap, setCap] = useState("");
  const capValue = cap.trim() ? parseNumber(cap) : null;
  const best = quotes.find(canOrder);
  const picked = pickedId === null ? best : quotes.find((quote) => quote.merchantId === pickedId && canOrder(quote));
  const shop = manual ? picked : best;
  const opened = quotes.find((quote) => quote.merchantId === openId);
  const order = useAction(() => api.post<FridgeChange>("/shopping/order", {
    maxTotal: capValue, merchantId: manual ? picked!.merchantId : null,
  }));
  const wanted = quotes[0].found + quotes[0].missing.length;
  const badCap = capValue !== null && !(capValue >= 1);

  return (
    <section className="panel">
      <h2>Where to order from</h2>
      <form className="stack" onSubmit={(event) => {
        event.preventDefault();
        order.mutate(undefined, { onSuccess: (result) => navigate(`/orders/${result.newOrderIds[0]}`) });
      }}>
        <fieldset className="shop-modes">
          <legend className="sr-only">How the shop is chosen</legend>
          <label className="level">
            <input type="radio" name="shop-mode" checked={!manual} onChange={() => setManual(false)} />
            <span><strong>Choose for me</strong><small>The shop with the most products, then the lowest total.</small></span>
          </label>
          <label className="level">
            <input type="radio" name="shop-mode" checked={manual} onChange={() => setManual(true)} />
            <span><strong>I'll choose the shop</strong><small>Everything is ordered from the one shop you pick.</small></span>
          </label>
        </fieldset>

        {!best && <p className="notice">No shop can take this order yet. Add more products to reach a minimum order.</p>}
        {!manual && best && (
          <div className="shop-reason">
            <strong>Why {best.merchant}?</strong>
            <p>{recommendation}</p>
            {best.missing.length > 0 && <p>What it doesn't have goes into a separate order if another shop can deliver it.</p>}
            {capValue !== null && <p>With a budget the choice may change. The order will show which shop was picked and why.</p>}
          </div>
        )}

        <ul className="quotes">
          {quotes.map((quote) => (
            <li key={quote.merchantId}>
              <QuoteCard quote={quote} selected={quote === shop} selectable={manual}
                onSelect={() => setPickedId(quote.merchantId)} onOpen={() => setOpenId(quote.merchantId)} />
            </li>
          ))}
        </ul>
        {manual && picked && picked.missing.length > 0 && (
          <p className="field-hint">Not ordered from {picked.merchant}: {picked.missing.join(", ")}. You can order the rest separately.</p>
        )}

        <Field label="Total budget for this shop (optional)"
          hint="If it doesn't cover everything, products that have run out go first."
          error={badCap ? "Enter an amount of at least €1." : undefined}>
          <NumberInput value={cap} onChange={setCap} suffix="€" />
        </Field>
        <button className="button" disabled={!shop || order.isPending || badCap}>
          {manual && picked ? `Prepare order from ${picked.merchant}` : `Prepare order for ${count(wanted, "product", "products")}`}
        </button>
        <p className="field-hint">
          {owner ? "You'll see it first. Nothing is paid until you approve."
            : "The order includes suggestions and is sent to the owner. Nothing is paid until they approve."}
        </p>
      </form>
      {opened && (
        <QuoteDialog quote={opened} onClose={() => setOpenId(null)}
          onChoose={() => { setManual(true); setPickedId(opened.merchantId); setOpenId(null); }} />
      )}
    </section>
  );
}

function QuoteCard({ quote, selected, selectable, onSelect, onOpen }: {
  quote: Quote; selected: boolean; selectable: boolean; onSelect: () => void; onOpen: () => void;
}) {
  const usable = canOrder(quote);
  return (
    <div className={["quote", selected && "quote-best", !usable && "quote-off"].filter(Boolean).join(" ")}>
      {selectable && (
        <input type="radio" name="shop" aria-label={`Order from ${quote.merchant}`} checked={selected} disabled={!usable} onChange={onSelect} />
      )}
      <button type="button" className="quote-open" aria-haspopup="dialog" onClick={onOpen}>
        <span className="rows-main">
          <strong>{quote.merchant}</strong>
          <small>
            {quote.found === 0 ? "Has nothing from the list"
              : quote.belowMinimum ? belowMinimumText(quote)
              : `Delivery ${quote.fee === 0 ? "free" : money(quote.fee)}, within ${quote.deliveryHours} h`}
          </small>
          <span className="quote-products">
            {quote.available.map((line, index) => <span key={index}>{line.product} {money(line.cost)}</span>)}
            {quote.missing.map((product, index) => <span key={`missing-${index}`} className="quote-missing">{product}: not available</span>)}
          </span>
          <span className="quote-more">See prices</span>
        </span>
        <span className="quote-total">{quote.found > 0 ? money(quote.total) : ""}</span>
      </button>
    </div>
  );
}

const belowMinimumText = (quote: Quote) =>
  `Add ${money(quote.minOrder - quote.subtotal)} more in products to reach the ${money(quote.minOrder)} minimum. Delivery doesn't count.`;

function QuoteDialog({ quote, onChoose, onClose }: { quote: Quote; onChoose: () => void; onClose: () => void }) {
  return (
    <Dialog title={quote.merchant} onClose={onClose}>
      <ul className="rows">
        {quote.available.map((line, index) => (
          <li key={index}>
            <span className="rows-main"><strong>{line.product}</strong><small>{line.brand}</small></span>
            <span className="rows-total">{money(line.cost)}</span>
          </li>
        ))}
        {quote.missing.map((product, index) => (
          <li key={`missing-${index}`} className="quote-off">
            <span className="rows-main">{product}</span>
            <span>Not available</span>
          </li>
        ))}
      </ul>
      {quote.found > 0 && (
        <dl className="totals">
          <div><dt>Products</dt><dd>{money(quote.subtotal)}</dd></div>
          <div><dt>Delivery, within {quote.deliveryHours} h</dt><dd>{quote.fee === 0 ? "free" : money(quote.fee)}</dd></div>
          <div className="totals-main"><dt>Total with delivery</dt><dd>{money(quote.total)}</dd></div>
        </dl>
      )}
      <p className={quote.found > 0 && quote.belowMinimum ? "notice" : "field-hint"}>
        {quote.minOrder === 0 ? "This shop has no minimum order."
          : `Minimum order: ${money(quote.minOrder)} in products, without the delivery fee.`}
        {quote.found > 0 && quote.belowMinimum && ` You need ${money(quote.minOrder - quote.subtotal)} more.`}
      </p>
      {canOrder(quote) && (
        <div className="actions"><button type="button" className="button" onClick={onChoose}>Choose this shop</button></div>
      )}
    </Dialog>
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
