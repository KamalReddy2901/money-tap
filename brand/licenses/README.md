# Bundled fonts

All from Google Fonts under the SIL Open Font License 1.1 (full text alongside). Nothing's own NDot, NType and Lettera faces are proprietary and are not used.

| File | Source | Instance | Use |
|---|---|---|---|
| geist_{regular,medium,semibold}.ttf | Geist (variable) | wght 400 / 500 / 600 | All text (the Nothing OS 5.0 system face) |
| geist_mono_{regular,medium}.ttf | Geist Mono (variable) | wght 400 / 500 | Numbers and amounts |
| doto_bold.ttf | Doto (variable) | ROND 100 (round dots), wght 700 | One hero numeral per screen only |

The variable fonts were cut to static instances with fontTools `instancer` so they render the same on every Android version and in Robolectric.
