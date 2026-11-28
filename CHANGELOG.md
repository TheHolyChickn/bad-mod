# 1.1.4

Fixed AH refreshes that discarded every price when public pages straddled adjacent API updates. Accepts at most two minutes of skew while validating page indexes/counts/completeness and freshness; preserves timestamps and saves fresh AH quotes across restarts. Supports both API item_bytes encodings. Added reward aliases and quantity-aware shard parsing, including local migration of existing saved runs/observed costs. Added purchase-state evidence to resolve the six ambiguous page-boundary runs in capture ...683. All 84 tests pass; a public-feed check found live quotes for all 30 captured reward items (66 BZ / 57 AH overall). No authenticated API requests; profile budget unchanged.

# 1.1.3

Fixed main Croesus recognition when pagination adds `(page/total)` before its name. This restores highlights, profit display and the Saved runs shortcut on both pages. Added title validation and regression coverage using the supplied 28-run/13-run page capture, including returning to page one. All 74 tests pass. No authenticated API calls or refresh-budget changes.

# 1.1.2

Replaced zero-cost placeholders with offline base-plus-reward cost calculations for all normal and Master Mode floors, using the linked wiki loot tables. Calculated values retain ~; actual observed GUI costs override them, and unrecognized costs stay Unknown. Added missing Spirit Mask and Bonzo Shard catalog entries. Updated first/second and key-threshold estimates to subtract these costs. All 72 tests pass, including 36 cached API chests and 23 distinct captured chest/cost combinations. No authenticated API requests or refresh-budget changes.

# 1.1.1

Moved API estimates into the main Croesus GUI, with a fixed Estimated profit readout for the hovered run or the visible page. Gray now requires a profitable key purchase; purple marks distinguished remaining rewards and overrides green/gray. Matches runs using completion-time windows, floor, party and order, rejecting ambiguity and stale paid-state conflicts. Uses existing cached API responses without additional polling. 63 tests pass.

# 1.1.0

Added optional distinguished chest-preview sounds with repeat suppression. Added authenticated Saved runs browsing from the config and Croesus, with colored rewards, essence, paid/remaining state, distinguished filtering, and best-first/second profit estimates. Unobserved chest costs deliberately use a zero-coin placeholder, shown with `~`; uniquely matched in-game previews supply real costs. Confirmed purchases update cached state. Profile requests are limited to one per five minutes on user opens, with a persistent cooldown, single-flight control and longer error backoff. Kismet work remains deferred.

# 1.0.1

Added item-name colors throughout pricing and tracker screens using Good Mod's catalog. Styled ultimate enchantments and shiny variants, preserved colored text when clipping rows, and added captured chest colors to purchase history and tracking messages. Colored known names in missing-price details and used observed colors for newly discovered rewards. 46 tests pass.

# 1.0.0

Centered menus and moved the minimum-profit field onto the home screen. Chest labels retain their actual item-name colors; single-chest profit displays only its number. Tracker now has separate Profit, Chests, and Keys blocks, with no Unpriced block. Normalized capitalization and removed the capture button while retaining diagnostic commands. Registered `/badmod` through Fabric's client command API for tab completion. All 44 automated tests pass, including command dispatch and completion.

# 0.2.2 alpha

Compact config controls; single `bad mod` heading; `pricing` menu label. Removed Add Item ID controls, price-feed counts and item-list price suffixes. Removed global Bazaar pricing; each item defaults to insta-sell and can toggle to sell offer. Split `misc`, `books`, and `ults`, with dungeon essence in misc. Single-chest profit is plain text immediately above the GUI; run panel heading is `profit`. Regression coverage for the supplied Infinite Quiver VI and Bank I NBT and the matching Wood chest's 50 Undead / 29 Wither Essence.

# 0.2.1 alpha

Tooltips render in front of the profit overlay; ordering fixed via Fabric's before-tooltip foreground event. Dark translucent theme and custom gray buttons. Automatic setting saves; Enter/focus loss/close commit text, toggles save immediately. Removed manual refresh, market override, editable tax controls, Save buttons and explanatory UI blurbs. Fixed user-specified fees and ignores old tax overrides. Price retention limited to dungeon catalog/configured items; unrelated auction entries skipped before NBT decoding.

Items with empty buy order books have an insta-sell value of 0; missing/stale data remains unknown.

# 0.2.0 alpha

Initial playable profit overlays, custom pricing, distinguished controls, live public market data and purchase-confirmed persistent loot/profit tracking.
