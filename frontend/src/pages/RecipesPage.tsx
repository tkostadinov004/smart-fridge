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
          <h1>Recipes</h1>
          <p>Cook, and the ingredients are taken out of the fridge all at once.</p>
        </div>
        <div className="actions">
          <button type="button" className="button" onClick={() => setOpen({ kind: "edit", recipe: null })}>New recipe</button>
          <button type="button" className="button button-quiet" onClick={() => setOpen({ kind: "plan", recipe: null })}>Plan a product</button>
        </div>
      </header>

      {plans.length > 0 && (
        <section className="panel plans">
          <h2>Planned</h2>
          <ul className="rows">{plans.map((plan) => <PlanRow key={plan.id} plan={plan} />)}</ul>
        </section>
      )}

      <Loaded query={recipes}>
        {(all) => all.length === 0 ? (
          <div className="panel"><p>No recipes yet. Add the first one to take out its products with a single click.</p></div>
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
  const done = useAction(() => api.post<FridgeChange>(`/plans/${plan.id}/done`), { success: `“${plan.title}” marked as done.` });
  const cancel = useAction(() => api.delete(`/plans/${plan.id}`), { success: "Plan removed." });
  const days = daysUntil(plan.plannedFor);
  return (
    <li>
      <span className="rows-main">
        <strong>{plan.title}{plan.quantity !== null && `, ${amount(plan.quantity, plan.unit ?? "")}`}</strong>
        <small>{days === 0 ? "Today" : days === 1 ? "Tomorrow" : day(plan.plannedFor)}, planned by {plan.createdBy}</small>
      </span>
      <span className="rows-actions">
        <button type="button" className="button button-small" disabled={done.isPending} onClick={() => done.mutate()}>Done</button>
        <button type="button" className="link-button" onClick={() => cancel.mutate()}>Remove</button>
      </span>
    </li>
  );
}

function RecipeCard({ recipe, owner, onEdit, onPlan }: { recipe: Recipe; owner: boolean; onEdit: () => void; onPlan: () => void }) {
  const cook = useAction(() => api.post<FridgeChange>(`/recipes/${recipe.id}/cook`), { success: `Ingredients for “${recipe.name}” taken out.` });
  const missing = useAction(() => api.post(`/recipes/${recipe.id}/missing`), {
    success: owner ? "Missing items added to the shopping list." : "Missing items suggested to the owner.",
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
              <span>{amount(item.quantity, item.unit)}{!enough && `, have ${amount(item.available, item.unit)}`}</span>
            </li>
          );
        })}
      </ul>
      {recipe.instructions && <p className="instructions">{recipe.instructions}</p>}
      <div className="actions">
        {recipe.ready
          ? <button type="button" className="button" disabled={cook.isPending} onClick={() => cook.mutate()}>Cook now</button>
          : <button type="button" className="button" disabled={missing.isPending} onClick={() => missing.mutate()}>Add missing to list</button>}
        <button type="button" className="button button-quiet" onClick={onPlan}>Plan</button>
        <button type="button" className="link-button" onClick={onEdit}>Edit</button>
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
  }, { success: "Recipe saved." });
  const remove = useAction(() => api.delete(`/recipes/${recipe!.id}`), { success: "Recipe deleted." });
  const [confirmDelete, setConfirmDelete] = useState(false);
  const valid = name.trim() && rows.length > 0 && rows.every((row) => row.productId && parseNumber(row.quantity) > 0);
  const change = (index: number, patch: Partial<(typeof rows)[number]>) =>
    setRows(rows.map((row, i) => (i === index ? { ...row, ...patch } : row)));

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate(undefined, { onSuccess: onClose });
  }

  return (
    <Dialog title={recipe ? "Edit recipe" : "New recipe"} onClose={onClose}>
      <form className="stack" onSubmit={submit}>
        <Field label="Name"><input value={name} maxLength={120} required autoFocus={!recipe} onChange={(event) => setName(event.target.value)} /></Field>
        <fieldset className="ingredient-rows">
          <legend>Ingredients</legend>
          {rows.map((row, index) => (
            <div key={row.key}>
              <select aria-label={`Product ${index + 1}`} value={row.productId} onChange={(event) => change(index, { productId: event.target.value })}>
                <option value="">Choose a product</option>
                {products.map((product) => <option key={product.id} value={product.id}>{product.name}</option>)}
              </select>
              <NumberInput aria-label={`Quantity ${index + 1}`} value={row.quantity} onChange={(quantity) => change(index, { quantity })}
                suffix={products.find((product) => String(product.id) === row.productId)?.unit} />
              <button type="button" className="link-button" disabled={rows.length === 1} onClick={() => setRows(rows.filter((_, i) => i !== index))}>Remove</button>
            </div>
          ))}
          <button type="button" className="link-button"
            onClick={() => setRows([...rows, { key: Math.max(...rows.map((row) => row.key)) + 1, productId: "", quantity: "" }])}>
            Add ingredient
          </button>
        </fieldset>
        <Field label="Instructions (optional)">
          <textarea rows={4} maxLength={4000} value={instructions} onChange={(event) => setInstructions(event.target.value)} />
        </Field>
        <div className="actions">
          <button className="button" disabled={!valid || save.isPending}>Save recipe</button>
          {recipe && (confirmDelete
            ? <button type="button" className="button button-stop" onClick={() => remove.mutate(undefined, { onSuccess: onClose })}>Yes, delete it</button>
            : <button type="button" className="button button-quiet" onClick={() => setConfirmDelete(true)}>Delete</button>)}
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
    { success: "Planned. You will get a reminder on the day." },
  );
  const valid = plannedFor && (recipe || (productId && parseNumber(quantity) > 0));

  return (
    <Dialog title={recipe ? `Plan “${recipe.name}”` : "Plan consumption"} onClose={onClose}>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); plan.mutate(undefined, { onSuccess: onClose }); }}>
        {!recipe && (
          <div className="row">
            <Field label="Product">
              <select value={productId} onChange={(event) => setProductId(event.target.value)}>
                <option value="">Choose</option>
                {stock.map((item) => <option key={item.productId} value={item.productId}>{item.name}</option>)}
              </select>
            </Field>
            <Field label="Quantity"><NumberInput value={quantity} onChange={setQuantity} suffix={unit} /></Field>
          </div>
        )}
        <Field label="For which date"><input type="date" min={today()} value={plannedFor} onChange={(event) => setPlannedFor(event.target.value)} /></Field>
        <div className="actions"><button className="button" disabled={!valid || plan.isPending}>Plan</button></div>
      </form>
    </Dialog>
  );
}
