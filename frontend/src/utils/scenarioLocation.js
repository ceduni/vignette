import worldCountries from "world-countries";

const countryCenterByIso2 = new Map(
    worldCountries
        .filter((country) => country?.cca2 && Array.isArray(country.latlng))
        .map((country) => [country.cca2.toUpperCase(), country.latlng])
);

function coordinates(location) {
    const latitude = location?.latitude;
    const longitude = location?.longitude;
    return Number.isFinite(latitude) && Number.isFinite(longitude)
        && latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180
        ? [latitude, longitude] : null;
}

/**
 * Where a language sits on the globe: its own coordinates, or else the center of the first
 * country it is spoken in (Glottolog gives no coordinates for a few hundred languages).
 * Returns `{latitude, longitude}` or null.
 */
export function languagePosition(language) {
    const own = coordinates(language);
    if (own) return {latitude: own[0], longitude: own[1]};

    for (const iso2 of String(language?.countryIds ?? "").split(/\s+/)) {
        const center = countryCenterByIso2.get(iso2.toUpperCase());
        if (center) return {latitude: center[0], longitude: center[1]};
    }
    return null;
}

/** The story's own location, else its language's position (see `languagePosition`). */
export function scenarioLocation(scenario, languageMap = {}) {
    return coordinates(scenario?.location)
        ?? coordinates(languageMap[String(scenario?.languageId)]);
}
