# Resume point (Fri 2026-10-16, ~18:00 Kampala)

CnB asked to continue in a new chat. Everything below is in this repo, branch claude/module-drafts-oct11.
Read first: this file, `landing/PROGRESS.json`, `engines/goboda_fare/GoBoda_Fare_Engines_v2.md`.

## Rules in force
- WANO never queries Google, Mapbox or any paid API. Every external API must be free and scale. Go is finished before any other segment.
- Previews only on the wano-preview Worker, never the official domain until everything is in place.
- Shell owns header, bottom nav, FAB, :root. Screen files hold content only. Nav and FAB stay fixed while content scrolls.
- Hardware floor (CnB): design for phones with at least 3 GB RAM (used phones start about 120,000 UGX). Do not cut distinctive features for weaker phones. Cost control comes from implementation (transform/opacity only, no blur, paused when off-screen), not from dropping features.

## Done and pushed (commit 97e3504, 190 tests green across 9 suites)
Fare, payments, reports, ride, admin, market inputs, service, golden vectors, MET Norway weather adapter, gridlock detector, learned rush, event calendar.

## Uncommitted before this save, now committed
- `landing/home/home-screen.html`: first draft of a from-scratch Home screen (radar canvas hero, category wheel, Quattro stack, Go fare slider using the real normal-fare tiers, Ewaffe tiles, Example-only directory). NOT yet viewed or tested.
  Note: the existing `wano-home-landing.html` is the app's Home hub screen (locality pill, categories, trending), not a marketing page.

## Update Sat 2026-10-17 morning
Home screen fixed and previewed (commit cb08539): the draft used undefined tokens (--teal-rgb, --coral as colour), the grid let the wheel stretch the page, folded Quattro cards bled through, hero dimmed at scroll 0. Preview builder: `python3 landing/home/build_preview.py` (real shell chrome). Verified at 400px dark+light: nav/FAB fixed, no overflow, fare tiers, stack, wheel filter. Icons not visible in the sandbox screenshots (fonts blocked), check on phone. Open: dark vs light base, tiles are plain rings (need identity), roulette shows 1 neighbour each side.

## Landing v2 (Sat 2026-10-17 evening) built from the deliberations
Rebuilt from CnB's 8 remarks + top-nav sketch. Files: landing/home/home-screen.html (content), hub-header.css (two-row header, concave arc bottom edge, sun/moon inside search, neon coral active nav), build_preview.py. Sections: edge-to-edge billboard (WANO pushes + Ad slot), reach slider (neighbourhood > parish > town council/sub-county > district > Uganda, map zooms out, 5 neighbour names tick past; always starts at neighbourhood), Hub Stacks orbit (6 stacks, front one largest, tap to open categories), Quattro deck (Faith, Sports, State of Affairs, UID; bounce out, recoil when scrolled past), HEXA (Barter, MealShare, Civic, Free Stuff, News, Classifieds), Fairer Rides (Boda + Cab lines with glyphs, real tiers), business card. All place names are SAMPLE until fed from WANO's own village data. Cab fare beyond 2 km assumed 12,000 + 1,500/km (confirm). Header change is an override layer, not yet promoted into pipeline/shell (hub screens only).

## Landing v3 (Sun 2026-10-18) from CnB's 8 points
Files: landing/home/{home-screen.html, hub-header.css, glyphs.js, search.js, build_preview.py}. Header: fill + mask moved to .hdr-bg, neon coral-teal rim drawn on the same ellipse (the curve looked weak before scroll because the arc exposed a dark billboard overlay behind a near-black header; kept the curve, added the rim). Glyph library glyphs.js: ~150 line glyphs, one per category (WG.missing() lints gaps). Live search (search.js): suggestions, local words (fundi, dawa, boda...), x clear keeps focus, + photo chip (honest "on its way": needs a self-hosted vision model). Hero: cash rain + 100% coin, rider on the road with coins, megaphone ad. Rides: "Hit the Go button at the bottom 2 GO!" and the real Go button pulses while the card is in view. Business: 6 animated moat perk cards, two-lane feed (8 then +4 per scroll, capped at 20 SAMPLES), "List and Run your business / company / Organization here. Literally." statement. Copy to confirm with CnB: perk wording ("Villages count here"), footnote on large one-off deals fee, "Start listing". Open: promote header + glyphs.js + search.js into pipeline/shell on his OK.

## Landing v4 (Sun 2026-10-18) after CnB's review of v3
Flat header that sits on the hero (prayer-app reference), turns solid on scroll; content sits on a rounded-top sheet; floating nav; active nav is white neon. Concave arc and rim removed. Search is Alibaba-style (rolling hint, bold-remainder completions, fill arrows, recent), camera without plus. Moats are one horizontal carousel; closing card minimal (no Acholi line). Hero calmer (one accent, fewer coins). Slider uses Chakra Petch with glow. Fairer Rides curves smoothed and flatter. Faith glyph: mosque in front, church behind. Go glyphs: boda = Material electric_moped, cab = local_taxi, loaded from a one-icon Google font subset (icon_names), drawn fallback if the font cannot load. WG glyphs now <symbol>/<use> sprite. Weight work: sprite icons, lazy map, off-screen animation pause, content-visibility on feed cards, no continuous conic spins. Verify on phone: FAB glyph (font cannot load in the sandbox). Next: Go module needs to feel livelier (CnB).

## Landing v5 (Sun 2026-10-18) after CnB's 11 remarks
Go button restored to the shell's exact FAB (72px, spinning ring, pulsing glyph, hold speeds ring, coral spin on tab change); cause of the shrunken glyph was the screen's small-glyph `.gm` CSS leaking onto it. The stray glyphs under the chart badges were `.fr-chart svg{display:block}` showing the fallback icon. Fixes: solid high-contrast search bar per theme; Figtree + weight 500 + stronger ink tokens (shell body is weight 300 with 32-55% ink; MTN's own font is proprietary, Figtree is the nearest free); chip lists on strict 2/3-col grids (hub panel and Quattro); Quattro container now grows to fit the open card (UID overlap); (i) buttons hide small print (reach, fares); neighbourhood chip row hidden at level 0; business type capsules filter the feed; moats auto-swipe with dots; fare lines drawn on a gentle power scale (monotone cubic) with dots and real fares at both ends (true fares are straight past 2 km, drawn height is eased, labelled values are exact); live ticker (SAMPLE items, shuffled).
Not done: upload to wano-preview and Go connection (no Cloudflare credentials in this session, Go screen zips not in the repo checkout).

## Landing v6 (Sun 2026-10-18 evening)
Go button = the GoBoda module's FAB v2 verbatim (Go/001-pickup.html: 74px ring, 36px glyph, ring spun by script with a kick on every tap, data-state orange/green/red/success with badge, hold ring, tap/hold/swipe). Fare lines thin with a travelling pulse. Light theme now covers the billboard and radar. Hub orbit: tilted, glass wrappers, smaller icons; categories roll out as larger glyph cards under the front hub. Neighbourhood map redrawn as one street plan (grid, avenues, parks, river). All "sample" wording removed from the UI (data stays placeholder in code). Font: system UI stack (Roboto/SF) at 400/700 as the AliExpress look; slider keeps Chakra Petch.
Next: connect Home to WANO's own locality database on Cloudflare (D1); Go segment connection; Go looks.

## Landing v10 (Oct 20)
- Poppins app-wide (`--ff` in hub-header.css; logo untouched), MDI light glyph set (glyphs.js, thinning `E`), original solid Go moped/cab, coins only on the Fairer Rides title mark, hug figures removed.
- Header: WAN letters slide off, village name scales to near WAN size (`--lS`, tracking .12em), pin lands on its right with a pop (`--pdx/--pdy/--pS`, set by `fitHdr()` in build_preview.py).
- Reach rail is manual only and styled like the Fairer Rides Go prompt; HEXA and "Why run" keep auto reveal/recoil.
- Blocked: Cloudflare token + account ID (wano-preview, D1), D1 name/schema, Go screen source.

## Landing v8 (Oct 19)
Header: WAN letters fade on scroll and the pin (favicon) glides to the right of the village name (spaced caps, coral lines/dot; "Kira" dropped), back on scroll up. Orbit: 10 folder hubs (front one opens, sword-glint + twinkle), tabbed category folders, intro "Everything you'll ever need.". Billboard: rent ad reworded, animated figures hugging cash (business bundles, rider sack). Ticker: one fixed capsule, gentle drift. Reach/HEXA/business perks auto open near the upper screen and recoil once well past; Quattro and Fairer Rides never fold. Reach card keeps constant height (map window shrinks for coverage names). Fairer Rides: GoBoda/GoCab with own moped/cab glyphs + coins. QR sheet lists everything pending (WANO_PENDING stub; code carries one handle only). Quattro copy purged of "approval" language. Weights lightened (500 titles/pills).

## Landing v7 (Oct 19)
- Type: system-ui first (AliExpress draws in the phone's own UI font; his Samsung screenshot showed SamsungOne, not Roboto). Weights 400 / 500 / 600, 700 only for prices. Slider keeps Chakra Petch (his exception). Go screens and shell still use Inter / Space Grotesk until the font rule is promoted into pipeline/shell.
- Hub orbit: wider (fits the phone), tilted, front hub zooms; the open hub is a glow that fades down out of the front icon (no box, no border); categories are small Hexa-style cards that roll out from the centre.
- Billboard: new slide "Get your digital version of your business, Only better!" with a swinging "from 1,200/- per day" sign (Base rent is 1,200 UGX/day per General Rules / Context Brief). Fine print: rent only, no cut of sales; large one-off deals may carry a service fee.
- Fairer Rides: one trip, one fare. Arc route (up, over, down), one ride type at a time (Boda / Cab), no comparison wording.
- QR (qr.js + qrlib.js): double phone shake or the header QR button opens a sheet. Landing scope = Pay at the till / Collect an order (GoErrand, GoList runner or shopper at the shop). Relay scope (WanoQR.setScope("relay")) = GoRelay handoffs. The code is drawn on the phone from a short-lived token (60 s) minted by WANO's Worker; never an amount, never a stored image. Preview provider is a stub: set WanoQR.provider. Encoder is vendored (Kazuhiko Arase, MIT), no outside QR service. Shake detector tested on synthetic motion (double shake fires; single, walking, continuous rattle do not). iOS needs a tap for motion permission (header button does it). Risk: a boda ride can still mimic a double shake; add the Settings toggle (localStorage wano.shake=off honoured).
- Condensing: Reach, Quattro, HEXA, Fairer Rides and Why-run-your-business fold into one-line rails once scrolled past (page ~22% shorter in test); tap a rail or the little arrow to open or fold.
- Header: search bar glow was being sliced flat by its row (overflow); fixed. Locality pill white text glow removed. On narrow phones the wordmark steps aside when scrolled so the QR button fits.
- Still blocked: real localities database on Cloudflare (needs D1 name/schema + credentials in session), wano-preview upload, Go connection.

## Next steps, in order
1. Build the preview wrapper (faux shell: header, 5-col bottom nav, 72px FAB) as `landing/home/home-preview.html`, screenshot at 400px with Playwright (Chromium is installed), fix what shows, then publish as an Artifact and keep the repo copy.
   Open question for CnB: dark base (brand) vs light. Draft is dark-first, light variant via theme tokens.
2. `VillageCentroidLearner` (own-data village coordinates): accept a centroid only when several distinct users agree and spread is small; write to D1 only on novelty (batched) because the free plan allows 100,000 row writes/day including index writes, reset 03:00 Kampala. Tests with the no-paid-API scan. CnB approved this route ("make sure it sticks"); Google bulk geocoding was declined (Google terms B.6.3, 30-day cache limit, and his own no-Google rule).
3. Auth: CnB proposes Google (Gmail) sign-in as primary. Firebase Auth free to 50,000 MAU; phone SMS to Uganda costs $0.15 each via Identity Platform. If SMS login is ever added, cheaper routes found: Yoola SMS UGX 20-35 per SMS (pay by MoMo, shared sender ID free), eSMS Africa UGX 25-35 (sender ID fees UGX 250,000), Africa's Talking page shows no Uganda SMS price (unverified). Use SMS only where needed (riders and operators need a verified phone). Not yet decided.
4. TypeScript port verified against `engines/vectors/fare_vectors.json`, HTTP and D1 adapters (write on novelty), Go screen patches, self-hosted Valhalla router later, Yo and Pegasus when credentials exist.
5. CnB to confirm D1 state after the 03:00 reset.

## Oct 21 (v15)
- Fonts embedded as base64 WOFF (fonts.css): Figtree dominant, Chakra Petch only for KIJJABIJO, slider and numerals (.nm). Google Fonts never loads in the artifact viewer.
- Ghost-light search suggestions and ticker; swift header; slider hierarchy with per-level colours; Uganda map glyph.
- New: WANO Target section (audience-based cross-locality ads, sample data), Insurance + GoRelay billboards, copy edits (compliance perk without naming the tax body), Charity & Fundraisers under Life & Events ("Giving back") with search synonyms.
- Pending: D1 token (needs Workers Scripts Edit + D1 Edit in CLOUDFLARE_API_TOKEN), localities attach, Go wiring and Go looks. Confirm Charity placement with CnB.

## Oct 21 later (v16)
- Lowercase/sentence case everywhere except the header village label; ticker and slider in the suggestion face (Figtree 300/400).
- Fairer Rides title: single note replaces the stacked coins; rider billboard coins removed.
- WANO Target rebuilt: audience wheel, district/sub-county/village wheels, max 5 targets, "Your ad hits N targets". Places are placeholders until D1 localities are attached (swap GEO for a D1 query).
- Oct 22: D1 probe re-run requested after token update.
- Oct 22: landing locates the user (GPS to nearest verified village via geo/cells tiles exported from D1, resolved on-device); header, slider and WANO_HERE use it. Nearest-point matching can mislabel near boundaries: Go must route on raw GPS and use the village only as a label. Export keeps only villages present in village_geo (~64.7k with coordinates).

## Queue as of Oct 22 04:30 (CnB: do not forget deferred items)
1. URGENT: Kawempe shows only 4 villages in the wheel; diagnostic workflow d1-diag pushed (e419bc7), result in reports branch runs/diag-<sha>/diag.log. Suspects: same-name villages collapsed by name within a sub-county bucket; same-name sub-county rows (two "Kawempe Division") not merged; villages living only in localities (parent_id) not read.
2. Assign unlinked villages ("Other villages") to nearest sub-county by coordinates; Go needs village-level accuracy.
3. Embed Material Symbols icons (moped, cab) so the page makes no outside request.
4. Go: wire landing to the wired Go segment (pipeline/wire, dist_wired/go), then refine Go looks to the landing vibe.
5. Deferred earlier: Tailoring (TC) pilot shell (CnB called it a fail for now), convert remaining ~44 modules (prefix collisions, 14 contradictions), behaviour/logic layer, VillageCentroidLearner, auth decision, TS port of fare engine, GoBoda peak-fare spec, Wave 4 modules.
6. App security (CnB, Oct 22): threat model and checklist first, then fixes (token scopes and rotation, Worker endpoint auth and rate limits, QR token minting, headers/CSP, location data consent, RBAC, auth decision).
7. Confirm Charity & Fundraisers placement.

## Handoff to the next chat (Oct 22 09:30 Kampala)
Read first: this file, `_memory/README.md`, then the Go memory files in `_memory/areas/` (wano-go, wano-go-audit, wano-go-screens, wano-goemergency, wano-gorelay, wano-rbac, wano-locked-spec).
- Go is ALREADY BUILT. Two zips in the repo root: `WANO_Go_RolePatch_v1.zip` (107 Go screens + go-sheet + GoEmergency + role screens FLT-01..11 fleet owner, STG-01..03 stage, ORG-01..06 organisation) and `WANO_GoRelay_Consolidated_v2.zip` (135 GoRelay screens). Already wired by `pipeline/wire/` (242 screens) and deployed to wano-preview. Do not rebuild or re-derive Go. CnB said so twice; the miss on Oct 22 was mine (only one zip opened).
- Roles supplement (Oct 8 audit, `wano-go-audit.md`): not yet built from that map: PKG (8), CGO (3), RUN-02, operator patches (BOD, CAB, HIT, MAT, HVY, BUS, FRT, CHR, WTR, CWT), GE patches (GA, GT, GM), admin tabs, portals, TLK/OFF/ONB. GoRelay v2 may already cover PKG/CGO: check before building.
- "Go redesign" = restyle the existing screens through wire patches (P4 shared CSS, `pipeline/shell`), not new screens. Constraints from memory: `electric_moped` Material Symbols glyph is a locked asset, never redrawn (embed the font subset, do not swap to SVG); every screen keeps back row + fixed nav + FAB; dual light/dark theme; real prices are admin-adjustable defaults; segment-handed-off rule ("do not go back") means CnB must approve any look change, so show a preview first. Earlier note that Go should not copy the landing vs later "refine Go looks to the landing vibe": ask CnB which one governs before touching styles.
- Go routes on raw GPS; the village is a label only.
- D1 daily quota resets 03:00 Kampala (00:00 UTC). After the next push, read `runs/<fullsha>/deploy.log` on the `reports` branch ("== geo ==", Kawempe bucket lines) once; no polling loops, no OFFSET scans, no diagnostic reruns before that.
- Artifact is at v16; v17 (chip fix) is only in the repo and preview.
