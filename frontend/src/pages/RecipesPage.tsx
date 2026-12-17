import { useState, type FormEvent } from "react";
import { api } from "../api/client";
import { useAction, usePlans, useProducts, useRecipes, useStock } from "../api/queries";
import type { FridgeChange, Plan, Recipe } from "../api/types";
import { Dialog } from "../ui/Dialog";
import { Field, Loaded, NumberInput } from "../ui/Field";
import { amount, day, daysUntil, parseNumber, toInput, today } from "../ui/format";

type Open = { kind: "edit"; recipe: Recipe | null } | { kind: "plan"; recipe: Recipe | null } | null;

export function RecipesPage({ owner }: { owner: boolean }) {
  const recipes = useRecipes();
  const plans = usePlans().data ?? [];
  const [open, setOpen] = useState<Open>(null);

  return (
    <>
      <header className="page-header">
        <div>
          <h1>Рецепти</h1>
          <p>Сгответе и съставките се вадят от хладилника наведнъж.</p>
        </div>
        <div className="actions">
          <button type="button" className="button" onClick={() => setOpen({ kind: "edit", recipe: null })}>Нова рецепта</button>
          <button type="button" className="button button-quiet" onClick={() => setOpen({ kind: "plan", recipe: null })}>Планирай продукт</button>
        </div>
      </header>

      {plans.length > 0 && (
        <section className="panel plans">
          <h2>Планирано</h2>
          <ul className="rows">{plans.map((plan) => <PlanRow key={plan.id} plan={plan} />)}</ul>
        </section>
      )}

      <Loaded query={recipes}>
        {(all) => all.length === 0 ? (
          <div className="panel"><p>Още няма рецепти. Добавете първата, за да вадите продуктите с едно натискане.</p></div>
        ) : (
          <div className="recipes">
            {all.map((recipe) => (
              <RecipeCard key={recipe.id} recipe={recipe} owner={owner}
                onEdit={() => setOpen({ kind: "edit", recipe })} onPlan={() => setOpen({ kind: "plan", recipe })} />
            ))}
          </div>
        )}
      </Loaded>

      {open?.kind === "edit" && <RecipeDialog recipe={open.recipe} onClose={() => setOpen(null)} />}
      {open?.kind === "plan" && <PlanDialog recipe={open.recipe} onClose={() => setOpen(null)} />}
    </>
  );
}

function PlanRow({ plan }: { plan: Plan }) {
  const done = useAction(() => api.post<FridgeChange>(`/plans/${plan.id}/done`), { success: `„${plan.title}“ е отбелязано като готово.` });
  const cancel = useAction(() => api.delete(`/plans/${plan.id}`), { success: "Планът е махнат." });
  const days = daysUntil(plan.plannedFor);
  return (
    <li>
      <span className="rows-main">
        <strong>{plan.title}{plan.quantity !== null && `, ${amount(plan.quantity, plan.unit ?? "")}`}</strong>
        <small>{days === 0 ? "Днес" : days === 1 ? "Утре" : day(plan.plannedFor)}, планирано от {plan.createdBy}</small>
      </span>
      <span className="rows-actions">
        <button type="button" className="button button-small" disabled={done.isPending} onClick={() => done.mutate()}>Готово</button>
        <button type="button" className="link-button" onClick={() => cancel.mutate()}>Махни</button>
      </span>
    </li>
  );
}

function RecipeCard({ recipe, owner, onEdit, onPlan }: { recipe: Recipe; owner: boolean; onEdit: () => void; onPlan: () => void }) {
  const cook = useAction(() => api.post<FridgeChange>(`/recipes/${recipe.id}/cook`), { success: `Съставките за „${recipe.name}“ са извадени.` });
  const missing = useAction(() => api.post(`/recipes/${recipe.id}/missing`), {
    success: owner ? "Липсващото е в списъка за пазаруване." : "Липсващото е предложено на собственика.",
  });
  return (
    <article className="panel recipe">
      <h2>{recipe.name}</h2>
      <ul className="ingredients">
        {recipe.ingredients.map((item) => {
          const enough = item.available >= item.quantity;
          return (
            <li key={item.productId} className={enough ? "" : "lacking"}>
              <span>{item.product}</span>
              <span>{amount(item.quantity, item.unit)}{!enough && `, има ${amount(item.available, item.unit)}`}</span>
            </li>
          );
        })}
      </ul>
      {recipe.instructions && <p className="instructions">{recipe.instructions}</p>}
      <div className="actions">
        {recipe.ready
          ? <button type="button" className="button" disabled={cook.isPending} onClick={() => cook.mutate()}>Сготви сега</button>
          : <button type="button" className="button" disabled={missing.isPending} onClick={() => missing.mutate()}>Добави липсващото в списъка</button>}
        <button type="button" className="button button-quiet" onClick={onPlan}>Планирай</button>
        <button type="button" className="link-button" onClick={onEdit}>Промени</button>
      </div>
    </article>
  );
}

function RecipeDialog({ recipe, onClose }: { recipe: Recipe | null; onClose: () => void }) {
  const products = useProducts().data ?? [];
  const [name, setName] = useState(recipe?.name ?? "");
  const [instructions, setInstructions] = useState(recipe?.instructions ?? "");
  const [rows, setRows] = useState(() =>
    recipe?.ingredients.map((item) => ({ key: item.productId, productId: String(item.productId), quantity: toInput(item.quantity) }))
      ?? [{ key: 0, productId: "", quantity: "" }]);
  const save = useAction(() => {
    const body = {
      name,
      instructions: instructions || null,
      ingredients: rows.map((row) => ({ productId: Number(row.productId), quantity: parseNumber(row.quantity) })),
    };
    return recipe ? api.put(`/recipes/${recipe.id}`, body) : api.post("/recipes", body);
  }, { success: "Рецептата е запазена." });
  const remove = useAction(() => api.delete(`/recipes/${recipe!.id}`), { success: "Рецептата е изтрита." });
  const [confirmDelete, setConfirmDelete] = useState(false);
  const valid = name.trim() && rows.length > 0 && rows.every((row) => row.productId && parseNumber(row.quantity) > 0);
  const change = (index: number, patch: Partial<(typeof rows)[number]>) =>
    setRows(rows.map((row, i) => (i === index ? { ...row, ...patch } : row)));

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title={recipe ? "Промяна на рецепта" : "Нова рецепта"} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Field label="Име"><input value={name} maxLength={120} required autoFocus={!recipe} onChange={(event) => setName(event.target.value)} /></Field>
        <fieldset className="ingredient-rows">
          <legend>Съставки</legend>
          {rows.map((row, index) => (
            <div key={row.key}>
              <select aria-label={`Продукт ${index + 1}`} value={row.productId} onChange={(event) => change(index, { productId: event.target.value })}>
                <option value="">Изберете продукт</option>
                {products.map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}
              </select>
              <NumberInput aria-label={`Количество ${index + 1}`} value={row.quantity} onChange={(quantity) => change(index, { quantity })}
                suffix={products.find((product) => String(product.id) === row.productId)?.unit} />
              <button type="button" className="link-button" disabled={rows.length === 1} onClick={() => setRows(rows.filter((_, i) => i !== index))}>Махни</button>
            </div>
          ))}
          <button type="button" className="link-button"
            onClick={() => setRows([...rows, { key: Math.max(...rows.map((row) => row.key)) + 1, productId: "", quantity: "" }])}>
            Добави съставка
          </button>
        </fieldset>
        <Field label="Приготвяне (по желание)">
          <textarea rows={4} maxLength={4000} value={instructions} onChange={(event) => setInstructions(event.target.value)} />
        </Field>
        <div className="actions">
          <button className="button" disabled={!valid || save.isPending}>Запази рецептата</button>
          {recipe && (confirmDelete
            ? <button type="button" className="button button-stop" onClick={() => remove.mutate(undefined, { onSuccess: onClose })}>Да, изтрий я</button>
            : <button type="button" className="button button-quiet" onClick={() => setConfirmDelete(true)}>Изтрий</button>)}
        </div>
      </form>
    </Dialog>
  );
}

function PlanDialog({ recipe, onClose }: { recipe: Recipe | null; onClose: () => void }) {
  const stock = (useStock().data ?? []).filter((item) => item.quantity > 0);
  const [productId, setProductId] = useState("");
  const [quantity, setQuantity] = useState("1");
  const [plannedFor, setPlannedFor] = useState(today());
  const unit = stock.find((item) => String(item.productId) === productId)?.unit;
  const plan = useAction(
    () => api.post("/plans", recipe
      ? { recipeId: recipe.id, plannedFor }
      : { productId: Number(productId), quantity: parseNumber(quantity), plannedFor }),
    { success: "Планирано. В деня ще получите напомняне." },
  );
  const valid = plannedFor && (recipe || (productId && parseNumber(quantity) > 0));

  return (
    <Dialog title={recipe ? `Планирай „${recipe.name}“` : "Планирай консумация"} onClose={onClose}>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); plan.mutate(undefined, { onSuccess: onClose }); }}>
        {!recipe && (
          <div className="row">
            <Field label="Продукт">
              <select value={productId} onChange={(event) => setProductId(event.target.value)}>
                <option value="">Изберете</option>
                {stock.map((item) => <option key={item.productId} value={item.productId}>{item.name}</option>)}
              </select>
            </Field>
            <Field label="Количество"><NumberInput value={quantity} onChange={setQuantity} suffix={unit} /></Field>
          </div>
        )}
        <Field label="За коя дата"><input type="date" min={today()} value={plannedFor} onChange={(event) => setPlannedFor(event.target.value)} /></Field>
        <div className="actions"><button className="button" disabled={!valid || plan.isPending}>Планирай</button></div>
      </form>
    </Dialog>
  );
}
