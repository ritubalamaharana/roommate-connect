import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Plus, Home, LayoutGrid, CalendarDays, Check, MoreHorizontal } from "lucide-react";
import { api } from "../api/client";
import { money, nice, useLoad } from "../api/useLoad";
import fallback from "../assets/images/home1.jpg";
import "./Staff.css";

const empty = { title: "", city: "", locality: "", monthlyRent: "", beds: "1" };

export default function OwnerDashboard() {
  const tab = useSearchParams()[0].get("tab") || "overview";
  const listings = useLoad("/properties/my-listings");
  const visits = useLoad("/visits/my-requests?role=OWNER");
  const blocks = useLoad("/blocks");
  const [modal, setModal] = useState(false);
  const [menuId, setMenuId] = useState(null);
  const [form, setForm] = useState(empty);
  const [photo, setPhoto] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const homes = listings.data ?? [];
  const requests = visits.data ?? [];
  const bedsOf = (l) => l.rooms.reduce((n, r) => n + r.availableBeds, 0);
  const pending = requests.filter((v) => v.status === "PENDING").length;

  const stats = [
    { label: "Total listings", value: homes.length, note: `${homes.filter((l) => l.availabilityStatus === "AVAILABLE").length} currently live`, icon: Home },
    { label: "Available beds", value: homes.reduce((n, l) => n + bedsOf(l), 0), note: `Across ${homes.length} properties`, icon: LayoutGrid },
    { label: "Visit requests", value: requests.length, note: `${pending} need a response`, icon: CalendarDays },
    { label: "Verified listings", value: homes.filter((l) => l.verificationStatus === "VERIFIED").length, note: "Approved by admin", icon: Check },
  ];

  const blockedIds = new Set((blocks.data ?? []).map((u) => u.id));

  const toggleBlock = ({ id, fullName }) => {
    if (blockedIds.has(id)) return blocks.act(`/blocks/${id}`, "DELETE");
    if (window.confirm(`Block ${fullName}? They will not see your listings, message you or request visits.`))
      blocks.act(`/blocks/${id}`, "POST");
  };

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const add = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      const rent = Number(form.monthlyRent);
      const beds = Number(form.beds);
      const created = await api("/properties", {
        method: "POST",
        body: {
          title: form.title,
          city: form.city,
          locality: form.locality,
          monthlyRent: rent,
          propertyType: "FLAT",
          rooms: [{ roomType: "PRIVATE", totalBeds: beds, availableBeds: beds, monthlyRentPerBed: rent }],
        },
      });
      let photoError = "";
      if (photo) {
        const data = new FormData();
        data.append("file", photo);
        await api(`/properties/${created.id}/images`, { method: "POST", body: data })
          .catch((err) => { photoError = `Listing saved, but photo failed: ${err.message}`; });
      }
      setForm(empty);
      setPhoto(null);
      setModal(false);
      await listings.reload();
      if (photoError) listings.setError(photoError);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const field = (name, label, type = "text") => (
    <div className="st-field">
      <label htmlFor={name}>{label}</label>
      <input id={name} name={name} type={type} min={type === "number" ? 1 : undefined}
        value={form[name]} onChange={change} required />
    </div>
  );

  return (
    <div className="st">
      <div className="st-top">
        <div>
          <span className="st-eyebrow">Provider workspace</span>
          <h1>{tab === "listings" ? "My listings" : tab === "visits" ? "Visit requests" : "Property owner dashboard"}</h1>
          <p className="st-sub">Manage listings and scheduled visits.</p>
        </div>
        <button type="button" className="st-add" onClick={() => setModal(true)}>
          <Plus size={19} /> Add new property
        </button>
      </div>

      {(listings.error || visits.error || blocks.error) && (
        <div className="st-error">{listings.error || visits.error || blocks.error}</div>
      )}

      {tab === "overview" && <div className="st-stats">
        {stats.map(({ label, value, note, icon: Icon }) => (
          <div className="st-stat" key={label}>
            <span className="st-stat__icon"><Icon size={22} strokeWidth={1.8} /></span>
            <div>
              <small>{label}</small>
              <strong>{value}</strong>
              <em>{note}</em>
            </div>
          </div>
        ))}
      </div>}

      <div className="st-grid" style={tab === "overview" ? undefined : { gridTemplateColumns: "1fr" }}>
        {tab !== "visits" && <section className="st-panel">
          <div className="st-panel__head">
            <div>
              <h3>Your listings</h3>
              <p>Update availability and listing details</p>
            </div>
          </div>

          {homes.length === 0 && <p className="st-sub">No listings yet. Click “Add new property”.</p>}

          {homes.map((l) => {
            const live = l.availabilityStatus === "AVAILABLE";
            return (
              <div className="st-list-row" key={l.id}>
                <div className="st-prop">
                  <img src={l.images[0]?.imageUrl || fallback} alt={l.title} />
                  <div>
                    <strong>{l.title}</strong>
                    <small>{l.locality}, {l.city}</small>
                  </div>
                </div>
                <span className="st-price">{money(l.monthlyRent)}</span>
                <span className={"st-status " + (live ? "Live" : "Draft")}>{live ? "Live" : nice(l.availabilityStatus)}</span>
                <span className="st-rooms">{bedsOf(l)} beds open</span>
                <button type="button" className="st-dots" aria-label="More options"
                  onClick={() => setMenuId(menuId === l.id ? null : l.id)}>
                  <MoreHorizontal size={22} />
                </button>

                {menuId === l.id && (
                  <div className="st-menu">
                    <button type="button" onClick={() => {
                      setMenuId(null);
                      listings.act(`/properties/${l.id}/availability`, "PATCH", { availabilityStatus: live ? "PAUSED" : "AVAILABLE" });
                    }}>
                      {live ? "Pause listing" : "Publish (Live)"}
                    </button>
                    <button type="button" className="danger" onClick={() => {
                      setMenuId(null);
                      listings.act(`/properties/${l.id}`, "DELETE");
                    }}>Delete listing</button>
                  </div>
                )}
              </div>
            );
          })}
        </section>}

        {tab !== "listings" && <section className="st-panel">
          <div className="st-panel__head">
            <h3>Visit requests</h3>
          </div>
          {requests.length === 0 && <p className="st-sub">No visit requests yet.</p>}
          {requests.map((v) => (
            <div className="st-activity" key={v.id}>
              <span><CalendarDays size={19} strokeWidth={1.8} /></span>
              <div>
                <strong>{v.requester.fullName}: {v.property.title}</strong>
                <small>{new Date(v.proposedDateTime).toLocaleString("en-IN")} · {nice(v.status)}</small>
                <div className="st-actions">
                  {v.status === "PENDING" && (
                    <>
                      {!blockedIds.has(v.requester.id) && (
                        <button type="button" className="st-approve" onClick={() => visits.act(`/visits/${v.id}/accept`, "PATCH")}>Accept</button>
                      )}
                      <button type="button" className="st-reject" onClick={() => visits.act(`/visits/${v.id}/reject`, "PATCH")}>Reject</button>
                    </>
                  )}
                  <button type="button" className="st-reject" onClick={() => toggleBlock(v.requester)}>
                    {blockedIds.has(v.requester.id) ? "Unblock" : "Block"}
                  </button>
                </div>
              </div>
            </div>
          ))}
        </section>}
      </div>

      {modal && (
        <div className="st-overlay" onClick={() => setModal(false)}>
          <form className="st-modal" onClick={(e) => e.stopPropagation()} onSubmit={add}>
            <h3>Add new property</h3>
            {error && <div className="st-error">{error}</div>}
            {field("title", "Property name")}
            <div className="st-two">
              {field("city", "City")}
              {field("locality", "Locality")}
            </div>
            <div className="st-two">
              {field("monthlyRent", "Monthly rent (₹)", "number")}
              {field("beds", "Beds open", "number")}
            </div>
            <div className="st-field">
              <label htmlFor="photo">Photo (under 5 MB)</label>
              <input id="photo" type="file" accept="image/jpeg,image/png,image/webp"
                onChange={(e) => setPhoto(e.target.files[0])} />
            </div>
            <div className="st-modal__btns">
              <button type="button" className="st-cancel" onClick={() => setModal(false)}>Cancel</button>
              <button type="submit" className="st-save" disabled={busy}>{busy ? "Saving..." : "Add property"}</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}