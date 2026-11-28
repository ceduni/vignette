import {describe, expect, it, vi} from "vitest";
import {
    buildScenarioHtml,
    escHtml,
    viewScenarioHtml,
    viewSceneHtml,
} from "../../../src/utils/scenarioHtmlView.js";

function readText(blob) {
    return new Promise((resolve) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.readAsText(blob);
    });
}

function deps(overrides = {}) {
    return {
        sceneSvgBlob: vi.fn(async (thumb) => new Blob([`<svg id="${thumb.id}"/>`], {type: "image/svg+xml"})),
        fetchThumbnailAudios: vi.fn(async () => []),
        fetchScenarioBackgroundAudios: vi.fn(async () => []),
        fetchBlob: vi.fn(async (path) => new Blob([path], {type: "audio/webm"})),
        toDataUrl: vi.fn(async (blob) => `data:${blob.type};test,${await readText(blob)}`),
        ...overrides,
    };
}

function fakeWindow() {
    let html = "";
    return {
        html: () => html,
        close: vi.fn(),
        document: {
            open: vi.fn(() => { html = ""; }),
            write: vi.fn((chunk) => { html += chunk; }),
            close: vi.fn(),
        },
    };
}

describe("escHtml", () => {
    it("escapes markup characters", () => {
        expect(escHtml(`<b a="1">'&'</b>`)).toBe("&lt;b a=&quot;1&quot;&gt;&#39;&amp;&#39;&lt;/b&gt;");
        expect(escHtml(null)).toBe("");
    });
});

describe("buildScenarioHtml", () => {
    const scenario = {id: 5, title: "essai <1>", authorUsername: "Alice"};

    it("embeds every scene image, its audio takes and the ambience", async () => {
        const d = deps({
            fetchThumbnailAudios: vi.fn(async (id) => id === 1
                ? [
                    {id: 11, idx: 2, title: "Second", mime: "audio/ogg"},
                    {id: 10, idx: 1, mime: "audio/webm", transcription: "Azul", freeTranslation: "Hello"},
                ]
                : []),
            fetchScenarioBackgroundAudios: vi.fn(async () => [
                {id: 152, idx: 1, title: "Forest", contentUrl: "/api/audios/152/content", active: true},
            ]),
        });

        const html = await buildScenarioHtml(scenario, [
            {thumb: {id: 1, title: "Market"}, position: 1},
            {thumb: {id: 2, title: ""}, position: 2},
        ], {}, d);

        expect(html).toContain("<title>essai &lt;1&gt;</title>");
        expect(html).toContain("By Alice · 2 scenes");
        expect(html).toContain(`src="data:image/svg+xml;test,<svg id="1"/>"`);
        expect(html).toContain(`alt="Scene 1: Market"`);
        expect(html).toContain("Ambience — Forest");
        expect(html.indexOf("Take A")).toBeLessThan(html.indexOf("Take B — Second"));
        expect(html).toContain("<dt>Transcription</dt><dd>Azul</dd>");
        expect(html).toContain("<dt>Translation</dt><dd>Hello</dd>");
        expect(html).toContain("No audio");
        expect(d.fetchBlob).toHaveBeenCalledWith("/api/audios/10/content");
        expect(d.fetchBlob).toHaveBeenCalledWith("/api/audios/152/content");
    });
});

describe("viewing in the browser", () => {
    const scenario = {id: 5, title: "essai1"};

    it("opens a tab and writes the whole scenario in scene order", async () => {
        const win = fakeWindow();
        const d = deps({openWindow: () => win});
        await viewScenarioHtml(scenario, [{id: 2, idx: 1, title: "B"}, {id: 1, idx: 0, title: "A"}], d);

        expect(win.close).not.toHaveBeenCalled();
        expect(win.html().indexOf("Scene 1 <span>— A")).toBeLessThan(win.html().indexOf("Scene 2 <span>— B"));
    });

    it("shows a single scene with its position", async () => {
        const win = fakeWindow();
        await viewSceneHtml(scenario, {id: 7, title: "Port"}, 3, deps({openWindow: () => win}));
        expect(win.html()).toContain("Scene 3 <span>— Port");
        expect(win.html()).toContain("1 scene<");
    });

    it("fails clearly when the pop-up is blocked", async () => {
        await expect(viewScenarioHtml(scenario, [{id: 1}], deps({openWindow: () => null})))
            .rejects.toThrow(/Pop-up blocked/);
    });

    it("closes the tab when there is nothing to show", async () => {
        const win = fakeWindow();
        await expect(viewScenarioHtml(scenario, [], deps({openWindow: () => win})))
            .rejects.toThrow(/no scenes/);
        expect(win.close).toHaveBeenCalled();
    });
});
