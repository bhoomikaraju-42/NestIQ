# NestIQ — Changelog

## Hardening & deployment pass (latest)

### 🔐 Security
- **Roles now work.** The JWT carries the user's role and the filter loads it (previously every user had *no* authorities, and `/admin/**` only required "logged in" — any user could promote themselves to ADMIN). `/admin/**` is ADMIN-only; booking management and owner replies are OWNER/ADMIN-only (URL rules + `@PreAuthorize`).
- **Password hash no longer leaks** from `/users/me` and `/admin/users` (`@JsonIgnore`, excluded from `toString`).
- **Real user ids** instead of the hardcoded `1L` in bookings, reviews and owner replies. Users can only view/cancel their own bookings; admins cannot change their own role.
- **Typed tokens:** refresh tokens are rejected as access tokens; secrets shorter than 32 characters stop the app at startup.
- **Demo accounts only when `app.seed.demo-users=true`** (dev/test). Production creates an admin only from `APP_ADMIN_EMAIL/PASSWORD`. Registration minimum password raised to 8.
- **CORS** is an explicit allow-list (no `*` fallback, removed all `@CrossOrigin("*")`). Actuator is health/info only; Swagger and H2 console are off in production.
- Anonymous access to protected URLs now returns **401**; deactivated users can no longer log in.
- The JWT secret now lives only in environment variables. A real-looking value was found in `.idea/workspace.xml` (outside the git repo); treat it as exposed and never reuse it.
- Seed data: all e-mail addresses replaced with `@example.com`.

### 🐞 Bug fixes
- Correct HTTP statuses (400/401/403/404/409/422/500) instead of "everything is 400"; unknown paths return 404 instead of 500.
- Booking workflow: strict status transitions, no room-count inflation on double-cancel, rooms released on REJECTED too (never above capacity), row locking to prevent overselling, date validation.
- Reviews: input validation (rating 1–5, lengths), one review per user per hostel, null-safe "helpful" counter.
- Hostel search: page size capped at 50, negative pages clamped; nearby search validates coordinates/radius and no longer fails on `acos` rounding; rating breakdown uses **all** reviews (was the top 5 only); deactivated listings are hidden.
- Admin hostel create/update no longer return entities that recurse in JSON, and updates can no longer wipe rating/verified/active fields.
- Profile update returns 400 (not a crash) for wrong value types; wishlist rejects unknown hostel ids.
- `AuthResponse.tokenType` default now applied by the builder.

### ☁️ Deployment
- Replaced Redis with in-memory **Caffeine** cache (Redis cache failed because DTOs were not `Serializable`); removed unused Redis, Mail, WebSocket and MapStruct dependencies.
- Production profile: `PORT` support, Hikari pool tuned for free databases, demo SQL never auto-runs.
- Dockerfile uses container-aware memory sizing; docker-compose fixed (frontend is now built and served by nginx, working health check, DB bound to localhost, single password variable); `.env.example` files added.
- `frontend/vercel.json`, `VITE_API_URL` support, GitHub Actions CI, `docs/DEPLOYMENT.md`.

### 🖥️ Frontend
- Expired sessions are detected (401) → stored session cleared → redirect to login with a message.
- Login shows the server's real error (wrong password vs. deactivated vs. server down) instead of always "Invalid email or password".
- `ProtectedRoute` supports roles (Owner/Admin dashboards hidden from other users — UI only, the server enforces it).
- Removed dead code (`utils/session.js`, empty `src/css` file, empty `WishlistController`, stray folders).

### 🧪 Tests
- Fixed `HostelServiceTest` (it mocked a method the service no longer calls).
- New tests: JWT service, booking workflow/room accounting, and a security integration suite (roles, token types, password hash not exposed, duplicate registration, paging cap).

---

## Earlier pass

## 🐞 Critical bugs fixed (these were breaking login & the dev server entirely)

1. **Login/Register never worked (backend)** — `AuthService`'s `AuthenticationManager`
   field was declared but never wired to anything (a manual setter existed that
   nothing ever called). Every single login attempt threw a `NullPointerException`.
   Fixed by injecting `AuthenticationManager` through the constructor with `@Lazy`
   (the standard fix for the Spring Security circular-dependency issue).

2. **The frontend never actually ran with React support** — `vite.config.js` was
   sitting inside `src/`, where Vite never looks for it. `npm run dev` was silently
   falling back to Vite's zero-config defaults (no React plugin, JSX left
   uncompiled). Moved it to the project root, where Vite expects it, and added
   a dev proxy so the frontend can call `/api/...` directly.

3. **`Login.jsx` imported a stylesheet that didn't exist** (`../styles/login.css`),
   which crashes the whole bundle on import. Created it with real, polished styling.

4. **`Login.jsx`/`Register.jsx` called functions that didn't exist** in
   `authService.js` (`loginUser`/`registerUser` vs. the only exported `login`
   function) — rewrote the service layer so names and shapes match everywhere.

5. **Two competing frontends** — a legacy static `login.html` / `register.html` /
   `hostel.html` (vanilla JS demo) sat alongside the real React app and were
   never wired into Vite's routing, causing confusing/broken navigation. Removed
   them; the React SPA (with React Router) is now the single source of truth.

6. **`components/AIRecommendation` import pointed at a file that didn't exist**
   (it was in `pages/` instead) — moved it to the correct location.

7. **Profile always showed user #1** — `UserController` hardcoded `findById(1L)`
   instead of resolving the logged-in user, so every account saw the same
   profile. Now resolves the real user from the JWT.

## 🎨 Styling & UX

- New shared design system (`src/styles/theme.css`) — teal/amber palette, Syne +
  DM Sans fonts — applied globally.
- Fully restyled Login & Register pages: floating labels, icons, inline
  validation, password visibility toggle, loading spinner, error/success
  banners, "back to home" link, demo account hint.
- Fixed `Navbar` and `Footer` links, which all pointed at `/` regardless of
  label ("Hostels", "AI Recommendations", "Contact" all did nothing). They now
  route to real pages/sections.

## 🧭 Navigation / pages completed

- `/` — Home (hero, search, filters, AI recommendation banner, results grid)
- `/hostels` — dedicated browse page (supports `?query=` and `?type=`)
- `/hostel/:id` — hostel details page (facilities, room types, nearby places,
  reviews, enquire action)
- `/login`, `/register`
- `/profile` (protected) — view/edit profile, logout
- `/dashboard/student`, `/dashboard/owner`, `/dashboard/admin` (protected)
- Catch-all `*` → friendly 404 page instead of a blank screen

## 🏠 Hostel data

- Added **67 new hostels/PGs** across Bengaluru, bringing the total to
  **72 listings across 12 areas** (6 each): Koramangala, Indiranagar,
  HSR Layout, Whitefield, BTM Layout, Marathahalli, Electronic City,
  Jayanagar, Malleshwaram, JP Nagar, Bellandur, Banashankari.
- Each new hostel includes realistic pricing, ratings, facilities, room
  types, and nearby places (metro/hospital/market) — not just bare rows.

## Round 2 — realism, scale, and UI fixes

### 🏙️ Massive data expansion
- Bengaluru grew from 12 → **18 areas** (added Yelahanka, Hebbal, Vijayanagar,
  Rajajinagar, Sarjapur Road, RT Nagar), 108 hostels total.
- Added **6 metro cities** (Mumbai, Delhi, Chennai, Hyderabad, Kolkata, Pune),
  3 areas each, 6 hostels per area = 108 listings.
- Added **5 more Indian cities** (Jaipur, Ahmedabad, Lucknow, Chandigarh,
  Kochi), 2 areas each = 60 listings.
- **Total: 282 hostels/PGs across 18 cities**, all searchable via the
  existing city/locality search.

### 🖼️ Fixed "every listing shows the same photo"
Root cause: the `hostel_images` table was completely empty for *every*
hostel (old and new) — the frontend was silently falling back to one
hardcoded Unsplash URL every time. Backfilled 3 real, distinct photos
(exterior + room + dorm/lounge) for all 282 hostels, assigned deterministically
per hostel ID from a curated pool so nearby listings don't repeat the same
combo. Also added `onError` fallbacks on every `<img>` so a single broken
link can never blank out a card again.

### 🏠 Home page no longer dumps every listing on load
Home is now a landing page: hero + search box + "Browse by City" chips
(populated live from the backend) + "Popular Areas in Bengaluru" chips.
Picking any of them navigates to `/hostels?query=...`, where results
actually load. Nothing loads or renders on `/` until you search.

### 🎛️ Filter panel fixed (min/max was overflowing off-screen)
The filter box had zero layout CSS — inputs just overflowed past the
container on smaller screens. Rebuilt as a responsive CSS grid with proper
labels, and added **City** and **Type** dropdowns (previously only
gender + price existed).

---

## Amenity + sharing-type search filters (this pass)

The `Filter` UI previously only covered City/Type/Gender/Price — amenity and
sharing-type checkboxes had no backend support at all. Implemented properly
rather than cosmetically:

**Backend**
- `HostelSpecifications.java` (new) — a `Specification<Hostel>` builder.
  Amenities like WiFi/Laundry/Parking/Security/Power Backup/Furnished are
  matched with `EXISTS` subqueries against the free-text `facilities` list
  (keyword-matched, since the seed data uses inconsistent strings like
  "High-Speed WiFi" / "Free WiFi" / "WiFi"). **AC** and **Attached Bathroom**
  instead check the structured `room_types.has_ac` / `has_attached_bathroom`
  booleans, which are reliable. **Sharing type** checks
  `room_types.category` directly.
- `HostelService.searchHostels` now builds a `Specification` from whichever
  filters were actually supplied, replacing the old fixed-shape
  `advancedSearch` JPQL query (still present in `HostelRepository`, unused —
  left in place rather than deleted since nothing else references removing
  it and it's harmless).
- `SearchRequest` gained `amenities: List<String>` and `sharingType: String`.
- `HostelController /hostels/search` now also accepts `verifiedOnly`,
  `foodIncluded`, `metroNearby`, `coWorkingSpace`, `amenities` (repeatable
  query param), and `sharingType` — the first four existed on `SearchRequest`
  already but were never wired to the controller, so they were silently
  ignored before this.

**Frontend**
- `Filter.jsx` — added a "Sharing Type" dropdown and an "Amenities" chip
  multi-select (WiFi, AC, Laundry, Parking, Attached Bathroom, Power Backup,
  Security, Furnished), styled in `filter.css`.
- `hostelService.js` `getHostels()` — passes the new fields through to the
  query string (`amenities` appended once per selected value).
- `HostelList.jsx` `DEFAULT_FILTERS` — includes `sharingType`/`amenities` so
  Reset actually clears them.

**Known limitation:** amenity keyword matching is substring-based against
free-text data, so it can occasionally over/under-match on unusual facility
phrasing outside the ~10 keyword patterns already seen in the seed data.

---

## Distance display + sort-by-nearest (this pass)

The Haversine `/hostels/nearby` endpoint existed and filtered correctly, but
nothing in the UI ever showed *how far* a result was, and results were
ordered by rating rather than distance.

**Backend**
- `HostelSummaryResponse` gained `distanceKm` (Double, only populated by the
  nearby endpoint — `null`/absent elsewhere, so it doesn't affect the normal
  search response shape).
- `HostelService.getNearbyHostels` now computes the same Haversine distance
  in Java for each matched hostel (the native SQL query filters by radius
  but doesn't return the distance value itself), attaches it to the DTO, and
  sorts the list nearest-first instead of by rating.

**Frontend**
- `HostelCard.jsx` — shows "· 450 m away" / "· 2.3 km away" next to the
  locality line whenever `distanceKm` is present on the hostel (i.e. only
  on the "Hostels Near You" results), styled in `hostelcard.css`.

No new endpoints, no schema changes — this only enriches the existing
`/hostels/nearby` response.

---

## Details page: surfaced data that was already computed but never shown (this pass)

Before touching any visual styling, checked what `HostelDetailResponse` actually
sends vs. what `HostelDetails.jsx` renders. Three fields were computed by the
backend on every request and silently dropped by the frontend:

- **`securityDeposit`** — now shown under the monthly rent as
  "+ ₹X refundable deposit".
- **`ratingBreakdown`** — the backend already computes the 5★–1★
  distribution and per-category averages (cleanliness, food, security,
  wifi, staff, value-for-money) from real reviews; added a "Rating
  Breakdown" section (bar chart + category list) between Owner Details and
  Recent Reviews to actually show it.
- **`virtualTourUrl`** — now rendered as a link in the price box when a
  hostel has one set.

Deliberately did **not** do a full visual overhaul here: `theme.css` already
has an intentional, non-templated design system (Deep Teal / Warm Amber /
Chalk palette, Plus Jakarta Sans + Inter) from the prior session, and the
details/card layout already covers gallery, badges, facilities, rules, room
types, nearby places, and login-gated owner contact well. Redoing that would
have been a cosmetic rewrite for its own sake rather than a real gap — so
this pass fixed the actual gap (unused backend data) instead.

Files touched: `pages/HostelDetails.jsx`, `styles/hosteldetails.css`. No
backend or schema changes — all three fields already existed on the DTO.

---

## Homepage rebuild + real wishlist wiring (this pass)

Per an explicit redesign brief: rebuilt the homepage content (kept the
existing component/routing/API structure per that brief's own instruction
not to duplicate working code) and fixed a real functionality gap found
while doing it.

**Homepage (`pages/Home.jsx`, `styles/home.css`)**
- Hero: new headline/subtext, added a Budget dropdown next to the search
  box (wired to `minPrice`/`maxPrice` on `/hostels`).
- **Popular Locations** — real image + real PG count per locality, both
  pulled from the existing search endpoint (`getHostels({query: area,
  size: 1})` → `totalElements` + first result's `thumbnailUrl`). No
  invented numbers, no stock photos unrelated to actual listings — a
  locality only appears if it actually has hostels in the database.
  Sits above the existing "Browse by City" / "Popular Areas" chip grids,
  which were kept as-is since they're still useful for the long tail.
- **Why Choose NestIQ** — added (Verified Listings / Smart Search / Secure
  / Easy Booking), static content, existing design tokens.
- **Recommended For You** — this used to be `AIRecommendation.jsx`, a
  static text box with no real data. The backend's
  `/hostels/recommendations` endpoint (`getRecommendations()` in
  `hostelService.js`) already existed and was never called from anywhere.
  Replaced the text box with real `HostelCard`s from that endpoint.
  Deleted `AIRecommendation.jsx` and `styles/ai.css` (orphaned once
  nothing referenced them — confirmed via grep before removing).

**Wishlist — found while building this, fixed because it was a real gap**
`UserController` already had working `/users/me/saved` GET/POST/DELETE
endpoints, and `userService.js` already had `getSavedHostels` /
`saveHostel` / `unsaveHostel` wrappers — but nothing in the UI ever called
them, so the "Heart/Favorite" requirement had zero working path end to end.
- `context/WishlistContext.jsx` (new) — shared saved-IDs state, optimistic
  toggle with rollback on failure, mirrors the existing `CompareContext`
  pattern. Registered in `App.jsx`.
- `components/HostelCard.jsx` — heart icon on every card; opens the
  existing login modal (`AuthModalContext`) if signed out, same pattern
  `HostelDetails.jsx` already uses for owner contact.
- `pages/Profile.jsx` — new "Saved PGs & Hostels" section, fetches saved
  IDs then hydrates each via `getHostelById` and renders real `HostelCard`s
  (adapts the detail-response shape to the summary shape the card expects).

**Verified for real, not just by reading:** ran `npm install && npm run
build` in this sandbox — clean build, 88 modules, no errors — and
cross-checked every service function I called (`getRecommendations`,
`getHostelById`, wishlist endpoints) against its actual export and the
backend DTO shape rather than assuming names/signatures.

**Not done in this pass** (still open from the redesign brief): split-screen
Login/Register pages, a converted filter *sidebar* (current `Filter` is a
top bar, not a sidebar), and a Profile "dashboard" restructure beyond the
new saved-PGs section. Flagging these rather than silently skipping them.

---

## India-wide correctness pass — real bugs found and fixed (this pass)

Went through the full 48-point brief as a bug list against the actual
code, not a rewrite brief. Verified real seed-data coverage first
(`grep` against `data.sql`): **Bengaluru 228 listings, Mumbai 20, Delhi 20,
Pune 19, Hyderabad 19, Kolkata 18, Chennai 18, Lucknow/Kochi/Jaipur/
Chandigarh/Ahmedabad 12 each** — 12 real cities, heavily Bengaluru-skewed.
That imbalance is data, not something a frontend pass can fix, but several
things in the previous UI made it *look* more Bengaluru-only than the data
actually is.

**Confirmed already working (no changes needed):**
- Amenity filters (WiFi/AC/Laundry/etc.) — traced `Filter.jsx` →
  `hostelService.js` → `HostelController` → `HostelSpecifications` end to
  end; they were already wired correctly from the earlier pass. Added a
  node-run self-test of the query-string builder to confirm the exact
  request shape for a combined search (city + 3 amenities + budget +
  gender + sharing type all present and AND-combined correctly).
- Budget, room/sharing type, and gender filters — already functional.
- City/locality search is already free-text against `city`, `locality`,
  `address`, and `name` — never hardcoded to Bengaluru.

**Real bugs found and fixed:**
- **"Clear All" was wiping the active city/search**, not just the filters
  — contradicted the brief's own spec ("Hyderabad + Wi-Fi + AC" → Clear
  should give back "Hyderabad", not reset to nothing). `HostelList.jsx`
  reset now keeps `city`/`query`/`type` and only clears
  amenities/budget/gender/sharing/food.
- **Homepage "Recommended For You" was hardcoded to call the
  recommendations API with `"Bengaluru"`** regardless of what the person
  was looking at — a literal violation of "never default to Bangalore".
  Removed it from the homepage entirely (recommendations require *a*
  city, and showing one before any search means picking one — there's no
  honest way to keep it pre-search). Re-added as **"Recommended in
  {city}"** on the results page instead, and *only* when the search
  resolves to a real backend city (checked against `getAllCities()`) —
  a locality search like "Koramangala" won't trigger it, since
  `getAiRecommendations` filters by an exact city column and a fabricated
  locality match would be dishonest.
- **"Popular Locations" only ever showed Bengaluru areas**
  (Koramangala/HSR/Electronic City/...), which was the main thing making
  the site feel Bengaluru-only. Replaced with one verified real locality
  per major city — Koramangala (Bengaluru), Andheri (Mumbai), Hauz Khas
  (Delhi), Hinjewadi (Pune), Gachibowli (Hyderabad), Velachery (Chennai)
  — each spot-checked against `data.sql` before use, not guessed. The old
  Bengaluru area list is kept, relabeled "More Areas in Bengaluru", and
  moved below the multi-city sections instead of being deleted (Bengaluru
  legitimately has the deepest catalog, so drill-down there is still
  useful — it just shouldn't be presented as if it were the whole site).
- **Trust-strip stats were partly fabricated** — "500+ verified stays"
  (actual count is ~402) and a "4.5★" average rating with no source.
  Replaced with a live count fetched via `getHostels({size:1})
  .totalElements`, and dropped the unverifiable rating stat rather than
  invent a number for it.
- **Missing filters that had real backend data but no UI**: added Food
  (uses the existing `foodIncluded` field), CCTV, Housekeeping, and Study
  Area amenity chips — `data.sql` was checked for each keyword's actual
  presence (`housekeeping`: 6 hits, `study area`/`study room`: 47 hits)
  before adding, and `HostelSpecifications` extended with matching
  `EXISTS` subqueries.
- **Empty states didn't distinguish "wrong city" from "filters too
  narrow"** — now shows "No PGs match your selected filters" +
  Clear Filters button when filters are active, vs. "No PGs found in
  {city}" + try-another-city/locality/budget tips when the base search
  itself has zero results.
- Hero copy updated to "Anywhere in India" messaging; added "Explore
  Popular Cities" (real, from `getAllCities()`) as the first discovery
  section, ahead of any Bengaluru-specific content; added "Browse by
  Accommodation Type" (PG/Hostel/Co-Living/Student/Working Professional —
  reuses the existing `type` filter, no new backend field) and a static
  "How NestIQ Works" section.
- Gender filter labels changed from raw enum values (Male/Female/Mixed)
  to how a PG site actually phrases it (Girls/Boys/Unisex) — same enum
  values underneath, `MALE`/`FEMALE`/`MIXED`.

**Explicitly NOT implemented (no backend field exists — not guessed):**
"Preferred For: Students / Working Professionals" as a *separate* filter.
`Hostel.type` already has `STUDENT_RESIDENCE` and `WORKING_PROFESSIONAL`
values, so this is already reachable via the existing Type filter/the new
"Browse by Accommodation Type" section — building a second, parallel
field for the same distinction would be duplicate, fake-looking filtering.

**Known remaining gap, not fixed this pass:** `SearchBar.jsx` (the compact
search bar shown above the filter panel on the results page) keeps its
own local text state that doesn't sync with the URL-derived query — so
after landing on `/hostels?query=Hyderabad` from the homepage, that bar
shows empty even though a Hyderabad search is active. Not one of the 48
listed behaviors, flagging it rather than silently leaving it unmentioned.

**Verification actually performed:**
- `npm install && npm run build` — clean, 88 modules, no errors (Vite
  5.4.21, run in this environment, not assumed).
- Query-string builder self-test (Node, shown above) for a combined
  city+amenities+budget+gender+sharing-type search — confirmed correct
  param names and AND-semantics (repeated `amenities=` params).
- `data.sql` grepped directly for real city/locality names and amenity
  keyword counts before using any of them in code — nothing above is
  guessed.
- **Not verified in this pass:** actual runtime behavior against a live
  backend, or `mvn compile`/`mvn spring-boot:run` — this sandbox has no
  route to Maven Central, so the Java side compiles by careful manual
  review (as in earlier passes) rather than a real build. Please run
  `mvn spring-boot:run` + `npm run dev` locally and click through the
  scenarios in section 44 of the brief before relying on this for a demo.

---

## Bug: amenity chips visually indistinguishable from selected (found via screenshot)

Reported with a screenshot showing every amenity chip rendered the same
solid teal, with "Furnished" only looking darker — that turned out to be
a hover-state artifact, not an active-selection indicator.

**Root cause:** `.filter-box button` in `filter.css` targeted every
`<button>` inside the filter panel, not just Apply/Reset. At 0-1-1 CSS
specificity it beat `.amenity-chip`'s 0-1-0 and came later in the
file, so it silently overrode the intended unselected (light/chalk)
style with the same teal used for `.active` — making every chip look
selected regardless of actual state. The click handler and filter logic
underneath were never broken; only the visual feedback was.

**Fix:** scoped the rule to `.filter-actions button` (Apply/Reset only,
its actual intended target) instead of every button in `.filter-box`.
Amenity chips now correctly default to the light/unselected style and
only turn teal via `.amenity-chip.active` when actually toggled on.

File touched: `styles/filter.css`. Verified with `npm run build` —
clean, no errors.

---

## Real bug fixes from user click-testing (this pass)

The person tested the running app (screenshot attached) and reported the
amenity chips didn't visibly select. Investigated properly rather than
re-asserting the earlier claim.

**What I found:** the current on-disk CSS (`filter.css`) already scopes
`.filter-actions button` separately from a broader `.filter-box button`
rule, with a comment describing exactly this bug and fix — meaning this
was very likely already fixed in an earlier part of this same session
before the zip was repackaged. I could not fully reconcile that against
the screenshot (possible stale build/cache on the person's machine), so
rather than argue about which zip they tested, I hardened it further:

- `Filter.jsx` — selected chips now show a **✓ prefix in the label text**
  itself (`✓ Wi-Fi`, `✓ Food`, etc.), not just a color change. This makes
  the selected state unmistakable independent of any CSS caching or
  cascade issue, and matches what was literally asked for.
- Confirmed via specificity analysis (documented inline) that no rule
  currently overrides `.amenity-chip.active`.
- **Honest limitation:** this sandbox cannot run a headless browser
  (`puppeteer`'s Chrome download is blocked — `storage.googleapis.com`
  returns 403, confirmed by actually trying it) and cannot start the
  Spring Boot backend (no Maven Central access). So this could not be
  pixel-verified end-to-end here. The logic was verified by tracing
  state updates and CSS specificity by hand, and the zip below is freshly
  rebuilt so staleness is ruled out as a variable. Please hard-refresh /
  re-run `npm run dev` fresh and confirm.

**Real, confirmed bug fixed — city/locality equivalence:**
"Bangalore" typed by a user was being searched literally, but the seed
data stores the city as `"Bengaluru"` — so `city=Bangalore` matched
nothing. This is a real alias, not a typo, so it's resolved on the
backend (`HostelService.resolveCityAlias`) before the search runs:
Bangalore→Bengaluru, Bombay→Mumbai, Calcutta→Kolkata, Madras→Chennai,
Cochin→Kochi, New Delhi→Delhi. Case-insensitive, partial (`LIKE %...%`)
matching against city/locality/address/name was already correct and
already backend-side (not frontend-lowercased) — confirmed by re-reading
`HostelSpecifications.textMatches`, unchanged.

**New: "Did you mean?" suggestion for actual misspellings** (distinct
from the alias case above — this is for genuine typos like "Banglore"/
"Hydrabad"). Implemented client-side in `HostelList.jsx` using Levenshtein
distance against the real `getAllCities()` list *plus* the same alias
names, since a typo of "Bangalore" is far closer to "Bangalore" than to
the DB's "Bengaluru" — checking only canonical names was missing the
single most common case. **Self-tested in Node** (not just written and
assumed) against: Banglore→Bengaluru ✓, Benglore→Bengaluru ✓,
Hydrabad→Hyderabad ✓, Chenai→Chennai ✓, Puneee→Pune ✓,
xyzabcdef→no suggestion ✓, koramangala→no suggestion ✓ (a real locality
shouldn't trigger a city suggestion). Only ever offers a clickable
suggestion — never silently substitutes or falls back to unrelated
results.

**Confirmed already correct, no change needed:**
- Apply Filters preserves the active city/query — traced `onApply` and
  `handleSearch`, both spread over the existing `filters` object.
- Clear All preserves city/query (fixed in the previous pass, re-verified
  here).
- No random-Bangalore-fallback exists anywhere in the search path for
  unmatched queries — confirmed by reading `HostelSpecifications`, there
  is no default/fallback city.

**Images — could not responsibly fix in this pass.** Checked: this
sandbox's `bash_tool` has no network route to any image CDN
(`images.pexels.com`, `images.unsplash.com` — both return
`host_not_allowed`), so existing photo URLs can't be fetched and
inspected here, and `image_search` results are individual third-party
business pages (other real PG operators' own listing photos) — hotlinking
those into NestIQ's data would misrepresent an unrelated business's
property as a NestIQ listing, which is worse than the current problem.
The existing images are genuine Pexels stock photos (not AI-generated —
verified by domain), reused ~29x across ~402 listings; the "looks
AI-generated" impression is a real, fair complaint about *style*
(over-staged, generic real-estate photography) rather than the images
literally being synthetic. Fixing this properly needs either Pexels/
Unsplash API access with a real key, or actual uploaded property photos —
neither is available in this environment. Image fallback-on-error
handling was already in place in `HostelCard.jsx` (checked, unchanged).

**Verification actually performed:** `npm install && npm run build` — 
real, run twice in this environment (once before, once after the
Levenshtein fix), clean both times, 88 modules. Levenshtein "did you
mean" logic self-tested against 10 realistic inputs in Node before being
placed in the component. City-alias map cross-checked against the actual
distinct city values in `data.sql` (Bengaluru/Mumbai/Delhi/Pune/
Hyderabad/Kolkata/Chennai/Lucknow/Kochi/Jaipur/Chandigarh/Ahmedabad).
**Not verified:** live click behavior in a real browser, and backend
compilation/startup — both blocked by this sandbox's network
restrictions, not skipped by choice.
