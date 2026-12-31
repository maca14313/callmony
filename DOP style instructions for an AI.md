# DOP style instructions for an AI

Paste this whole document into your AI coding tool. Attach DopTheme.kt and a few DOP screenshots with it.

## Your task

Restyle my existing Kotlin app so it looks like the DOP screenshots. Change appearance only.

- Keep my screens, features, navigation, data, text and logic as they are.
- Do not copy DOP content such as maps, trips, shifts, its logo or its name.
- Use Jetpack Compose with Material 3. If my app uses XML layouts, say so and apply the same values through colors.xml, themes.xml and styles.
- If DopTheme.kt is attached, use it and wrap the app in `DopTheme`.

## Overall feel

Clean, high contrast, black and white. Large bold headings, generous white space, very rounded shapes and thin gray borders. No accent color, no gradients, and almost no shadows.

## Colors

| Name | Hex | Use |
| --- | --- | --- |
| Ink | #0B0B0B | Text, icons, main buttons, selected chips |
| White | #FFFFFF | Screen and bar backgrounds, outlined buttons |
| Muted | #555555 | Subtitles, helper text, unselected tabs |
| Line | #CCCCCC | 1dp borders and dividers |
| Soft | #F1F1F1 | Filled cards, stat tiles, selected tab |
| Disabled | #808080 | Inactive filled buttons, with white text |

Use a light theme only and turn off Android dynamic color.

## Typography

Use Manrope for body text. Headings may use Sora. These are visual matches, not confirmed originals.

| Role | Size | Weight |
| --- | --- | --- |
| Big number | 40sp | ExtraBold |
| Screen title | 30sp | Bold |
| Card title | 22sp | Bold |
| Row title | 17sp | Bold |
| Body | 16sp | Regular |
| Secondary | 14sp | Regular, Muted |
| Button | 15sp | Bold |
| Small label | 13sp | Medium or Bold |

Small section labels such as stat names are uppercase, Muted, with 1sp letter spacing. Everything else is sentence or title case.

## Spacing and shapes

- Screen side padding: 16dp.
- Gap between major blocks: 16 to 24dp.
- Card padding: 16 to 20dp.
- Card corners: 28dp.
- Stat tile corners: 20dp.
- Buttons, chips, inputs and row links: fully rounded pill.
- Borders and dividers: 1dp Line.

## Components

### Top bar

White, about 60dp high, 1dp divider below. My logo sits on the left. Actions on the right are 44dp white circles with a 1dp border and an outline icon, 8dp apart. On full-screen map or media views, replace it with a floating white pill.

### Bottom navigation

White with a 1dp divider above. Outline icon over a 12sp bold label. The selected item sits on a Soft rounded rectangle (about 88 by 52dp, 12dp corners) with Ink icon and label. Others are Muted. Material’s default indicator is a small pill behind the icon only, so build this item yourself.

### Buttons

- Primary: Ink fill, white bold text, pill, at least 52dp high.
- Secondary: white fill, 1dp Line border, Ink text, same size.
- Pairs sit side by side with equal width and an 8 to 12dp gap.
- Icons are 18 to 20dp, placed before the text.

### Cards

Two kinds: outlined (white with 1dp border) and filled (Soft, no border). No elevation. Do not put a bordered card inside another bordered card.

### Row link

A bordered pill with a leading icon, a bold title over a Muted subtitle, and a trailing chevron.

### Chips

Unselected: white with border. Selected: Ink with white text. Large topic chips stack a 22dp icon over a 14sp label in a three-column grid.

### Status badge

Small pill with uppercase bold text. Solid Ink for the main status, outlined for a secondary tag.

### Inputs and controls

- Text fields: pill shape, 1dp border, Muted placeholder.
- Switches: Ink track with white thumb when on, gray when off.
- Checks: 28dp circles, Ink with a white tick when selected.
- Steppers: 44dp circular minus and plus buttons around a large bold number.

### Progress and charts

A 12dp rounded track in Soft with an Ink fill and an optional 40dp circular marker. Bar charts use solid Ink rounded bars; empty days show a thin gray stub.

### Bottom sheet

White, 24dp top corners. A badge and bold title, one line of detail, Muted status text, then the primary button.

## Do not

- Use purple or any other default Material color.
- Add shadows, gradients or colorful icons.
- Use square or slightly rounded buttons.
- Invent new screens or features.

## How to work

1. Read my code and list the screens and shared components you will change.
2. Apply the theme first.
3. Build shared components for buttons, cards, chips, top bar and bottom navigation.
4. Update one screen, show me the result, and wait for my approval.
5. Apply the same style to the remaining screens.

## Done when

- The app builds and every feature works as before.
- No default Material colors remain.
- Touch targets are at least 48dp.
- Nothing is clipped on a small phone or with large font settings.
