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
          <h1>Списък за пазаруване</h1>
          <p>Свършващите продукти влизат сами. Всичко друго добавяте вие.</p>
        </div>
        <button type="button" className="button" onClick={() => setAdding(true)}>{owner ? "Добави в списъка" : "Предложи продукт"}</button>
      </header>
      <Loaded query={list}>{(data) => <Content data={data} owner={owner} />}</Loaded>
      {adding && <AddToList owner={owner} onClose={() => setAdding(false)} />}
    </>
  );
}

function Content({ data, owner }: { data: ShoppingList; owner: boolean }) {
  const accept = useAction((id: number) => api.post(`/shopping/${id}/accept`), { success: "Предложението е прието." });
  const remove = useAction((id: number) => api.delete(`/shopping/${id}`), { success: "Махнато от списъка." });

  if (data.low.length === 0 && data.items.length === 0) {
    return <div className="panel"><p>Нищо не свършва и списъкът е празен.</p></div>;
  }
  return (
    <div className="columns">
      <div className="stack-wide">
        {data.low.length > 0 && (
          <section className="panel">
            <h2>На минимума</h2>
            <ul className="rows">
              {data.low.map((item) => (
                <li key={item.productId}>
                  <span className="rows-main">
                    <strong>{item.product}</strong>
                    <small>
                      {item.onOrder > 0 ? `Вече са поръчани ${amount(item.onOrder, item.unit)}`
                        : item.snoozedUntil ? `Автоматичната поръчка е отложена до ${dateTime(item.snoozedUntil)}`
                        : "Ще влезе в следващата поръчка"}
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
            <h2>Добавени на ръка</h2>
            <ul className="rows">
              {data.items.map((item) => (
                <li key={item.id}>
                  <span className="rows-main">
                    <strong>{item.product}</strong>
                    <small>{item.status === "PROPOSED" ? "Предложено от" : "Добавено от"} {item.addedBy}{item.note && `, ${item.note}`}</small>
                  </span>
                  <span>{amount(item.quantity, item.unit)}</span>
                  {item.status === "ORDERED" && item.orderId ? <Link to={`/orders/${item.orderId}`}>Поръчка №{item.orderId}</Link> : (
                    <span className="rows-actions">
                      {item.status === "PROPOSED" && owner && (
                        <button type="button" className="button button-small" onClick={() => accept.mutate(item.id)}>Приеми</button>
                      )}
                      {(owner || item.status === "PROPOSED") && (
                        <button type="button" className="link-button" onClick={() => remove.mutate(item.id)}>Махни</button>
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
      <h2>Колко ще струва</h2>
      <ol className="quotes">
        {quotes.map((quote, index) => {
          const best = index === 0 && quote.found > 0 && !quote.belowMinimum;
          return (
            <li key={quote.merchantId} className={best ? "quote quote-best" : "quote"}>
              <span className="rows-main">
                <strong>{quote.merchant}</strong>
                <small>
                  {quote.found === 0 ? "Не предлага нищо от списъка"
                    : quote.belowMinimum ? `Минималната поръчка е ${money(quote.minOrder)}`
                    : `Доставка ${quote.fee === 0 ? "безплатна" : money(quote.fee)}, до ${quote.deliveryHours} ч`}
                </small>
                {quote.found > 0 && quote.missing.length > 0 && <small>Без: {quote.missing.join(", ")}</small>}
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
          <Field label="Обща сума за пазара (по желание)"
            hint="Ако не стига за всичко, първо влизат свършилите продукти."
            error={capValue !== null && !(capValue >= 1) ? "Въведете сума от поне 1 €." : undefined}>
            <NumberInput value={cap} onChange={setCap} suffix="€" />
          </Field>
          <button className="button" disabled={order.isPending || (capValue !== null && !(capValue >= 1))}>
            Подготви поръчка за {count(wanted, "продукт", "продукта")}
          </button>
          <p className="field-hint">Първо ще я видите. Нищо не се плаща, докато не одобрите.</p>
        </form>
      ) : <p className="field-hint">Собственикът на домакинството прави поръчката.</p>}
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
    { success: owner ? "Добавено в списъка." : "Предложението е изпратено на собственика." },
  );
  const valid = parseNumber(quantity) > 0;

  function submit(event: FormEvent) {
    event.preventDefault();
    add.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title={product ? product.name : "Какво да се купи?"} onClose={onClose}>
      {!product ? (
        <Loaded query={products}>
          {(all) => <ProductPicker products={all.filter((item) => item.brands.length > 0)} onPick={setProduct} autoFocus />}
        </Loaded>
      ) : (
        <form className="stack" onSubmit={submit}>
          <Field label="Количество" error={quantity && !valid ? "Въведете число, например 1,5." : undefined}>
            <NumberInput value={quantity} onChange={setQuantity} suffix={product.unit} autoFocus />
          </Field>
          <Field label="Бележка (по желание)"><input value={note} maxLength={200} onChange={(event) => setNote(event.target.value)} /></Field>
          <div className="actions"><button className="button" disabled={!valid || add.isPending}>{owner ? "Добави" : "Предложи"}</button></div>
        </form>
      )}
    </Dialog>
  );
}
