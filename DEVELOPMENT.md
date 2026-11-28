# Bad Mod development handoff

Current release: **1.1.4**, Minecraft **26.2**, Fabric Loader **0.20.1**, Fabric API **0.161.0+26.2**. This directory is the project/repository root. The surrounding Codex workspace is not needed.

## Build and verification

Install JDK 25 and set JAVA_HOME. The wrapper downloads Gradle 9.8.2 and dependencies on the first build.

```sh
./gradlew build
```

On Windows use `gradlew.bat build`. Install `build/libs/bad-mod-1.1.4.jar`, not the sources JAR. Fabric API is a separate required mod. There are 84 offline unit/regression tests, including sanitized GUI and API fixtures.

`./gradlew marketSmoke` is an optional **live public API** test. It downloads the Bazaar response and a full auction page set, so do not run it repeatedly. It does not use the Hypixel API key. The latest check found 66 Bazaar / 57 AH prices and quotes for all 30 reward items in capture ...683.

## Runtime data and API budget

Configuration lives in the Minecraft instance's `config/badmod/`, not this repository. To retain personal settings/tracker history on another computer, copy that directory separately. Put the Hypixel key in `config/badmod/hypixel-api-key.txt` locally; never commit it, print it, or package it in artifacts. Git ignores runtime data and the key filename.

The user explicitly requires conservative key use. Profile refresh attempts are capped at **one per five minutes**, only on opening Croesus/Saved runs. Cooldown is persisted before the HTTP request, single-flight is enforced, and errors back off. Never bypass these protections for diagnostics. Tests use saved fixtures; no authenticated calls were made for 1.1.1–1.1.4. Public market endpoints use no API key and refresh independently.

## Code map

- `core/MenuParser`: menu titles, lore, costs, states. Main titles can be `Croesus` or `(1/2) Croesus`.
- `core/MenuRunMatcher`: rounded time windows + floor/party/order/purchase evidence; rejects ambiguity instead of matching by raw slot offset. A newer API purchase state cannot be used to validate historical menus from before those purchases.
- `core/TreasureData`: profile treasure parsing, reward aliases, quantified shards, local identity migration.
- `core/ChestCosts` and `resources/badmod/chest-costs.json`: offline floor/chest base prices plus per-reward additions, normal and Master Mode floors 1–7. Source URLs are embedded.
- `core/AuctionPages`: validates complete public auction scans while allowing up to two minutes of update skew. Oldest page timestamp controls expiry.
- `client/Prices` / `Valuation`: dungeon item price feeds, AH cache, configured gross prices, fixed fees and missing-data handling.
- `client/SavedRuns`: authenticated refresh, per-account selected-profile cache, observed GUI costs, purchase state, estimates/recommendations.
- `client/MainCroesusOverlay` / `Overlays`: run-list and chest overlays. Draw before vanilla item tooltips via `ScreenEvents.afterForeground`.
- `client/Tracker`: purchase click plus matching server confirmation; freezes estimated profit at purchase time.
- `client/BadModScreen`, `DarkButton`, `NameStyles`: config, loot tracker and saved-run UI.
- `client/CaptureSession`: `/badmod capture start` and `stop`; bounded local ZIPs in `badmod-debug`. Capture button is intentionally absent in release UI.

## User decisions to preserve

- Minimal translucent dark UI, compact centered controls, normal capitalization, no explanatory blurbs or Save buttons. Settings autosave, including Enter/focus loss for text inputs.
- Per-item Bazaar instant-sell/sell-offer choice, default instant-sell. No global mode or AH/BZ override toggle. Empty buy orders mean instant-sell value zero; missing/stale market data stays unknown.
- Custom prices are gross, before fees. AH default is lowest BIN. Fixed BZ tax 1.125%; AH listing duration 1,200 coins plus the configured-in-code tier/claim rules. Taxes are not editable.
- Key value uses its own selected Bazaar selling mode. Minimum profit applies to first and second purchases after fees/key cost. Recommend only the best first and best second chest.
- Distinguished purple overrides profitable green/gray. Main run list: unopened green, exhausted near-black, one chest claimed gray only when a key purchase clears the threshold.
- Single-chest profit is only a number in a fixed position above the GUI; vanilla item tooltips must render in front.
- Essence amounts do not change between chest purchases. A previous claim of shared essence was disproved by the user; never introduce an essence deduction.
- Keep the Books/Ults/Misc pricing categories and colored item/chest names.
- Kismet work is explicitly deferred.

## Current limits / next verification

1.1.4 requires in-game acceptance testing after replacing the old JAR. Its fixes were reproduced against capture ...683, the local cache, and public market data.

Calculated costs retain `~`; uniquely matched GUI costs take precedence. Table estimates do not apply temporary mayor/event discounts. Unknown new reward IDs or truly missing/stale prices remain unknown. Market prices are snapshots, not guaranteed realizable sale prices. Tracker files are separated by Minecraft account, not SkyBlock profile. Rare Spirit/shiny variants lack user-provided capture coverage. Do not replace unresolved data with guessed zeros.

README.md documents usage; REQUIREMENTS.md preserves accepted behavior and test history; CHANGELOG.md records releases. NOTICE and LICENSE-GOOD-MOD contain source attribution.
