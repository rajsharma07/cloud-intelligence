# Cloud Intelligence — Design Tokens & Reusable Components

Design tokens and component conventions for maintaining visual consistency across the application.

## Colour Palette

### Auth / Dark Surfaces

| Token               | Value     | Usage                              |
|----------------------|-----------|------------------------------------|
| Main background      | `#090D14` | Page background, dark panels       |
| Secondary surface    | `#111827` | Input fields, cards on dark bg     |
| Primary accent       | `#6366F1` | Buttons, links, focus rings        |
| Accent hover         | `#5558E6` | Button hover state                 |
| Accent light         | `#818CF8` | Secondary accent, lighter links    |
| Primary text         | `#F1F5F9` | Headings, labels on dark bg        |
| Secondary text       | `#94A3B8` | Descriptions, subtitles            |
| Tertiary text        | `#CBD5E1` | Feature labels, emphasized muted   |
| Placeholder text     | `#6B7A8D` | Input placeholders                 |
| Caption text         | `#475569` | Vision caption, footnotes          |
| Muted text           | `#64748B` | Taglines, strength indicator text  |
| Border               | `#1E293B` | Input borders, dividers            |
| Panel border         | `#394663` | Illustration node borders          |
| Node fill            | `#172136` | Illustration node backgrounds      |
| Success              | `#10B981` | Validation pass, strength good     |
| Error                | `#EF4444` | Validation errors, error states    |

### Dashboard / Light-Dark Adaptive (existing)

Defined as CSS custom properties in `globals.css` `:root` and `prefers-color-scheme: dark`:

| Token         | Light       | Dark        |
|---------------|-------------|-------------|
| `--plane`     | `#f6f7f7`   | `#0e1010`   |
| `--surface`   | `#ffffff`   | `#191919`   |
| `--ink`       | `#191919`   | `#efefef`   |
| `--ink-2`     | `#5f6362`   | `#a2a6a5`   |
| `--line`      | `#e3e5e4`   | `#303333`   |
| `--accent`    | `#0c5c4c`   | `#7fd1bd`   |
| `--good`      | `#006c10`   | `#53c556`   |
| `--bad`       | `#b3261e`   | `#f28b82`   |

## Typography

| Element            | Family                                    | Size                       | Weight | Spacing     |
|--------------------|-------------------------------------------|----------------------------|--------|-------------|
| Brand headline     | Inter, system-ui, -apple-system, sans-serif| `clamp(30px, 3vw, 44px)`  | 700    | `-0.03em`   |
| Form title         | Inter, system-ui                          | `28px`                     | 700    | `-0.02em`   |
| Form subtitle      | Inter, system-ui                          | `15px`                     | 400    | normal      |
| Description        | Inter, system-ui                          | `16px`                     | 400    | normal      |
| Labels             | Inter, system-ui                          | `14px`                     | 500    | normal      |
| Input text         | Inter, system-ui                          | `15px`                     | 400    | normal      |
| Feature text       | Inter, system-ui                          | `14px`                     | 400    | normal      |
| Logo text          | Inter, system-ui                          | `17px`                     | 600    | `-0.02em`   |
| Error/success text | Inter, system-ui                          | `13px`                     | 400    | normal      |
| Tagline            | Inter, system-ui                          | `13px`                     | 400    | `0.04em`    |
| Vision caption     | Inter, system-ui                          | `11px`                     | 400    | `0.01em`    |

## Spacing

| Token              | Value    |
|--------------------|----------|
| Input height       | `44px`   |
| Input border-radius| `8px`    |
| Button height      | `44px`   |
| Form field gap     | `18px`   |
| Label-input gap    | `6px`    |
| Form max-width     | `430px`  |
| Brand max-width    | `580px`  (600px at 1280+) |
| Illustration max-w | `440px`  (460px at 1280+) |

## Focus States

All interactive elements use a consistent indigo focus ring:
- Inputs: `border-color: #6366F1; box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.2)`
- Buttons: `outline: 2px solid #818CF8; outline-offset: 2px`
- Links: `outline: 2px solid #6366F1; outline-offset: 2px`

Error-state inputs replace the indigo ring with red:
- `border-color: #EF4444; box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.15)`

## Reusable Components

### `AuthLayout` — `components/auth-layout.tsx`
Shared split-screen layout for all auth pages. Props: `headline`, `description`, `children`.
- Left panel: logo, headline, description, infrastructure illustration with vision caption, feature list, tagline.
- Right panel: centered form container.
- Responsive: left panel hidden below 1024px.

### `InfrastructureIllustration` — `components/infrastructure-illustration.tsx`
Hub-spoke SVG topology. Cloud Intelligence center with six nodes: Cloud, Kubernetes, Cost, Performance, Database, GPU/AI. Animated data-flow dots respect `prefers-reduced-motion`. Includes embedded tech grid background.

### Existing shared components — `components/ui.tsx`
`Button`, `Panel`, `Field`, `ErrorText`, `Change`, `SampleTag` — used by dashboard pages. Auth pages use their own CSS classes for the dark theme but follow the same spacing and sizing conventions.

## Responsive Breakpoints

| Breakpoint      | Behaviour                                           |
|-----------------|-----------------------------------------------------|
| ≤ 390px         | Compact mobile: smaller font sizes, reduced gaps    |
| 640px – 1023px  | Tablet: wider form padding, larger title            |
| ≥ 1024px        | Desktop: split-screen, left branding panel visible  |
| ≥ 1024px, ≤800h | Short desktop: compressed branding spacing          |
| ≥ 1280px        | Large desktop: wider brand container & illustration |

## Illustration Colour Accents

| Accent     | Hex       | Usage                              |
|------------|-----------|------------------------------------|
| Indigo     | `#818CF8` | Cloud node, database node, dots    |
| Blue       | `#60A5FA` | Kubernetes node                    |
| Emerald    | `#34D399` | Cost node, performance node        |
| Violet     | `#A78BFA` | GPU/AI node                        |
| Soft white | `#CBD5E1` | Node labels                        |
