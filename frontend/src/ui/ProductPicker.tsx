import { useId, useState } from "react";
import type { Product } from "../api/types";
import { CATEGORIES } from "./labels";

/** Търсене по име или баркод. Баркод четец, който „пише“ цифрите, избира продукта направо. */
export function ProductPicker({ products, onPick, autoFocus, onCreate }: {
  products: Product[];
  onPick: (product: Product) => void;
  autoFocus?: boolean;
  onCreate?: (name: string) => void;
}) {
  const [text, setText] = useState("");
  const listId = useId();
  const term = text.trim().toLocaleLowerCase("bg");
  const matches = products
    .filter((product) => !term || product.name.toLocaleLowerCase("bg").includes(term) || product.barcode === term)
    .slice(0, term ? 8 : 6);

  function change(value: string) {
    setText(value);
    const scanned = products.find((product) => product.barcode && product.barcode === value.trim());
    if (scanned) onPick(scanned);
  }

  return (
    <div className="picker">
      <label htmlFor={listId}>Име или баркод</label>
      <input
        id={listId}
        type="search"
        value={text}
        autoFocus={autoFocus}
        autoComplete="off"
        placeholder="Например: мляко"
        onChange={(event) => change(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === "Enter") {
            event.preventDefault();
            if (matches[0]) onPick(matches[0]);
          }
        }}
      />
      <ul>
        {matches.map((product) => (
          <li key={product.id}>
            <button type="button" onClick={() => onPick(product)}>
              <span>{product.name}</span>
              <small>{CATEGORIES[product.category]}</small>
            </button>
          </li>
        ))}
        {matches.length === 0 && (
          <li className="picker-empty">
            Няма „{text.trim()}“ в каталога.
            {onCreate && (
              <button type="button" className="button button-quiet" onClick={() => onCreate(text.trim())}>
                Добави нов продукт
              </button>
            )}
          </li>
        )}
      </ul>
    </div>
  );
}
