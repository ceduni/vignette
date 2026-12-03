# `service/geo/` — country shapes

Used by `CountryGeoService` to find the country under a point clicked on the languages map.

- `TopoJsonDecoder` turns `resources/geo/countries-50m.json` (TopoJSON, shared borders) into plain
  polygons of `[longitude, latitude]` points. The 50m map (not 110m) is used so small countries such as
  Comoros, Malta or Singapore are found.
- `CountryShape` holds one country's polygons and answers "does it contain this point?"
  (holes and islands included).
