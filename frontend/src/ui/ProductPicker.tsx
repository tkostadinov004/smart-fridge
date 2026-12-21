import { useId, useState } from "react";
import type { Product } from "../api/types";
import { CATEGORIES } from "./labels";

export function ProductPicker({ products, onPick, autoFocus, onCreate }: {
  products: Product[];
  onPick: (product: Product) => void;
  autoFocus?: boolean;
  onCreate?: (name: string) => void;
}) {
  const [text, setText] = useState("");
  const listId = useId();
  const term = text.trim().toLocaleLowerCase();
  const matches = products
    .filter((product) => !term || product.name.toLocaleLowerCase().includes(term) || product.barcode === term)
    .slice(0, term ? 8 : 6);

  function change(value: string) {
    setText(value);
    const scanned = products.find((product) => product.barcode && product.barcode === value.trim());
    if (scanned) onPick(scanned);
  }

  return (
    <div className="picker">
      <label htmlFor={listId}>Name or barcode</label>
      <input
        id={listId}
        type="search"
        value={text}
        autoFocus={autoFocus}
        autoComplete="off"
        placeholder="For example: milk"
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
            No “{text.trim()}” in the catalog.
            {onCreate && (
              <button type="button" className="button button-quiet" onClick={() => onCreate(text.trim())}>
                Add new product
              </button>
            )}
          </li>
        )}
      </ul>
    </div>
  );
}
