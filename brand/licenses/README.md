# Bundled fonts

All three are from Google Fonts under the SIL Open Font License 1.1 (full text alongside).

| File | Source | Instance |
|---|---|---|
| doto_bold.ttf | Doto (variable) | ROND 100 (round dots), wght 700 |
| space_grotesk_{regular,medium,bold}.ttf | Space Grotesk (variable) | wght 400 / 500 / 700 |
| space_mono_{regular,bold}.ttf | Space Mono | unchanged |

The variable fonts were cut to static instances with fontTools `instancer` so they render the same on every Android version and in Robolectric.
