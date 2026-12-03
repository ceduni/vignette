import {geoNaturalEarth1} from "d3-geo";
import {buildWorldCountries, worldAtlasCountries} from "../../../src/utils/worldCountryShapes.js";

const projection = geoNaturalEarth1().fitExtent([[24, 20], [1176, 556]], worldAtlasCountries);
const countries = buildWorldCountries(projection);
const byIso = new Map(countries.map((country) => [country.isoA3, country]));

describe("buildWorldCountries", () => {
    it("adds the small countries missing from the 110m map, with their outline", () => {
        for (const iso of ["COM", "MUS", "SYC", "SGP", "MLT", "BHR", "MDV", "CPV", "AND"]) {
            expect(byIso.get(iso)?.d, iso).toBeTruthy();
        }
        expect(byIso.get("COM").name).toBe("Comoros");
    });

    it("lists territories drawn inside another country without a shape, so search finds them", () => {
        for (const iso of ["REU", "MYT", "MTQ", "GLP", "TUV"]) {
            const country = byIso.get(iso);
            expect(country, iso).toBeDefined();
            expect(country.d, iso).toBe("");
            expect(Number.isFinite(country.cx) && Number.isFinite(country.cy), iso).toBe(true);
        }
    });

    it("lists each country once and skips uninhabited territories without an outline", () => {
        expect(byIso.size).toBe(countries.length);
        expect(byIso.has("BVT")).toBe(false);
        expect(byIso.has("UMI")).toBe(false);
    });

    it("centers small countries on their reference point, not on the archipelago centroid", () => {
        const [x, y] = projection([44.25, -12.16666666]);
        expect(byIso.get("COM").cx).toBeCloseTo(x, 3);
        expect(byIso.get("COM").cy).toBeCloseTo(y, 3);
    });
});
