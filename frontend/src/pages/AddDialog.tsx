import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, useProducts } from "../api/queries";
import type { Category, Product } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded, NumberInput } from "../ui/Field";
import { parseNumber } from "../ui/format";
import { CATEGORIES } from "../ui/labels";
import { ProductPicker } from "../ui/ProductPicker";

export function AddDialog({ onClose }: { onClose: () => void }) {
  const products = useProducts();
  const [product, setProduct] = useState<Product>();
  const [newName, setNewName] = useState<string>();

  return (
    <Dialog title={product ? product.name : newName !== undefined ? "New product" : "What are you adding?"} onClose={onClose}>
      {product ? (
        <QuantityForm product={product} onClose={onClose} />
      ) : newName !== undefined ? (
        <NewProductForm name={newName} onCreated={setProduct} onBack={() => setNewName(undefined)} />
      ) : (
        <Loaded query={products}>
          {(all) => <ProductPicker products={all} onPick={setProduct} onCreate={setNewName} autoFocus />}
        </Loaded>
      )}
    </Dialog>
  );
}

function QuantityForm({ product, onClose }: { product: Product; onClose: () => void }) {
  const [quantity, setQuantity] = useState("1");
  const [brand, setBrand] = useState("");
  const [expiresOn, setExpiresOn] = useState("");
  const add = useAction(
    () => api.post("/fridge/add", {
      productId: product.id, quantity: parseNumber(quantity), brand: brand || null, expiresOn: expiresOn || null,
    }),
    { success: `“${product.name}” is in the fridge.` },
  );
  const valid = parseNumber(quantity) > 0;

  function submit(event: FormEvent) {
    event.preventDefault();
    add.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <form onSubmit={submit} className="stack">
      <Field label="Quantity" error={quantity && !valid ? "Enter a number, for example 1.5." : undefined}>
        <NumberInput value={quantity} onChange={setQuantity} suffix={product.unit} autoFocus />
      </Field>
      <Field label="Brand (optional)">
        <input value={brand} onChange={(event) => setBrand(event.target.value)} maxLength={80} />
      </Field>
      <Field label="Expiry date (optional)"
        hint={`If left empty, the usual shelf life applies: ${product.shelfLifeDays} days.`}>
        <input type="date" value={expiresOn} onChange={(event) => setExpiresOn(event.target.value)} />
      </Field>
      <div className="actions">
        <button className="button" disabled={!valid || add.isPending}>Put in the fridge</button>
      </div>
    </form>
  );
}

function NewProductForm({ name: initialName, onCreated, onBack }: {
  name: string;
  onCreated: (product: Product) => void;
  onBack: () => void;
}) {
  const [name, setName] = useState(initialName);
  const [category, setCategory] = useState<Category>("OTHER");
  const [unit, setUnit] = useState("pcs");
  const [shelfLife, setShelfLife] = useState("7");
  const create = useAction(() =>
    api.post<Product>("/products", { name, category, unit, shelfLifeDays: parseNumber(shelfLife), barcode: null }));

  function submit(event: FormEvent) {
    event.preventDefault();
    create.mutate(undefined, { onSuccess: onCreated });
  }

  return (
    <form onSubmit={submit} className="stack">
      <p className="field-hint">Visible only in your household. Merchants don't sell it, so it is never ordered automatically.</p>
      <Field label="Name"><input value={name} required maxLength={120} onChange={(event) => setName(event.target.value)} /></Field>
      <div className="row">
        <Field label="Category">
          <select value={category} onChange={(event) => setCategory(event.target.value as Category)}>
            {Object.entries(CATEGORIES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </Field>
        <Field label="Unit">
          <select value={unit} onChange={(event) => setUnit(event.target.value)}>
            <option value="pcs">piece</option>
            <option value="l">litre</option>
            <option value="kg">kilogram</option>
          </select>
        </Field>
      </div>
      <Field label="Usual shelf life"><NumberInput value={shelfLife} onChange={setShelfLife} suffix="days" /></Field>
      <div className="actions">
        <button className="button" disabled={!name.trim() || !Number.isInteger(parseNumber(shelfLife)) || parseNumber(shelfLife) < 1 || create.isPending}>
          Continue
        </button>
        <button type="button" className="button button-quiet" onClick={onBack}>Back</button>
      </div>
    </form>
  );
}
