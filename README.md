# Bad Mod 1.1.4 — Fabric 26.2

Replace the old Bad Mod JAR with `bad-mod-1.1.4.jar` and restart. Requires Fabric Loader 0.20.1+ and Fabric API for 26.2. Open `/badmod`.

## Changes in this version

Fixed the unknown-price failures from capture ...683:
- Auction pages may differ by up to two minutes in their API update timestamps. Every page is still required; stale or inconsistent page sets are rejected without clearing previous prices. Fresh successful AH quotes are cached across restarts, retaining their original expiry.
- Saved API rewards now recognize Giant’s Sword, One For All, Wither Shard, and quantified Power/Apex Dragon shards. Existing cached runs and observed costs migrate locally without a new profile request.
- Known purchases distinguish same-age/same-party runs across a page boundary. Conflicting purchases are rejected, while a lagging API snapshot is still allowed. All 28 visible entries in the supplied populated menus match correctly.

Verified with 84 automated tests and a public-feed check: 66 Bazaar prices, 57 AH prices, and live quotes for all 30 distinct captured reward items. No authenticated API calls were made during this update.


Fixed paginated Croesus recognition: `(1/2) Croesus` and `(2/2) Croesus` now use the same highlights, profit readout, Saved runs shortcut and rate-limited refresh path as the single-page menu. Regression coverage uses the supplied page 1 → page 2 → page 1 capture (28 and 13 runs).

Saved-run and main-Croesus profit estimates now subtract calculated chest costs instead of assuming zero. Cost is the floor/chest base price plus the sum of its reward-specific additions, using all 14 normal/Master Mode loot tables linked from [Dungeon Reward Chest](https://hypixelskyblock.minecraft.wiki/w/Dungeon_Reward_Chest). The bundled tables require no network requests. Spirit Mask and Bonzo Shard were added to the item catalog.

`~` now means a table-calculated cost/profit. A uniquely matched in-game preview supplies the actual cost and takes priority. Standard table costs do not apply temporary event/mayor discounts; the GUI price does. An unfamiliar reward or missing cost table produces Unknown, never a free-chest assumption. Actual chest overlays and purchase tracking still use the cost shown in-game. Kismet functionality remains deferred.

The existing Estimated profit panel shows a hovered run's best first/second purchases or the worthwhile total for the visible page. One-opened runs turn gray only when a key purchase clears your threshold; distinguished remaining rewards override green/gray with purple. Ambiguous or missing run matches remain Unknown.

## Profile API setup and request budget

Put the key in `config/badmod/hypixel-api-key.txt` inside the Minecraft instance, as a single line. The key is read locally and sent only in the API-Key header to `https://api.hypixel.net/v2/skyblock/profiles`. It is not included in logs, caches, capture ZIPs, source ZIPs, or the JAR.

Authenticated refreshes happen only when opening Croesus or Saved runs, with **at most one attempt per five minutes** and one request in flight. The cooldown is written to disk before the request, so restarting does not reset it. HTTP 429 waits at least 15 minutes (longer if Retry-After requires it); HTTP 403 waits 30 minutes. There is no automatic retry loop. Market-price endpoints remain unauthenticated and keep their existing intervals.

Only the selected profile's dungeon treasure data is cached, with costs tied to chest identities and reward contents. Ambiguous matches do not borrow costs. Changes to rewards/reroll state invalidate previously observed costs. This is cache invalidation only, not Kismet tracking.

API reward aliases are covered by the original 8-run/36-chest response and the newer 50-run/288-chest cache. Future unfamiliar rewards stay unknown instead of becoming free items. A cached response can lag in-game changes; the next permitted open-triggered refresh updates it.

## Fixed fees

Bazaar: **1.125%**.

AH: **1,200 coins per listing**, plus:
- 1% listing fee below 10,000,000 coins.
- 2% from 10,000,000 through 100,000,000 coins.
- 2.5% above 100,000,000 coins.
- Up to 1% claim tax above 1,000,000 coins, capped so claim proceeds do not fall below 1,000,000 coins.

Old saved tax/market overrides are ignored and disappear on the next settings save. Each AH reward item is assumed listed separately.

## Controls

`/badmod` opens the centered main menu; edit Minimum profit there. The command supports tab completion. Saved runs opens the API browser; Drop sound toggles distinguished-drop audio.

Pricing → Auction house/Bazaar → floor/Misc/Books/Ults → item: custom price, per-item Bazaar mode, distinguished flag, category. An empty price uses the live feed. Each Bazaar item defaults to insta-sell and has its own sell-offer toggle. Settings accept k/m/b suffixes. Changes autosave; Enter also commits text.

Main Croesus uses green/gray/near-black run-state highlights. Per-run recommendations select the best first and second chest after fees and key value; distinguished purple overrides green. Essence quantities are unchanged. The consumed key follows its configured Bazaar selling mode.

## Tracker and prices

Purchases require a real purchase click plus matching server rewards confirmation. Loot and estimated profit are frozen at that time and saved under `config/badmod/tracker/<account UUID>/`. Old history keeps its original frozen valuation. Settings are in `config/badmod/settings.json`.

Items with no buy orders have an insta-sell value of 0. Sell-offer prices and custom overrides still work normally. Missing/stale API data remains unknown. Bazaar uses top-of-book quotes, refreshed every minute; AH uses Hypixel lowest BIN data, refreshed every five minutes. Only dungeon catalog and previously configured items are retained; Hypixel still supplies bulk auction pages. Tracker history is separated by Minecraft account, not SkyBlock profile.

## Testing / diagnostics

Custom pricing, autosave, book/ultimate-book/essence availability, and main Croesus highlights were confirmed in-game during alpha testing. The table-calculated estimates need in-game confirmation. All 84 tests pass, including cost calculations for all 36 cached API chests and exact agreement with 23 distinct captured chest/cost combinations (including the key-only Wood chest). Tests cover the captured API response, all three supplied main-menu snapshots, ambiguous/missing-run matching, highlight priority, key-adjusted thresholds, cooldown/backoff, observed costs, purchase-state updates, and cache reload. Existing diagnostic commands remain: `/badmod capture start` and `/badmod capture stop`. ZIPs are written to the instance's `badmod-debug` folder; nothing uploads automatically.

Build with JDK 25: `./gradlew build`. `./gradlew marketSmoke` runs an optional live-feed test. UI behavior still requires in-game confirmation. Source/menu references: Good Mod by The Holy Chicken; see NOTICE and LICENSE-GOOD-MOD.

## Continuing development on another computer

Use this project folder as the repository root. See DEVELOPMENT.md for architecture, build commands, decisions and remaining limits. The Gradle wrapper is included. `.gitignore` excludes build output, runtime config/logs/captures and `hypixel-api-key.txt`. Configure the API key separately on each computer.
