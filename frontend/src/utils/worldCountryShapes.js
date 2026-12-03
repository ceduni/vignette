import {geoPath} from "d3-geo";
import {feature as topojsonFeature} from "topojson-client";
import worldAtlas110m from "world-atlas/countries-110m.json";
import worldCountries from "world-countries";

import smallCountries50m from "@/assets/geo/small-countries-50m.json";

/**
 * Country shapes shared by the world maps.
 *
 * The light 110m world map leaves out about sixty small countries (Comoros, Mauritius,
 * Singapore, Malta, Pacific and Caribbean islands...). Their 50m outlines are added from
 * `small-countries-50m.json` (built by `npm run geo:small-countries`). Territories with no
 * outline of their own (Réunion, Mayotte, Martinique...) are listed without a shape, so the
 * country search can still find them and center the map on them.
 */

/** The 110m countries, used to fit the projection so the map framing stays the same. */
export const worldAtlasCountries = topojsonFeature(worldAtlas110m, worldAtlas110m.objects.countries);

/** Uninhabited territories without an outline: nothing to search for. */
const SKIPPED_ISO_A3 = new Set(["BVT", "UMI"]);

/** Below this projected area (map units²), center on the country's reference point, not its centroid. */
const SMALL_AREA = 12;

const countriesByNumericCode = new Map(
    worldCountries
        .filter((country) => typeof country?.ccn3 === "string" && country.ccn3)
        .map((country) => [country.ccn3, country])
);

const numericCodeOf = (shape) => String(shape?.id ?? "").padStart(3, "0");

function projectLatLng(projection, latlng) {
    if (!Array.isArray(latlng) || latlng.length < 2) return null;
    const point = projection([latlng[1], latlng[0]]);
    return Array.isArray(point) && point.every(Number.isFinite) ? point : null;
}

/**
 * @param projection a d3-geo projection, already fitted
 * @returns {{id: string, isoA3: string, name: string, d: string, cx: number, cy: number}[]}
 *          `d` is empty for territories without an outline; `cx`/`cy` is where to center the view.
 */
export function buildWorldCountries(projection) {
    const path = geoPath(projection);
    const result = [];
    const listedCodes = new Set();

    for (const shape of [...worldAtlasCountries.features, ...smallCountries50m.features]) {
        const id = numericCodeOf(shape);
        const info = countriesByNumericCode.get(id);
        const isoA3 = info?.cca3 ?? "";
        const d = path(shape) || "";
        if (!isoA3 || !d || listedCodes.has(id)) continue;
        listedCodes.add(id);

        // Archipelagos spread over thousands of km (Kiribati) have a meaningless centroid
        const center = (path.area(shape) < SMALL_AREA && projectLatLng(projection, info.latlng))
            || path.centroid(shape);

        result.push({
            id,
            isoA3,
            name: info?.name?.common || shape?.properties?.name || "Unknown",
            d,
            cx: center?.[0] ?? 0,
            cy: center?.[1] ?? 0,
        });
    }

    // Territories drawn as part of another country (Réunion inside France...) or not drawn at all
    for (const [id, info] of countriesByNumericCode) {
        if (listedCodes.has(id) || SKIPPED_ISO_A3.has(info.cca3)) continue;
        const point = projectLatLng(projection, info.latlng);
        if (!point) continue;

        result.push({
            id,
            isoA3: info.cca3,
            name: info.name?.common || info.cca3,
            d: "",
            cx: point[0],
            cy: point[1],
        });
    }

    return result;
}
