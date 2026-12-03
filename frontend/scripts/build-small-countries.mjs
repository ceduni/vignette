/**
 * Builds src/assets/geo/small-countries-50m.json.
 *
 * The maps draw the light world-atlas 110m file, which leaves out ~60 small countries
 * (Comoros, Mauritius, Singapore, Malta, Pacific and Caribbean islands...). This script
 * copies just those countries from the 50m file, so the bundle does not ship the whole
 * 50m map (~750 kB). Run it again after upgrading world-atlas: `npm run geo:small-countries`.
 */
import {readFileSync, writeFileSync} from "node:fs";
import {createRequire} from "node:module";
import {fileURLToPath} from "node:url";
import {feature} from "topojson-client";

const require = createRequire(import.meta.url);
const atlas110m = require("world-atlas/countries-110m.json");
const atlas50m = require("world-atlas/countries-50m.json");

const OUTPUT = fileURLToPath(new URL("../src/assets/geo/small-countries-50m.json", import.meta.url));
// ~1 km: far below what the most zoomed-in map view can show
const DECIMALS = 2;

const numericId = (id) => String(id ?? "").padStart(3, "0");
const idsIn110m = new Set(atlas110m.objects.countries.geometries.map((g) => numericId(g.id)));

const round = (value) => Number(value.toFixed(DECIMALS));

function roundRing(ring) {
    const out = [];
    for (const [lon, lat] of ring) {
        const point = [round(lon), round(lat)];
        const prev = out[out.length - 1];
        if (!prev || prev[0] !== point[0] || prev[1] !== point[1]) out.push(point);
    }
    return out;
}

function roundGeometry(geometry) {
    if (geometry.type === "Polygon") {
        return {type: "Polygon", coordinates: geometry.coordinates.map(roundRing)};
    }
    if (geometry.type === "MultiPolygon") {
        return {type: "MultiPolygon", coordinates: geometry.coordinates.map((poly) => poly.map(roundRing))};
    }
    return geometry;
}

const features = feature(atlas50m, atlas50m.objects.countries).features
    .filter((f) => f.id != null && f.geometry && !idsIn110m.has(numericId(f.id)))
    .map((f) => ({
        type: "Feature",
        id: numericId(f.id),
        properties: {name: f.properties?.name ?? ""},
        geometry: roundGeometry(f.geometry),
    }))
    .sort((a, b) => a.id.localeCompare(b.id));

writeFileSync(OUTPUT, JSON.stringify({type: "FeatureCollection", features}) + "\n");
console.log(`Wrote ${features.length} countries to ${OUTPUT} (${readFileSync(OUTPUT).length} bytes)`);
