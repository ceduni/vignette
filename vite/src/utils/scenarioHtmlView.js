import {apiFetch} from "../api/rest";
import {fetchScenarioBackgroundAudios, fetchScenarioThumbnails, fetchThumbnailAudios} from "../api/scenarios";
import {blobToDataUrl, sceneSvgBlob} from "./sceneDownload";
import {takeLabel} from "./scenarioExport";

// Escapes text so it can be inserted safely into HTML content or attributes.
export function escHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

// Sort comparator: storyboard order (idx), falling back to id.
function byIdx(a, b) {
    return (a.idx ?? a.id) - (b.idx ?? b.id);
}

const STYLES = `
:root{color-scheme:light dark;--bg:#faf6f7;--surface:#fff;--text:#2a1220;--soft:#7a5a6a;--border:#e5d6dc;--accent:#8a2c55}
@media (prefers-color-scheme:dark){:root{--bg:#17100f;--surface:#221a1d;--text:#f3e9ec;--soft:#b9a2ad;--border:#3a2c32;--accent:#e98fb4}}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--text);font:16px/1.5 system-ui,-apple-system,"Segoe UI",sans-serif}
main{max-width:960px;margin:0 auto;padding:32px 16px 64px}
header{margin-bottom:28px}
h1{margin:0 0 4px;font-size:1.8rem;line-height:1.2}
.meta{margin:0;color:var(--soft)}
.ambience{display:flex;flex-wrap:wrap;align-items:center;gap:12px;margin-top:16px;color:var(--soft);font-size:.9rem}
.scene{margin:0 0 32px;padding:16px;border:1.5px solid var(--border);border-radius:16px;background:var(--surface)}
.scene h2{margin:0 0 12px;font-size:1.1rem}
.scene h2 span{color:var(--soft);font-weight:500}
.scene img{display:block;width:100%;height:auto;border-radius:10px;background:#fff}
.takes{margin:16px 0 0;padding:0;list-style:none;display:grid;gap:12px}
.take{padding:12px;border-radius:10px;background:var(--bg)}
.take strong{display:block;margin-bottom:6px;color:var(--accent);font-size:.9rem}
audio{width:100%;max-width:100%}
dl{display:grid;grid-template-columns:max-content 1fr;gap:2px 12px;margin:8px 0 0;font-size:.92rem}
dt{color:var(--soft)}
dd{margin:0;overflow-wrap:anywhere}
.empty{margin:12px 0 0;color:var(--soft);font-size:.9rem}
`;

// Wraps a body fragment in a standalone HTML document with the viewer's inline styles.
function page(title, body) {
    return `<!doctype html>\n<html lang="en"><head><meta charset="utf-8">`
        + `<meta name="viewport" content="width=device-width,initial-scale=1">`
        + `<title>${escHtml(title)}</title><style>${STYLES}</style></head>`
        + `<body><main>${body}</main></body></html>`;
}

// Placeholder page shown in the new tab while the scenario is being built.
export function loadingHtml(title) {
    return page(title || "Scenario", `<p class="meta">Loading ${escHtml(title || "scenario")}…</p>`);
}

// Turns an audio blob into a data URL, applying the known MIME type when the response has none.
async function audioDataUrl(blob, mime) {
    const typed = !blob.type && mime ? new Blob([blob], {type: mime}) : blob;
    return blobToDataUrl(typed);
}

// Renders one audio take: label, player, and its transcription / gloss / translation if present.
function takeHtml(label, audio, src) {
    const rows = [
        ["Transcription", audio.transcription],
        ["Gloss", audio.gloss],
        ["Translation", audio.freeTranslation],
    ].filter(([, v]) => v);
    return `<li class="take"><strong>${escHtml(label)}${audio.title ? ` — ${escHtml(audio.title)}` : ""}</strong>`
        + `<audio controls preload="none" src="${src}"></audio>`
        + (rows.length ? `<dl>${rows.map(([k, v]) => `<dt>${k}</dt><dd>${escHtml(v)}</dd>`).join("")}</dl>` : "")
        + `</li>`;
}

const defaultDeps = () => ({
    fetchBlob: (path) => apiFetch(path, {}, {responseType: "blob"}),
    fetchThumbnailAudios,
    fetchScenarioBackgroundAudios,
    sceneSvgBlob,
    toDataUrl: blobToDataUrl,
});

// Builds a self-contained HTML page (images and audio embedded as data URLs) for the given scenes,
// with the active ambience at the top. `deps` lets tests replace the network calls.
export async function buildScenarioHtml(scenario, scenes, options = {}, deps = {}) {
    const d = {...defaultDeps(), ...deps};
    const toAudioUrl = deps.toDataUrl ?? audioDataUrl;
    const title = scenario?.title || "Scenario";
    const parts = [`<header><h1>${escHtml(title)}</h1>`];
    const meta = [];
    if (scenario?.authorUsername) meta.push(`By ${escHtml(scenario.authorUsername)}`);
    meta.push(`${scenes.length} scene${scenes.length === 1 ? "" : "s"}`);
    parts.push(`<p class="meta">${meta.join(" · ")}</p>`);

    if (options.includeAmbience !== false && scenario?.id != null) {
        const ambiences = [...((await d.fetchScenarioBackgroundAudios(scenario.id)) ?? [])].sort(byIdx);
        const active = ambiences.find((a) => a.active) ?? ambiences[0];
        if (active) {
            const blob = await d.fetchBlob(active.contentUrl || `/api/audios/${active.id}/content`);
            const src = await toAudioUrl(blob, active.mime);
            parts.push(`<div class="ambience"><span>Ambience${active.title ? ` — ${escHtml(active.title)}` : ""}</span>`
                + `<audio controls loop preload="none" src="${src}"></audio></div>`);
        }
    }
    parts.push(`</header>`);

    for (const {thumb, position} of scenes) {
        const image = await d.toDataUrl(await d.sceneSvgBlob(thumb));
        const heading = `Scene ${position}${thumb.title ? ` <span>— ${escHtml(thumb.title)}</span>` : ""}`;
        const alt = thumb.title ? `Scene ${position}: ${thumb.title}` : `Scene ${position}`;
        const audios = [...((await d.fetchThumbnailAudios(thumb.id)) ?? [])].sort(byIdx);
        const takes = [];
        for (let i = 0; i < audios.length; i++) {
            const audio = audios[i];
            const src = await toAudioUrl(await d.fetchBlob(`/api/audios/${audio.id}/content`), audio.mime);
            takes.push(takeHtml(`Take ${takeLabel(i)}`, audio, src));
        }
        parts.push(`<section class="scene"><h2>${heading}</h2>`
            + `<img src="${image}" alt="${escHtml(alt)}">`
            + (takes.length ? `<ul class="takes">${takes.join("")}</ul>` : `<p class="empty">No audio</p>`)
            + `</section>`);
    }

    return page(title, parts.join(""));
}

// Opens the viewer tab and shows the loading page; throws if the pop-up was blocked.
function openViewer(title, openWindow) {
    const win = openWindow();
    if (!win) throw new Error("Pop-up blocked. Allow pop-ups for this site to view the scenario.");
    try {
        win.document.write(loadingHtml(title));
    } catch {
        
    }
    return win;
}

// Replaces the viewer tab's content with the final page.
function showInViewer(win, html) {
    win.document.open();
    win.document.write(html);
    win.document.close();
}

const defaultOpen = () => window.open("", "_blank");

// Opens the tab before any await so the browser treats it as part of the click.
async function viewInBrowser(title, loadScenes, scenario, deps) {
    const win = openViewer(title, deps.openWindow ?? defaultOpen);
    try {
        const scenes = await loadScenes();
        if (!scenes.length) throw new Error("This scenario has no scenes to view.");
        showInViewer(win, await buildScenarioHtml(scenario, scenes, {}, deps));
    } catch (e) {
        win.close();
        throw e;
    }
}

// Opens every scene of a scenario in a new tab (thumbnails are fetched when not provided).
export function viewScenarioHtml(scenario, thumbs = null, deps = {}) {
    const fetchThumbs = deps.fetchScenarioThumbnails ?? fetchScenarioThumbnails;
    return viewInBrowser(scenario?.title, async () => {
        const list = thumbs ?? (await fetchThumbs(scenario.id)) ?? [];
        return [...list].sort(byIdx).map((thumb, i) => ({thumb, position: i + 1}));
    }, scenario, deps);
}

// Opens a single scene in a new tab, keeping its position in the scenario.
export function viewSceneHtml(scenario, thumb, position, deps = {}) {
    return viewInBrowser(scenario?.title, async () => [{thumb, position}], scenario, deps);
}
