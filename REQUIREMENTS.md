# Bad Mod — implementation status at 1.1.4

All ten requested feature areas are implemented in the release; live in-game acceptance testing remains.

- Per-item Bazaar insta-sell/sell-offer choice, defaulting to insta-sell, including essence and consumed-key valuation.
- Minimum profit threshold applied to first and second purchases.
- Gross custom prices with fees applied afterward; blank returns to live pricing.
- Distinguished flags with purple priority.
- Single-chest numeric profit text and distinguished item highlights.
- Per-run best first/best second recommendations and profit panel.
- Main Croesus green/gray/near-black state overlays (previously confirmed in-game by user).
- Persistent purchase-confirmed tracker and loot totals, with frozen valuation at purchase.
- Fixed fees: Bazaar 1.125%; AH duration 1,200, 1%/2%/2.5% listing tiers at the user-specified boundaries and capped 1% claim tax. No tax settings.
- AH/BZ → floor/misc/books/ults pricing screens. No Add Item ID controls.

Confirmed decisions: lowest BIN defaults; custom prices before fees; same threshold for second chest; key uses selected Bazaar selling valuation; only best first/second highlighted; essence quantities unchanged. No shared-essence deduction.

Validation: 84 automated tests pass, including both supplied capture sessions, recommendation selection, fees/modes/custom overrides, missing/stale data, purchase confirmation/deduplication, tracker disk reload, and command autocomplete/dispatch. Live API smoke test passed with 65 Bazaar and 55 AH dungeon/configured-item prices; filtering and sample essence/armor values verified. Custom pricing and autosave confirmed in-game by user on 0.2.1. Books, ults, and essence visibility confirmed by user on 0.2.2. Final 1.0.0 layout and command integration await in-game confirmation.

Limits to verify: rare Spirit/shiny variants have code support but no user capture coverage; account-separated tracker combines SkyBlock profiles; top-of-book Bazaar valuation does not simulate large-order depth. Empty buy orders are valued at 0 in insta-sell mode; missing/stale prices remain unpriced. Market feeds refresh in the background and may temporarily fail. Old diagnostic purchases are not imported into history.

The earlier diagnostic essence discrepancy inference was rejected by the user's direct verification. Treat that issue as settled and never add a deduction based on the old snapshot comparison.

See README.md for installation, configuration and the concrete next test checklist.

Latest UI requirements: tooltip above profit panel; translucent dark gray appearance; no editable market classification or manual refresh; dungeon-only price retention/processing; no explanatory config blurbs or Save buttons. Toggles save immediately; text saves after a debounce, on focus loss, Enter, or exit. Capture ...827 inspected: unknown Bank I / Combo I / Infinite Quiver VI prices correspond to empty insta-sell order books, not an item parser failure.

0.2.2: single lowercase heading, compact controls, no feed counts or item-list prices; no global pricing mode; fixed plain-text single-chest profit. Supplied Infinite Quiver VI and Bank I resolve from custom-data enchantment keys and from the run chest lore, preserving exact essence quantities.

1.0.0: centered menus; minimum profit on home; chest labels use real item styles; single-chest readout is numeric only; separate Profit/Chests/Keys blocks; no Unpriced block, capture button, or all-caps controls. Fabric client commands supply autocomplete, with capture start/stop retained for diagnostics.

1.0.1: item colors imported from Good Mod for the entire catalog; shiny variants inherit base colors. Pricing buttons, item titles, loot totals, missing-price details, tracker chest names, and purchase notifications render styled names. Existing in-game menu names and profit-number colors are preserved. Final rendering awaits in-game confirmation.

1.1.0 additions: distinguished-drop audio; saved-runs API browser with remaining/distinguished filters, loot details, paid-state caching, and first/second recommendations. User authorized zero-coin placeholder costs; these are marked ~ and can be replaced by uniquely matched observed GUI costs. API key configured in the instance separately. One authenticated request made during development returned 8 runs / 36 chests; regression fixture removes identifiers and participant details. No authenticated calls during tests. One per five minutes on opens, cooldown persisted before sending, 429/403 backoff. Kismet changes explicitly deferred.

1.1.1: in-Croesus Estimated profit header with hovered-run and visible-page values. Green unopened, gray only for threshold-clearing key purchases, purple for distinguished unclaimed rewards, near-black exhausted. Floor/time/party/order joins reject ambiguous matches, and live opened-chest lore excludes the spent chest even when API paid state lags. All three existing menu captures match the corresponding saved API run timestamps. No new authenticated API requests during this update.

1.1.2: zero-cost placeholders replaced with per-floor/per-chest base + per-item surcharges from the user-provided wiki's 14 loot pages. All 36 cached API chests calculate; all 23 unique captured chest/cost combinations agree exactly. Table-derived costs remain estimates (~), observed GUI values win, unsupported costs suppress profit/recommendations. Tables use standard costs, without temporary event/mayor discounts. Spirit Mask and Bonzo Shard are included. No new authenticated API requests; five-minute cap unchanged.

1.1.3: capture ...254 confirms paginated titles `(1/2) Croesus` and `(2/2) Croesus`. Shared menu classification accepts that prefix, restoring all gated main-menu features. Regression fixture retains menu titles and run status/age/floor, removes player names and other raw item data. No new authenticated requests.

1.1.4: ...683 unknowns traced to AH epoch equality rejecting adjacent public snapshots, five unsupported API reward token forms, and six rounded-age matches across a page boundary. Fixed bounded AH scan validation and persistent fresh quotes; local cache reward migration; irreversible purchase-state matching. All 50 cached runs / 288 chests normalize and have known cost rules; all 28 entries of each populated captured page resolve. Public smoke test: 66 BZ / 57 AH, all 30 distinct captured items priced. No authenticated API requests. Fresh setup still waits for the first market load, and truly absent/stale prices or ambiguous data remain Unknown.
