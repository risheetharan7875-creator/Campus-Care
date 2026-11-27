# DESIGN_SYSTEM.md — CampusCare

## 1. Brand identity

CampusCare uses an **Institutional Modernism** style: calm, authoritative, legible and utilitarian. The interface should feel like a trusted university service, not a playful consumer app. Prioritise clarity over decoration during high-stress maintenance reporting.

- Brand name: CampusCare.
- Tagline: “Report. Track. Resolve.”
- Personality: dependable, transparent, efficient, inclusive.
- Visual references: a locally discovered Stitch design pack (`civic_stature/DESIGN.md`) was used as a token reference only. Its Tailwind-based HTML is **not** adopted (D-12, approved tokens only). All CSS must be written as vanilla CSS3.

## 2. Colour palette

| Token | HEX | Usage |
|---|---|---|
| Primary | `#14543F` | Core buttons, active navigation, key landmarks |
| Primary dark | `#0E3B2C` | Hover/pressed, deep header |
| Primary active | `#0A2B20` | Active state |
| Primary light tint | `#E7F1EC` | Active rows, selected badges, positive highlights |
| Page background | `#F7F9F8` | Canvas |
| Card surface | `#FFFFFF` | Cards, tables, modals |
| Body text | `#1F2937` | Primary copy |
| Muted text | `#4B5563` | Metadata, timestamps, hints |
| Structural border | `#D7DEDA` | Borders, dividers |
| Warning | `#B45309` | Pending/unresolved, warning callouts |
| Warning background | `#FEF3C7` | Pending badges |
| Danger | `#B91C1C` | Critical hazards, destructive actions |
| Danger background | `#FEE2E2` | Critical badges |
| Success | `#15803D` | Resolved state |
| Success background | `#F0FDF4` | Resolved badges |
| Skeleton | `#E6EEFF` | Loading placeholders |
| Focus ring | `#14543F` with 2px offset | Keyboard focus |
| Modal scrim | `rgba(14, 59, 44, 0.45)` | Modal backdrop |

Contrast target: ≥4.5:1 for body text, ≥3:1 for large text and UI borders. Never encode status using colour alone; always include a text label.

## 3. Typography

- Font stack: `"Public Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Arial, sans-serif`.
- No webfont CDN; use system fallback if Public Sans is unavailable.

| Style | Size | Weight | Line height | Usage |
|---|---|---|---|---|
| Headline XL | 36px (28 mobile) | 700 | 44px (36 mobile) | Page titles |
| Headline LG | 28px (22 mobile) | 600 | 36px (30 mobile) | Section titles |
| Headline MD | 20px | 600 | 28px | Card titles, modal headers |
| Headline SM | 16px | 600 | 24px | Sub-sections |
| Body LG | 16px | 400 | 24px | Descriptions |
| Body MD | 14px | 400 | 20px | Table cells, forms |
| Body SM | 12px | 400 | 16px | Metadata |
| Label LG | 14px | 600 | 20px | Buttons |
| Label MD | 13px | 500 | 18px | Form labels |
| Label SM | 11px | 600 | 14px | Badges, uppercase metadata |

Rules: sentence case everywhere except small metadata tags. Use `font-variant-numeric: tabular-nums` for IDs, counts, timestamps and ratings.

## 4. Spacing system

4px progression: `4, 8, 12, 16, 24, 32, 48` px. CSS custom properties:

```css
:root {
  --space-1: 4px; --space-2: 8px; --space-3: 12px;
  --space-4: 16px; --space-6: 24px; --space-8: 32px; --space-12: 48px;
  --radius-sm: 4px; --radius-md: 8px; --radius-lg: 12px;
}
```

- Gutters: 16px mobile/tablet, 24px desktop.
- Outer margins: 16px mobile, 24px tablet, 32px desktop.
- Card padding: 16px mobile, 24px desktop.

## 5. Layout principles

- 12-column grid, max width 1200px, centred.
- Desktop ≥1024px: 12 columns, 24px gutters.
- Tablet 768–1023px: 8 columns, 16px gutters.
- Mobile <768px: 4 columns, single-column stacking.
- Elevation: Level 0 flat canvas; Level 1 cards with `1px solid #D7DEDA` and `0 1px 2px rgba(31,41,55,0.05)`; Level 2 dropdowns with stronger shadow; Level 3 modals with `0 20px 25px -5px rgba(31,41,55,0.12)`.
- No decorative gradients, playful animations or pill-shaped standard buttons.

## 6. Sidebar and navigation

- Fixed left sidebar on desktop (240px), collapsible drawer on mobile.
- Brand mark at top; navigation links use sentence case.
- Active link: `#E7F1EC` background, `#14543F` text, 4px left indicator in primary.
- Role-specific groups:
  - Student: Dashboard, My issues, Submit report, Feedback.
  - Staff: Dashboard, Assigned issues, Completed work.
  - Admin: Dashboard, All issues, Users, Feedback, Reports, AI insights.
- Top bar shows page title, current user name and Sign out.
- Navigation must never be the authorization mechanism; backend checks apply.

## 7. Dashboard cards

- White surface, 8px radius, 1px border, 16/24px padding.
- Metric cards show label, large tabular number and optional trend note.
- Examples: Open issues, Assigned to me, Resolved this month, Critical priority, Pending feedback.
- Action cards include a primary or secondary button with clear sentence-case label.
- Hover on clickable rows: `#E7F1EC` tint.

## 8. Tables

- Full-width, white surface, 8px radius, bordered container.
- Header row: muted text, 11px uppercase metadata style, left aligned.
- Row height ~48px; alternating rows remain white; hover tint `#E7F1EC`.
- Columns: Issue ID, Title, Category, Priority, Status, Location, Updated, Owner/Staff.
- Horizontal scroll on mobile; never truncate issue titles without a tooltip.
- Empty table shows the empty state in §12.

## 9. Forms

- Labels above inputs, 13px/500, required marker shown as text “(required)”.
- Inputs: 40–44px height, 1px `#D7DEDA` border, 8px radius, `0.5rem 0.75rem` padding.
- Focus: 1px `#14543F` border + 2px `rgba(20,84,63,0.2)` ring.
- Error: `#B91C1C` border + 11px red message below field with `role="alert"`.
- Form groups separated by 16–24px.
- Client-side checks mirror backend rules but are never trusted:
  - Title 5–120 chars; description 10–2000; location 3–120.
  - Password ≥8 with letter and digit; confirm must match.
  - Email must look like a university email; matric pattern shown as hint.
- Submit buttons disabled during in-flight requests; re-enabled on response.

## 10. Buttons

| Variant | Style | Usage |
|---|---|---|
| Primary | `#14543F` bg, white text, 8px radius | Submit, assign, resolve |
| Secondary | White bg, `#14543F` text, `#D7DEDA` border | Cancel, back, filter |
| Destructive | `#B91C1C` bg, white text | Reject, deactivate |
| Text | `#14543F` underlined | Minor actions |

Minimum touch target 44px. Focus ring 2px with 2px offset. Labels are sentence case: “Submit report”, “Assign technician”, “Save changes”.

## 11. Status badges and priority badges

Badges: 24px height, 4px radius, `2px 8px` padding, Label SM, always with text.

| Status | Background | Text |
|---|---|---|
| SUBMITTED / UNDER_REVIEW | `#FEF3C7` | `#B45309` |
| ASSIGNED | `#E7F1EC` | `#14543F` |
| IN_PROGRESS | `#E7F1EC` | `#14543F` |
| RESOLVED | `#F0FDF4` | `#15803D` |
| CLOSED | `#F0FDF4` | `#15803D` |
| REJECTED | `#FEE2E2` | `#B91C1C` |

| Priority | Treatment |
|---|---|
| LOW | Muted text, no background |
| MEDIUM | Warning background/text |
| HIGH | Warning background/text with “High” label |
| CRITICAL | Danger background/text |

AI results show an “Advisory only” chip so users know a human decides.

## 12. Modals

- 12px radius, white surface, 1px `#D7DEDA` border, Level 3 shadow.
- Backdrop scrim `rgba(14,59,44,0.45)`.
- Header: Headline MD + one-line subtitle in muted text.
- Body: concise content; footer with secondary then primary action.
- Focus trapped inside modal; Escape closes; focus returns to trigger.
- Used for confirm assignment, decline reason, reject issue, deactivate user.

## 13. Alerts and notifications

- Global alert region uses `aria-live="polite"` for success/info and `assertive` for errors.
- Success: `#E7F1EC` bg, `#14543F` text, 8px radius.
- Warning: `#FEF3C7` bg, `#B45309` text.
- Error: `#FEE2E2` bg, `#B91C1C` text.
- AI fallback banner: warning style, text: “AI assistance is temporarily unavailable. You can continue without it.”
- Messages are generic; no stack traces, file paths or API details shown.

## 14. Loading states

- Buttons show spinner + “Working…” while `fetch` is pending.
- Tables/skeletons use neutral `#E6EEFF` blocks; `aria-busy="true"`.
- AI panels show “Thinking…” with a cancel option; timeout feedback after ~10s.
- Never leave a button disabled without visible progress.

## 15. Empty states

- Centred icon, Headline SM title, one-sentence explanation, optional primary action.
- Examples:
  - “No issues yet” → “Submit your first campus report.”
  - “No assigned work” → “You have no active assignments right now.”
  - “No AI history” → “AI analyses will appear here after use.”
- Empty is not an error; return HTTP 200 with an empty JSON array.

## 16. Error states

| Situation | Display |
|---|---|
| 400 validation | Inline field errors + top alert “Please correct the highlighted fields.” |
| 401 | Redirect to sign-in with info banner “Your session ended. Please sign in again.” |
| 403 | In-page alert “You do not have permission to view this page.” |
| 404 | Friendly not-found card with link back to dashboard |
| 413 capacity | Alert “The system is full. Please contact an administrator.” |
| 500 | Generic “Something went wrong. Please try again.” |
| AI fallback | Warning banner; all non-AI controls remain enabled |

## 17. Responsive behaviour

- Mobile <768px: sidebar becomes drawer; cards/tables stack; forms full width.
- Tablet 768–1023px: 8-column grid; sidebar icons + labels.
- Desktop ≥1024px: full sidebar, 12-column grid.
- Touch targets ≥44px; no hover-only controls.
- Text must not rely on 12px for primary content on mobile; use Body LG.

## 18. Accessibility rules

- WCAG 2.1 AA target.
- Every input has a `<label for>`; icon-only buttons have `aria-label`.
- Visible focus ring; logical DOM order matches visual order.
- Status conveyed by text + colour; no colour-only meaning.
- `aria-live` regions for alerts, `role="alert"` for errors.
- Modal focus trap and Escape close.
- Keyboard-accessible tables and menus.
- Language set with `<html lang="en">`.
- Alt text for decorative screenshots placeholder images where used.
