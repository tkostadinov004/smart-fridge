import { useState } from "react";
import { api } from "../api/client";
import { useAction, useHousehold } from "../api/queries";
import type { Household } from "../api/types";
import { PasswordDialog } from "../ui/Dialog";
import { Field, Loaded } from "../ui/Field";

export function HouseholdPage({ owner }: { owner: boolean }) {
  const household = useHousehold();
  return (
    <>
      <header className="page-header"><div><h1>Household</h1></div></header>
      <Loaded query={household}>
        {(data) => (
          <div className="columns">
            <section className="panel">
              <h2>People</h2>
              <ul className="rows">
                {data.members.map((member) => (
                  <li key={member.id}>
                    <span className="rows-main"><strong>{member.name}</strong><small>{member.email}</small></span>
                    <span>{member.role === "OWNER" ? "Owner" : "Member"}</span>
                  </li>
                ))}
              </ul>
              {data.inviteCode && (
                <div className="invite">
                  <p>With this code another person joins as a member: they can see the stock and suggest products, but cannot pay.</p>
                  <output>{data.inviteCode}</output>
                </div>
              )}
            </section>
            {owner ? <AddressForm household={data} /> : (
              <section className="panel"><h2>Delivery address</h2><p>{data.address}</p></section>
            )}
          </div>
        )}
      </Loaded>
    </>
  );
}

function AddressForm({ household }: { household: Household }) {
  const [name, setName] = useState(household.name);
  const [address, setAddress] = useState(household.address);
  const [confirming, setConfirming] = useState(false);
  const save = useAction((password: string) => api.put("/household", { name, address, password }), {
    success: "Changes saved.", quiet: true,
  });
  const changed = name !== household.name || address !== household.address;
  return (
    <section className="panel">
      <h2>Name and address</h2>
      <form className="stack" onSubmit={(event) => { event.preventDefault(); setConfirming(true); }}>
        <Field label="Household name"><input value={name} required maxLength={120} onChange={(event) => setName(event.target.value)} /></Field>
        <Field label="Delivery address"><input value={address} required maxLength={300} onChange={(event) => setAddress(event.target.value)} /></Field>
        <div className="actions"><button className="button" disabled={!changed || !name.trim() || !address.trim()}>Save</button></div>
      </form>
      {confirming && (
        <PasswordDialog title="Change address" text="Changing the address requires your password." action="Save"
          onConfirm={(password) => save.mutateAsync(password)} onClose={() => setConfirming(false)} />
      )}
    </section>
  );
}
