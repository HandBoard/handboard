# HandBoard — Backlog

Goal: a best-in-class, insanely detailed, feature-rich Android launcher for tablets, phones and
foldables — themeable, with a crisp retro-bitmap default. Built/tested in engineer↔designer loops,
every feature finished to a super-senior product-designer bar. Shipped in bolts via git + releases.

## ✅ Done
- Layout engine (verified vectors + 446,988-combination overflow sweep)
- Bitmap art renderer + glyph set (MIT) + flat-quantised fallback for other apps
- Home grid, dithered gradient wallpaper (day/night), stepped corners/bevels
- Dock rail: all pins, scaled, drag-manageable (pin/unpin); dock apps not repeated in grid
- Folders (drag-to-create, recessed preview tile, folder window + rename)
- All-apps index + live search; long-press menu (Open/Pin/Rename/Hide/App info/Uninstall + app shortcuts)
- Hide apps + manager; rename app (custom label); press-invert + haptic; spring paging; launch-zoom
- Night mode (follow-system/on/off); Settings window; backup/restore; layout/order persistence
- Notification badges (listener) + on/off; live Clock (pixel hands) + today's Calendar
- Widgets: real AppWidgetHost hosting + widget panel (add/remove)
- Edit-mode undo (snapshot + snackbar)
- Theme engine foundation: Classic / Midnight / Paper + picker; OFL font (Silkscreen)

## 🎨 Theme engine (headline)
- [ ] Custom theme editor (palette, font, icon style, wallpaper, corner/effect toggles)
- [ ] Custom fonts via Google Fonts (Downloadable Fonts / FontsContract)
- [ ] Icon packs (read ADW appfilter.xml) + per-theme icon style (bitmap / rounded / squircle / masked-real)
- [ ] More built-in themes; theme import/export/share; per-element skins

## 🎯 Feature parity + beyond (building, prioritized)
- [ ] Accessibility: ExploreByTouchHelper (every tile/dock/menu a node), 200% font, keyboard move
- [ ] Custom icon per app; icon normalization + adaptive shape masks
- [ ] Gestures: swipe-down → notification shade; double-tap → lock; two-finger/pinch; swipe-to-action
- [ ] Dock: multiple/swipeable pages; dock settings (bg, icon count/size)
- [ ] Settings depth: icon size scale, label size/lines/color/shadow/bg, page-indicator style, scroll effects
- [ ] App index: sort (A-Z/usage/recent), sections, tabs/groups, card vs immersive bg
- [ ] Page indicator + home page management (add/remove/reorder, set default)
- [ ] Subgrid / freeform placement within cell rules; scroll/transition effects
- [ ] Badge styles: dots/count/dynamic; color/size/position/per-app
- [ ] Widget resize handles; bespoke pixel widgets (Weather/Agenda/Clock/Battery/Media) with real data
- [ ] Pin requests (CONFIRM_PIN_SHORTCUT / APPWIDGET) with a styled confirm sheet
- [ ] Universal search (apps + contacts + settings + web)
- [ ] Backup to a user-chosen location (SAF) + import from other launchers
- [ ] Night schedule (sunset→sunrise); desktop/layout lock; double-tap-to-sleep

## 📱 Form factors
- [ ] Phone (portrait, bottom dock), foldable (open/closed continuity), tablet — verify + polish each
- [ ] Rotation, split-screen, display-size/density changes; one-handed reachability

## 🎨 Polish backlog
- [ ] Status-bar immersion / styled top strip
- [ ] Night rail glare mute; de-duplicate shared glyphs; hand-draw top-20 app glyphs
- [ ] Letter-tile fallback for low-quality quantised icons; badge sticker shadow
- [ ] 60fps verification on drag/scroll; reduce-motion honoring

## ✅ QA checklist (run every build)
- Dock apps NOT duplicated in grid; unpin returns them. ✅
- Hidden apps gone from home + index; unhide restores. ✅
- Renamed labels persist; folders create/open/rename/remove; last-app auto-dissolves folder (TODO).
- No overlapping/clipped tiles at any size; labels never collide.
- All settings persist across restart + survive app install/uninstall.
- Night mode: every surface flips; nothing stranded; rail keeps identity.
- Launch/return clean on gesture + button nav; 60fps drag.
- Every actionable element has an accessibility label.
- **Model each feature from the user's mental model** (e.g. dock ≠ grid) — before shipping, ask
  "what would the user expect this to also do / not do?" and add it here.

## Design-chat decisions (reviewed with the design Claude)
- **Previews:** every relevant Settings page shows a live preview that updates on each change
  (incl. each slider step). Home root + Desktop grid → home preview; Home icons → icon preview;
  App drawer root/grid/groups → drawer preview; Icon style → shape preview; Widgets Look/menu →
  widget/menu preview; Dock root + Background style → dock preview; Folders → folder/window;
  Motion (animated), System bars, Night, Gestures, Badges each own. On this 601dp device, root-page
  previews must be COMPACT and sticky above the scrolling rows.
- **Widgets:** don't build bespoke Weather/Agenda (demo art). Draw the Board window frame
  (title bar + app label + border + bevel) around every HOSTED widget. Then first-party providers:
  Agenda (calendar read) → Notes/Battery (no network) → Weather (needs data) last.
- **Status bar:** keep the system bar, neutral. Run edge-to-edge with transparent bars; set icons
  light/dark to match theme. Pass the REAL top inset into the engine (not a fixed 28dp).
- **Animations:** `grow` spring (stiffness 300, damping 0.88); open 620ms with corner step 6→0;
  close 420ms; INSTANT under Reduce motion. Folders/Index/Settings grow from the launch point
  (Settings from its icon / the Board card). Tile art blue is #0000D3; picker blue #0000D4.
