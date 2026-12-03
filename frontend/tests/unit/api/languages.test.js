import {apiFetch} from "../../../src/api/rest.js";
import {fetchLanguageNames} from "../../../src/api/languages.js";

vi.mock("../../../src/api/rest.js", () => ({apiFetch: vi.fn()}));

describe("fetchLanguageNames", () => {
    beforeEach(() => {
        apiFetch.mockReset();
    });

    it("loads each distinct language once and maps id to name", async () => {
        apiFetch.mockImplementation(async (url) => ({
            "/api/languages/tach1250": {id: "tach1250", name: "Tachelhit"},
            "/api/languages/stan1290": {id: "stan1290", name: "French"},
        })[url]);

        const names = await fetchLanguageNames(["tach1250", "stan1290", "tach1250", null, ""]);

        expect(names).toEqual({tach1250: "Tachelhit", stan1290: "French"});
        expect(apiFetch).toHaveBeenCalledTimes(2);
    });

    it("keeps the id when a language cannot be loaded", async () => {
        apiFetch.mockRejectedValue(new Error("Not found"));

        expect(await fetchLanguageNames(["gone1234"])).toEqual({gone1234: "gone1234"});
    });

    it("returns an empty map without calling the API when there is no language", async () => {
        expect(await fetchLanguageNames([])).toEqual({});
        expect(apiFetch).not.toHaveBeenCalled();
    });
});
