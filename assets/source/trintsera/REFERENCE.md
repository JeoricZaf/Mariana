# Trintsera and Sogod Bay reference

The village is a fictional fishing neighbourhood on the western shore of Sogod Bay, Southern Leyte. Use the real bay's orientation, shore separation and ridge character; landing, houses, store and shed are original designs. Geometry and textures are original; no traced shoreline or imported raster.

## Scale and anchors

Game metres: +X east, -Z north. From the landing anchor, X = (lon - 125.0010) x 109,575 and Z = (10.1607 - lat) x 110,610. Round to 10 m for regional silhouettes. Chart points are approximate.

| Point | Latitude N | Longitude E | X (m) | Z (m) |
| --- | ---: | ---: | ---: | ---: |
| Landing shoreline anchor (fictional) | 10.1607 | 125.0010 | 0 | 0 |
| Close approach after the crossing cut | 10.16067 | 125.00167 | 73 | 3 |
| Fishing ground (fictional) | 10.1553 | 125.0257 | 2,706 | 597 |
| Sogod bay head | 10.3833 | 124.9833 | -1,940 | -24,630 |
| Libagon, eastern shore | 10.3000 | 125.0500 | 5,370 | -15,410 |
| Liloan Bay, northeast Panaon gap | 10.1667 | 125.1167 | 12,670 | -660 |
| Panaon, island reference | 10.0833 | 125.1667 | 18,150 | 8,560 |
| Tancaan Point, west mouth | 10.0000 | 125.0167 | 1,720 | 17,780 |
| Limasawa, island reference | 9.9333 | 125.0667 | 7,200 | 25,150 |

The home shore bears 282 degrees from the fishing ground. The approach cuts at X = 73 m, then X = 19 m for docking; the mooring is at X = 6 m. The local scene keeps 1 metre per world unit and a 650 m view limit; the skyline is drawn separately.

## Village layout

- Alongshore span about 96 m (Z -48..48); walkable area about 77 m north-south and 27 m inland; shore near X = 0. Keep the six footprints and reuse the Java ground function so paths and steps stay flush.
- Shed: four posts at X = -5 and 13, Z = -10.5 and 0.5, with clear span for the 13 m x 7.74 m bangka centred at (6, -5), bow west. Landing (-3, 11) looks north; shop (-3, -1) and departure (-2, -9) are on the shore side. Bench, tools, coils and floats sit outside the route and boat envelope.
- Building materials: CHB masonry, timber planks, amakan, galvanized iron, nipa; one small store and a bamboo/nipa service shelter. Signs are English.
- Shore: sand and pebbles with rocky pockets, coconut palms, a few banana plants. Concrete path, low timber fences, utility poles, laundry line. Drawn-up bangkas, net racks, floats, coils and baskets at the working edge.

## Sources

- Southern Leyte Province, real-world reference location for Trintsera: https://southernleyte.gov.ph/malitbog/malitbog-location/
- NGA Sailing Directions Pub. 162, sections 6.152-6.156: https://www.petersoncutter.org/ftp/SailingDirections/162%20Philippine%20Islands%20Pilot/Pub162bk.pdf
- BFAR Southern Leyte fisheries profile: https://region8.bfar.da.gov.ph/provincial-fishery-office-southern-leyte/
- OpenStreetMap contributors (nearby pier, used only to cross-check the anchor), ODbL: https://www.openstreetmap.org/copyright

If a licensed elevation or coastline dataset enters the runtime assets, record its source and attribution in the bundle provenance and in `THIRD_PARTY_NOTICES.md`.
