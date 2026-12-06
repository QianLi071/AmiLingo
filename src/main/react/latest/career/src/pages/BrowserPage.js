import { useCallback, useEffect, useRef, useState } from "react";
import { careerApi } from "../api";
import { go } from "../router";
import {
  careerNavigation, guessJobFromTitle, hostOf, isFavorite, loadFavorites, loadRecent, recordRecent,
  removeFavorite, resolveInput, searchEngines, toggleFavorite, clearRecent
} from "../browserStore";

let nextTabId = 1;
const newTab = (url = "") => ({ id: nextTabId++, url, input: url, title: "", history: url ? [url] : [], index: url ? 0 : -1, check: null, reloadKey: 0 });

export default function BrowserPage({ query }) {
  const [tabs, setTabs] = useState(() => [newTab()]);
  const [activeId, setActiveId] = useState(() => tabs[0].id);
  // Bing by default: Baidu search result pages refuse to be embedded, Bing results can be shown in the page.
  const [engine, setEngine] = useState("bing");
  const [favorites, setFavorites] = useState(loadFavorites);
  const [recent, setRecent] = useState(loadRecent);
  const [capture, setCapture] = useState(null);
  const [toast, setToast] = useState("");
  const addressRef = useRef(null);
  const active = tabs.find(tab => tab.id === activeId) || tabs[0];
  const linkedJobId = query.get("job") || "";
  const linkedCompany = query.get("company") || "";

  const patchTab = useCallback((id, changes) => {
    setTabs(list => list.map(tab => tab.id === id ? { ...tab, ...(typeof changes === "function" ? changes(tab) : changes) } : tab));
  }, []);

  const inspect = useCallback((id, url) => {
    patchTab(id, { check: { status: "checking" } });
    careerApi.inspectPage(url)
      .then(result => {
        const title = result.title || hostOf(url);
        patchTab(id, tab => tab.url === url ? { check: { status: "done", ...result }, title } : {});
        setRecent(recordRecent(url, title));
      })
      .catch(() => {
        // If the backend is unavailable, still try to embed and warn that the page may stay blank.
        patchTab(id, tab => tab.url === url ? { check: { status: "unknown" }, title: hostOf(url) } : {});
        setRecent(recordRecent(url, hostOf(url)));
      });
  }, [patchTab]);

  const navigate = useCallback((id, url, { push = true } = {}) => {
    if (!url) return;
    patchTab(id, tab => {
      const history = push ? [...tab.history.slice(0, tab.index + 1), url] : tab.history;
      return { url, input: url, title: "", history, index: push ? history.length - 1 : tab.index, check: null };
    });
    setCapture(null);
    inspect(id, url);
  }, [inspect, patchTab]);

  // Other pages can open a URL here: #/browser?url=https://...
  const initialUrl = query.get("url");
  useEffect(() => {
    if (initialUrl) navigate(activeId, resolveInput(initialUrl));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [initialUrl]);

  useEffect(() => {
    const onKey = event => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "l") {
        event.preventDefault();
        addressRef.current?.focus();
        addressRef.current?.select();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  const flash = message => { setToast(message); setTimeout(() => setToast(""), 2200); };
  const submitAddress = event => {
    event.preventDefault();
    const url = resolveInput(active.input, engine);
    if (!url) { flash("Enter a URL or a search term."); return; }
    navigate(active.id, url);
  };
  const step = delta => {
    const index = active.index + delta;
    if (index < 0 || index >= active.history.length) return;
    patchTab(active.id, { index });
    navigate(active.id, active.history[index], { push: false });
  };
  const goHome = () => patchTab(active.id, { url: "", input: "", title: "", check: null });
  const reload = () => { if (active.url) { patchTab(active.id, tab => ({ reloadKey: tab.reloadKey + 1 })); inspect(active.id, active.url); } };
  const addTab = () => { const tab = newTab(); setTabs(list => [...list, tab]); setActiveId(tab.id); };
  const closeTab = id => {
    setTabs(list => {
      const remaining = list.filter(tab => tab.id !== id);
      if (!remaining.length) { const tab = newTab(); setActiveId(tab.id); return [tab]; }
      if (id === activeId) setActiveId(remaining[Math.max(0, list.findIndex(tab => tab.id === id) - 1)].id);
      return remaining;
    });
  };
  const openExternal = () => active.url && window.open(active.url, "_blank", "noopener,noreferrer");
  const checkCompany = () => {
    if (!active.url && !linkedJobId && !linkedCompany) { flash("Open a company or job page first."); return; }
    const guessed = guessJobFromTitle(active.title, active.url);
    go("interview-check", { job: linkedJobId, company: linkedCompany || guessed.companyName });
  };
  const favorite = () => {
    if (!active.url) { flash("Open a page before adding it to favorites."); return; }
    const wasFavorite = isFavorite(active.url);
    setFavorites(toggleFavorite(active.url, active.title));
    flash(wasFavorite ? "Removed from favorites" : "Added to favorites");
  };
  const startCapture = status => {
    if (!active.url) { flash("Open a job page first."); return; }
    setCapture({ status, ...guessJobFromTitle(active.title, active.url) });
  };
  const confirmCapture = event => {
    event.preventDefault();
    try {
      window.CareerApplicationStore.addManual(localStorage, {
        companyName: capture.companyName, positionTitle: capture.positionTitle, officialUrl: active.url, status: capture.status,
        applicationDate: capture.status === "APPLIED" ? new Date().toISOString().slice(0, 10) : ""
      });
      setCapture(null);
      flash(capture.status === "APPLIED" ? "Added to Applied" : "Added to To apply");
    } catch (error) {
      flash(error.message);
    }
  };

  const starred = active.url && favorites.some(item => item.url === active.url);
  return <div className="browser-shell">
    <div className="browser-tabs" role="tablist">
      {tabs.map(tab => <div key={tab.id} role="tab" aria-selected={tab.id === active.id} className={`browser-tab ${tab.id === active.id ? "active" : ""}`} onClick={() => setActiveId(tab.id)}>
        <span>{tab.url ? (tab.title || hostOf(tab.url)) : "New tab"}</span>
        <button type="button" aria-label="Close tab" onClick={event => { event.stopPropagation(); closeTab(tab.id); }}>×</button>
      </div>)}
      <button type="button" className="browser-tab-add" aria-label="New tab" onClick={addTab}>+</button>
    </div>

    <div className="browser-toolbar">
      <button type="button" className="icon-button" aria-label="Back" disabled={active.index <= 0} onClick={() => step(-1)}>‹</button>
      <button type="button" className="icon-button" aria-label="Forward" disabled={active.index >= active.history.length - 1} onClick={() => step(1)}>›</button>
      <button type="button" className="icon-button" aria-label="Reload" disabled={!active.url} onClick={reload}>↻</button>
      <button type="button" className="icon-button" aria-label="Start page" onClick={goHome}>⌂</button>
      <form className="browser-address" onSubmit={submitAddress}>
        <select value={engine} onChange={event => setEngine(event.target.value)} aria-label="Search engine">{searchEngines.map(e => <option key={e.key} value={e.key}>{e.label}</option>)}</select>
        <input ref={addressRef} value={active.input} onChange={event => patchTab(active.id, { input: event.target.value })} placeholder="Paste or type a URL, or search for a company" aria-label="Address bar" />
        <button className="button small" type="submit">Go</button>
      </form>
      <button type="button" className="button secondary small" onClick={() => startCapture("SAVED")}>Add to "To apply"</button>
      <button type="button" className="button secondary small" onClick={() => startCapture("APPLIED")}>Add to "Applied"</button>
      <button type="button" className={`button ghost small ${starred ? "starred" : ""}`} onClick={favorite}>{starred ? "★ Favorited" : "☆ Favorite"}</button>
      <button type="button" className="button ghost small" disabled={!active.url && !linkedJobId} onClick={checkCompany}>Interview check</button>
      <button type="button" className="button ghost small" disabled={!active.url} onClick={openExternal}>Open in new tab ↗</button>
    </div>

    {capture && <form className="browser-capture" onSubmit={confirmCapture}>
      <strong>{capture.status === "APPLIED" ? 'Add to "Applied"' : 'Add to "To apply"'}</strong>
      <input value={capture.companyName} onChange={e => setCapture({ ...capture, companyName: e.target.value })} placeholder="Company" aria-label="Company" required />
      <input value={capture.positionTitle} onChange={e => setCapture({ ...capture, positionTitle: e.target.value })} placeholder="Role" aria-label="Role" required />
      <button className="button small" type="submit">Confirm</button>
      <button className="button ghost small" type="button" onClick={() => setCapture(null)}>Cancel</button>
    </form>}
    {toast && <div className="browser-toast" role="status">{toast}</div>}

    <div className="browser-viewport">
      {!active.url
        ? <StartPage favorites={favorites} recent={recent}
            onOpen={url => navigate(active.id, url)} onSearch={text => navigate(active.id, resolveInput(text, engine))}
            onRemoveFavorite={url => setFavorites(removeFavorite(url))}
            onToggleFavorite={(url, title) => setFavorites(toggleFavorite(url, title))}
            onClearRecent={() => setRecent(clearRecent())} />
        : <WebView tab={active} onOpenExternal={openExternal} />}
    </div>
  </div>;
}

function WebView({ tab, onOpenExternal }) {
  const check = tab.check;
  if (!check || check.status === "checking") return <div className="browser-message"><h2>Opening…</h2><p>{tab.url}</p></div>;
  if (check.status === "done" && !check.embeddable) {
    return <div className="browser-message">
      <h2>{check.title || hostOf(tab.url)}</h2>
      <p>{check.reason || "This site cannot be displayed inside the page."}</p>
      <button type="button" className="button" onClick={onOpenExternal}>Open in new tab ↗</button>
      <p className="muted">The "To apply", "Applied" and "Favorite" buttons in the toolbar still work.</p>
    </div>;
  }
  return <>
    {check.status === "unknown" && <div className="browser-hint">This site could not be checked in advance. If the page stays blank, use "Open in new tab".</div>}
    <iframe key={`${tab.url}#${tab.reloadKey}`} className="browser-frame" title={tab.title || tab.url} src={tab.url}
      sandbox="allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox" referrerPolicy="no-referrer" />
  </>;
}

function StartPage({ favorites, recent, onOpen, onSearch, onRemoveFavorite, onToggleFavorite, onClearRecent }) {
  const [text, setText] = useState("");
  const pending = (window.CareerApplicationStore?.load(localStorage) || []).filter(item => item.status === "SAVED").slice(0, 6);
  return <div className="browser-start">
    <div className="browser-hero">
      <span className="browser-logo">A</span>
      <h1>Browse career sites and track as you go</h1>
      <p>Visit company career pages here. When you find a good role, click "To apply" in the toolbar; once you have applied, click "Applied". Everything goes straight into your application tracker.</p>
      <form className="browser-address big" onSubmit={event => { event.preventDefault(); if (text.trim()) onSearch(text); }}>
        <input value={text} onChange={event => setText(event.target.value)} placeholder="Paste a URL, or search for a company's careers site" aria-label="Search" />
        <button className="button" type="submit">Go</button>
      </form>
      <small className="muted">Press Enter to open · Ctrl + L focuses the address bar</small>
    </div>

    <section className="browser-section">
      <div className="section-title"><h2>Favorite sites</h2><span>Click "Favorite" on any page, or star a site in Career links below</span></div>
      <div className="browser-favorites">
        {favorites.map(item => <div className="browser-favorite" key={item.url}>
          <button type="button" onClick={() => onOpen(item.url)}><b>{(item.title || hostOf(item.url)).slice(0, 1)}</b><span>{item.title}</span><small>{hostOf(item.url)}</small></button>
          <button type="button" className="browser-remove" aria-label="Remove favorite" onClick={() => onRemoveFavorite(item.url)}>×</button>
        </div>)}
        {!favorites.length && <p className="muted">No favorite sites yet.</p>}
      </div>
    </section>

    <div className="browser-columns">
      <section className="panel">
        <div className="section-title"><h2>To apply</h2><button type="button" className="text-link" onClick={() => go("applications")}>View all ›</button></div>
        {pending.length ? <ul className="browser-list">{pending.map(item => <li key={item.id}>
          <button type="button" disabled={!item.officialUrl} onClick={() => onOpen(item.officialUrl)}><b>{item.positionTitle}</b><span>{item.companyName}</span></button>
        </li>)}</ul> : <p className="muted">Nothing to apply for yet. Click "To apply" in the toolbar on a job page, or add a job from Opportunities.</p>}
      </section>
      <section className="panel">
        <div className="section-title"><h2>Recently opened</h2>{recent.length > 0 && <button type="button" className="text-link" onClick={onClearRecent}>Clear</button>}</div>
        {recent.length ? <ul className="browser-list">{recent.slice(0, 8).map(item => <li key={item.url}>
          <button type="button" onClick={() => onOpen(item.url)}><b>{item.title}</b><span>{hostOf(item.url)} · {new Date(item.openedAt).toLocaleDateString("en-GB", { day: "numeric", month: "short" })}</span></button>
        </li>)}</ul> : <p className="muted">No pages opened in the last 7 days.</p>}
      </section>
    </div>

    <section className="browser-section">
      <div className="section-title"><h2>Career links</h2><span>Official employer career pages</span></div>
      <NavigationGrid favorites={favorites} onOpen={onOpen} onToggleFavorite={onToggleFavorite} />
    </section>
  </div>;
}

function NavigationGrid({ favorites, onOpen, onToggleFavorite }) {
  return <div className="browser-nav">
    {careerNavigation.map(site => {
      const starred = favorites.some(item => item.url === site.url);
      return <div className="browser-nav-item" key={site.url}>
        <button type="button" onClick={() => onOpen(site.url)}><i>{site.region}</i><b>{site.name}</b><small>{hostOf(site.url)}</small></button>
        <button type="button" className={`browser-star ${starred ? "starred" : ""}`} aria-label={starred ? "Remove favorite" : "Add favorite"}
          onClick={() => onToggleFavorite(site.url, site.name)}>{starred ? "★" : "☆"}</button>
      </div>;
    })}
  </div>;
}
