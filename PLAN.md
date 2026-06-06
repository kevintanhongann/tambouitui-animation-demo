# Rebels-Inspired JBang + TamboUI TUI Plan

## 1. Goal

Build a Java terminal UI prototype in this repository that:

- Runs directly with **JBang** (`jbang main.java`) without a Maven/Gradle project at first.
- Uses **TamboUI** as the Java TUI framework, leaning on its ratatui-inspired rendering model.
- Borrows architectural ideas from [`ricott1/rebels-in-the-sky`](https://github.com/ricott1/rebels-in-the-sky), not its code/assets by default.
- Visually matches the attached screenshot: a dark purple terminal experience with a centered animated dot-matrix logo, compact welcome/help text, and a bordered bottom prompt/input area.

The first deliverable should be a polished **splash + prompt TUI shell**. Gameplay/screens can be added once the shell, animation loop, input model, and visual system are stable.

---

## 2. Source Inspiration Summary

### 2.1 What to borrow from `rebels-in-the-sky`

`rebels-in-the-sky` is a Rust ratatui game with a mature full-screen TUI architecture. The most useful ideas for a Java/TamboUI implementation are:

| Rebels pattern | Java/TamboUI adaptation |
|---|---|
| Central `App` event loop receives ticks, input, and network events through one channel | Single `AppModel` + `TuiRunner` event handler. Convert key/mouse/tick events into `AppAction` values. |
| `UiState` enum (`Splash`, `NewTeam`, `Main`, `SpaceAdventure`) | Java enum/sealed hierarchy: `SPLASH`, `HOME`, `GAME`, `HELP`, `QUIT_CONFIRM`. |
| `UiTab` enum and screen trait per panel | Java `Screen` interface with `update`, `render`, `handleKey`, `footerHints`. |
| Render-time `CallbackRegistry` maps drawn widget areas to actions | Java `ActionRegistry` rebuilt each frame for keyboard shortcuts, mouse hitboxes, hover text, and popup layer routing. |
| Dual-rate ticks: slow logic tick and fast animation tick | TamboUI `TuiConfig.tickRate(...)` for animation; internal accumulator for slower game/state updates. |
| Cached GIF/image frames rendered as terminal glyphs | Cached generated logo frames or optional image-to-half-block frames. |
| Popup stack with active layer | `Deque<Popup>` plus `activeLayer` so modal UI consumes input before base UI. |
| Footer + hover rows always visible | Bottom prompt/input area plus one optional hint/status row. |

### 2.2 What not to copy directly

The upstream project is GPL-licensed. Treat it as **design and architecture guidance** unless this project is intentionally GPL-compatible. Do not copy Rust source, sprite assets, GIFs, exact game text, or art without an explicit license decision. The animated logo should be an original procedural point-cloud logo inspired by the screenshot.

### 2.3 TamboUI coding assistant demo reference

Also use TamboUI’s own coding assistant demo as a concrete Java reference implementation. In the TamboUI repository this demo is named **`fakodex-demo`**:

| Demo file | Why it matters for this project |
|---|---|
| `demos/fakodex-demo/src/main/java/dev/tamboui/demo/coding/CodingAssistantDemo.java` | Main coding-assistant-style TUI: conversation log, bottom prompt, scheduled fake tool calls, typing animation, help shortcuts, and TamboUI app lifecycle. |
| `demos/fakodex-demo/src/main/resources/styles/codex.tcss` | TCSS styling reference for a coding-assistant terminal look. |
| `demos/fakodex-demo/build.gradle.kts` | Shows module dependencies for a non-JBang project shape. |
| `jbang-catalog.json` | Declares the demo alias used by JBang. |

Run it for comparison before implementing the first prototype:

```bash
jbang fakodex-demo@tamboui/tamboui
```

Patterns to study and adapt:

- `ToolkitRunner.builder()` with `TuiConfig.tickRate(Duration.ofMillis(50))` for periodic animation/update ticks.
- `TextInputState` + `textInput(...)` for the bottom prompt behavior.
- `list(...).displayOnly().scrollToEnd()` for a chat/conversation log.
- `waveText(...)` and `WaveTextState` for lightweight animated status text.
- `spinner()` and `SpinnerState` for in-progress tool-call rows.
- `runner.schedule(...)` for delayed UI state transitions, such as simulated tool calls or typewriter responses.
- `StyleEngine` + `codex.tcss` for separating styling from UI logic when the prototype grows.

This plan still keeps the screenshot-specific animated point-cloud logo as original work, but the prompt, conversation-log, scheduling, and styling patterns should be cross-checked against `fakodex-demo` during Phase 0.

---

## 3. Target Visual Direction

The screenshot suggests this target style:

- **Background:** deep transparent purple/maroon terminal background. True transparency is controlled by the terminal emulator, not Java. The app should avoid painting an opaque full-screen background unless a user explicitly requests a tinted mode.
- **Hero composition:** centered splash block with a large animated dot-matrix sphere/logo on the left and small welcome/help text on the right.
- **Logo:** procedural point-cloud globe/sphere made from dots, with a vertical/diagonal gradient from mint green to teal/cyan to deep blue.
- **Text:** compact monospace labels; primary greeting in mint green, secondary hints in muted lavender/gray.
- **Bottom prompt:** thin bordered input area spanning the terminal width, with labels embedded in the border such as a model/profile label on the top-right and current path on the bottom-right.
- **Motion:** smooth logo rotation/scanning animation, subtle enough to feel alive without distracting from typing.

### 3.1 Proposed color palette

Use 24-bit colors where the terminal supports truecolor.

| Token | Color | Use |
|---|---:|---|
| `BG_PURPLE` | `#2A0622` | Optional tinted background fill; disabled by default for transparency. |
| `BG_PURPLE_DARK` | `#180215` | Panels or modal backdrop if transparency is not desired. |
| `LOGO_MINT` | `#66FFB2` | Top/highlighted logo points. |
| `LOGO_TEAL` | `#35D8C8` | Mid logo points and primary accents. |
| `LOGO_CYAN` | `#22B8FF` | Secondary logo points. |
| `LOGO_BLUE` | `#293BFF` | Lower/depth logo points. |
| `TEXT_PRIMARY` | `#62FFB3` | Welcome line and important status. |
| `TEXT_SECONDARY` | `#D7BBD7` | Help copy, muted labels. |
| `TEXT_DIM` | `#7A5D76` | Disabled/hint text. |
| `BORDER` | `#D8B8DD` | Bottom prompt border. |
| `BORDER_ACTIVE` | `#7AFBD3` | Focused border or active input cursor. |
| `ERROR` | `#FF5C8A` | Errors. |
| `WARNING` | `#FFD166` | Warnings. |

---

## 4. Technology Stack

### 4.1 Runtime and launcher

- **Java:** start with `//JAVA 21+` for broad modern-Java support.
- **JBang:** single-file startup and dependency management.
- **Execution:** `jbang main.java`.
- **Optional later packaging:** `jbang export portable main.java`, `jbang export fatjar main.java`, or migrate to Gradle once multiple source/resource files become more useful than a single script.

### 4.2 TamboUI modules

Use TamboUI’s lower/mid-level APIs instead of only the declarative Toolkit DSL because the app needs custom animation, precise frame layout, and a custom prompt widget.

However, the TamboUI `fakodex-demo` coding assistant uses the **ToolkitRunner + Toolkit DSL** successfully for a coding-assistant interface. Phase 0 should compare both approaches:

- **ToolkitRunner track:** best if `textInput`, `list().scrollToEnd()`, `waveText`, `spinner`, `StyleEngine`, and `runner.schedule(...)` cover the prompt/conversation needs with less code.
- **TuiRunner/custom-render track:** best if the screenshot-accurate bottom border labels and procedural logo require lower-level cell control.

Prefer the ToolkitRunner track if it can render the custom logo and prompt border cleanly; otherwise use TuiRunner for those custom areas and borrow the demo’s state/update patterns.

Recommended initial dependencies:

```java
///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//REPOS central-portal-snapshots
//DEPS dev.tamboui:tamboui-tui:0.4.0-SNAPSHOT
//DEPS dev.tamboui:tamboui-widgets:0.4.0-SNAPSHOT
//DEPS dev.tamboui:tamboui-jline3-backend:0.4.0-SNAPSHOT
```

Notes:

- The exact TamboUI version should be pinned during implementation after a quick smoke test against the current docs/release. If a stable release is preferred, use the latest non-snapshot version available from Maven Central and remove the snapshot repository.
- `tamboui-jline3-backend` is the safest initial backend for wide compatibility.
- `tamboui-panama-backend` can be evaluated later for native/modern-JDK performance.
- `tamboui-image` is optional. Prefer a procedural glyph logo first; it is more portable than terminal-specific image protocols.

---

## 5. High-Level Architecture

```diagram
╭────────────────────────────╮
│        main.java           │
│ JBang directives + main()  │
╰─────────────┬──────────────╯
              │
              ▼
╭────────────────────────────╮
│        TuiRunner           │
│ terminal setup/event loop  │
╰───────┬─────────────┬──────╯
        │             │
        ▼             ▼
╭──────────────╮  ╭──────────────╮
│ EventHandler │  │ Render pass  │
│ key/mouse/   │  │ immediate    │
│ tick events  │  │ mode frame   │
╰──────┬───────╯  ╰──────┬───────╯
       │                 │
       ▼                 ▼
╭────────────────────────────╮
│         AppModel           │
│ state, prompt, tick, tabs  │
╰──────┬─────────────┬──────╯
       │             │
       ▼             ▼
╭──────────────╮  ╭──────────────╮
│ AppAction    │  │ Screen       │
│ reducer      │  │ renderers    │
╰──────┬───────╯  ╰──────┬───────╯
       │                 │
       ▼                 ▼
╭────────────────────────────╮
│ ActionRegistry + Popups    │
│ keymaps, mouse hitboxes,   │
│ active layer, hover text   │
╰────────────────────────────╯
```

### 5.1 Main classes/records for the first implementation

Keep these as nested classes inside `main.java` initially. Split into separate files only after the script becomes difficult to edit.

| Type | Responsibility |
|---|---|
| `AppModel` | Owns all mutable app state: current screen, tick count, prompt text, cursor, message log, popup stack, terminal capabilities. |
| `AppScreen` | Enum for top-level screens: `SPLASH`, `HOME`, `HELP`, `QUIT_CONFIRM`. |
| `AppAction` | Sealed interface/enum-like action model: `Tick`, `InsertChar`, `Backspace`, `SubmitPrompt`, `OpenHelp`, `CloseHelp`, `Quit`, etc. |
| `ActionReducer` | Pure-ish state transition method: `reduce(AppModel, AppAction)`. Keeps event handling small. |
| `Screen` | Interface for screen-specific rendering and key handling. |
| `SplashScreen` | Renders centered animated logo and welcome/help copy. |
| `PromptWidget` | Renders bottom bordered input area, labels, cursor, and prompt text. |
| `LogoAnimator` | Generates/caches point-cloud logo frames. |
| `Theme` | Central style constants, color interpolation, dim/focus variants. |
| `LayoutUtil` | Centering, split calculations, minimum-size handling. |
| `ActionRegistry` | Optional first-phase registry for keyboard shortcuts and future mouse hover/click support. |
| `Popup` | Modal message/help/quit confirmation model. |

---

## 6. Event Loop Plan

### 6.1 Initial loop

Use `TuiRunner` with an explicit tick rate:

- **Animation tick:** 16-33 ms target. Start with 33 ms (~30 FPS) for lower CPU use; increase to 16 ms (~60 FPS) only if rendering stays cheap.
- **Logic tick:** derive from animation ticks with an accumulator and run app logic every 100 ms if needed.
- **Render policy:** render on every TamboUI frame for the splash prototype; later render only when dirty or when animation is active.

### 6.2 Event routing order

1. Global quit keys: `Ctrl-C`, optionally `q` in splash/help.
2. Help toggle: `?` and `Ctrl+O`.
3. Active popup consumes keys first.
4. Prompt editing keys: printable chars, backspace, delete, arrows, home/end, enter.
5. Screen-specific keys.
6. Registered hotkeys from `ActionRegistry`.

### 6.3 Prompt behavior

The prompt should support:

- Text entry at the bottom border area.
- Cursor movement left/right.
- Backspace/delete.
- Enter to submit.
- `Esc` to clear or open quit confirmation depending on whether prompt is empty.
- A small command set at first:
  - `help` / `?` opens help.
  - `clear` clears submitted messages.
  - `theme` toggles transparent vs tinted background.
  - `quit` exits.

---

## 7. Rendering Plan

### 7.1 Terminal layout

Reserve the bottom three rows for the prompt. The splash content is centered in the remaining body.

```diagram
╭────────────────────────────────────────────────────────────╮
│                                                            │
│                                                            │
│             ╭──────── animated logo ───────╮  Welcome     │
│             │   dot-matrix rotating globe  │  Ctrl+O ...  │
│             ╰──────────────────────────────╯              │
│                                                            │
│                                                            │
├───────────────────────────────────────────────────── deep ┤
│ > typed prompt text                                      │
╰──────────────────────────────────────────── ~/rebels-tui ╯
```

### 7.2 Minimum size behavior

- Ideal terminal: **120×36 or larger**.
- Comfortable target: **160×48**, matching the upstream ratatui game’s large-screen bias.
- Minimum supported: **90×28**.
- If too small, render a compact message:
  - “Terminal too small: need at least 90×28; current WxH.”
  - Keep the quit key available.

### 7.3 Background and transparency

True transparency cannot be controlled by TamboUI or Java. It comes from the terminal emulator. Therefore:

- Default mode: do **not** paint a full-screen background; let the terminal theme/opacity show through.
- Optional tinted mode: fill the app area with `BG_PURPLE` for users without transparent terminals.
- Never rely on transparent compositing for readability; all important text should be readable on opaque dark purple/black too.

### 7.4 Splash content

Hero area should be visually asymmetric like the screenshot:

- Logo width: ~54-66 columns.
- Logo height: ~18-24 rows.
- Text block width: ~32 columns.
- Gap between logo and text: 3-5 columns.
- Text block vertically centered around the logo’s midline.

Text copy for first prototype:

```text
Welcome to Rebels TUI

Ctrl+O for help, ? for shortcuts
```

### 7.5 Bottom prompt

The prompt should be its own widget instead of a normal paragraph so labels can be embedded into border lines.

Requirements:

- Border spans full terminal width minus 1-2 columns of margin.
- Top-right label: active profile/model/environment, initially `deep` or `local`.
- Bottom-right label: current working directory, shortened to `~/rebels-tui` when possible.
- Prompt text starts with a compact marker (`›`, `>`, or empty depending on desired look).
- Cursor should be visually distinct using reverse video or `BORDER_ACTIVE`.
- Long input should horizontally scroll rather than wrap into the border.

---

## 8. Animated Logo Plan

### 8.1 Preferred approach: procedural point-cloud sphere

Generate an original animated logo rather than embedding image assets.

Algorithm outline:

1. Precompute points on a sphere using latitude/longitude rings or Fibonacci sphere sampling.
2. For each frame, rotate points around the Y axis and slightly around the X axis.
3. Project 3D points to terminal coordinates with perspective.
4. Cull or dim back-facing points.
5. Use point depth, y-position, and frame phase to select color.
6. Use glyph density for depth/brightness: `.`, `·`, `•`, `●`, maybe `⠂`/braille if width-safe.
7. Store each frame as styled spans/lines so rendering only indexes a cache.

Pseudo-formula:

```text
angle = frame * 0.045
rotated = rotateY(point, angle) then rotateX(point, sin(angle) * 0.12)
screenX = centerX + rotated.x * radiusX * perspective
screenY = centerY + rotated.y * radiusY
brightness = clamp((rotated.z + 1) / 2)
color = lerp(LOGO_BLUE, LOGO_MINT, brightness plus vertical gradient)
glyph = densityRamp[brightness]
```

### 8.2 Frame cache

- Generate 120 frames at startup or lazily on first render.
- Frame size should be deterministic for the target logo rect.
- If terminal size changes, regenerate only when logo dimensions change.
- Keep generation cost outside the render hot path.

### 8.3 Screenshot-like gradient

Use both vertical and depth gradients:

- Top/front points: mint and teal.
- Middle points: teal/cyan.
- Bottom/back points: blue/purple.
- Random-looking sparse points on one side can suggest rotation/scanning.

### 8.4 Optional future approach: half-block image/GIF renderer

If the app later needs sprite art like `rebels-in-the-sky`, implement a Java equivalent of the upstream half-block renderer:

```text
two transparent pixels -> " "
top pixel only         -> "▀" with foreground = top color
bottom pixel only      -> "▄" with foreground = bottom color
both pixels opaque     -> "▀" with foreground = top color, background = bottom color
```

This doubles vertical resolution and is useful for planets/ships. It is not necessary for the first screenshot-matching splash because the point-cloud logo is more portable and easier to animate procedurally.

---

## 9. Screens and Interaction Roadmap

### 9.1 Phase-one screens

| Screen | Purpose | Key interactions |
|---|---|---|
| `SplashScreen` | Screenshot-matching welcome state with animated logo and prompt. | Type commands, `?` help, `Ctrl+O` help, `Ctrl-C` quit. |
| `HelpScreen` / popup | Shortcut reference and app description. | `Esc`/`?` closes. |
| `QuitConfirmPopup` | Confirm exit if prompt/session has content. | `y` quit, `n` cancel. |

### 9.2 Phase-two screens inspired by Rebels

Once the shell is working, add a tabbed/game-like home layout:

| Tab | Purpose |
|---|---|
| `Home` | Summary/status/dashboard. |
| `Crew` | List of rebels/crew members. |
| `Ships` | Equipment/ship status. |
| `Galaxy` | Map/list view, later animated. |
| `Log` | Submitted prompt commands and system messages. |

Do not build the full game simulation until the visual shell is validated.

### 9.3 Command model

Prompt submissions should become actions, not ad-hoc handlers. Example commands:

| Command | Action |
|---|---|
| `help` | Open help popup. |
| `clear` | Clear message log. |
| `theme transparent` | Disable background fill. |
| `theme tinted` | Enable purple fill. |
| `logo slow` / `logo fast` | Adjust animation speed. |
| `home` | Switch to home tab/screen. |
| `quit` | Quit or show confirmation. |

---

## 10. Implementation Phases

### Phase 0 — API spike and environment check

**Goal:** Confirm JBang + TamboUI versions and backend work in a real terminal.

Tasks:

- Run `jbang fakodex-demo@tamboui/tamboui` and capture which demo patterns should be reused directly.
- Create a minimal `main.java` with JBang directives.
- Start `ToolkitRunner` or `TuiRunner` and render one paragraph.
- Verify keyboard input, quit handling, and tick events.
- Spike `TextInputState`, `list().scrollToEnd()`, `waveText`, `spinner`, and `runner.schedule(...)` if using the ToolkitRunner track.
- Decide final TamboUI version for the first implementation.
- Record any backend/version caveats in the README or plan notes.

Acceptance criteria:

- `jbang main.java` opens an alternate-screen TUI and exits cleanly.
- No terminal corruption after quit.
- Works from an actual terminal, not only IDE console.

### Phase 1 — App model, reducer, and basic layout

**Goal:** Establish the internal architecture before adding visual complexity.

Tasks:

- Add `AppModel`, `AppScreen`, `AppAction`, and reducer.
- Route quit/help/prompt-editing keys through actions.
- Render body + bottom prompt layout.
- Implement too-small-terminal fallback.

Acceptance criteria:

- Typing appears in the bottom prompt.
- Backspace, enter, escape, and quit keys behave predictably.
- Resize does not throw and layout remains bounded.

### Phase 2 — Theme and screenshot-like styling

**Goal:** Match the screenshot’s visual tone.

Tasks:

- Centralize all colors in `Theme`.
- Implement transparent default background and optional tinted mode.
- Implement bordered prompt with top-right and bottom-right labels.
- Add welcome/help text block with exact alignment rules.

Acceptance criteria:

- The app visually reads as a dark purple/cyan terminal UI.
- Prompt border labels align correctly at 90, 120, and 160 columns.
- Text remains readable on black, purple, and transparent terminal backgrounds.

### Phase 3 — Animated logo

**Goal:** Add the distinctive animated point-cloud logo.

Tasks:

- Implement `LogoAnimator` with deterministic frame generation.
- Render logo as styled spans/lines inside the centered hero rect.
- Tune glyph density, color interpolation, and animation speed.
- Cache frames by logo size.
- Add a static fallback if animation is disabled or terminal is tiny.

Acceptance criteria:

- Logo animates smoothly without visible flicker.
- CPU remains reasonable during idle splash.
- The logo evokes the screenshot: spherical, dotted, teal-to-blue, centered left of welcome text.

### Phase 4 — Help, popups, and action registry

**Goal:** Bring over the useful `rebels-in-the-sky` interaction patterns.

Tasks:

- Add popup stack with active layer.
- Add help popup with shortcut list.
- Add `ActionRegistry` for hotkeys and future mouse hitboxes.
- Optionally enable mouse capture after keyboard flow is stable.

Acceptance criteria:

- Help opens/closes without breaking prompt state.
- Popup input is isolated from base UI.
- Global keys still work while popup is active where appropriate.

### Phase 5 — Home/game shell

**Goal:** Extend from splash shell to a minimal Rebels-style app shell.

Tasks:

- Add a tab row or compact navigation model.
- Add a simple `Home` screen with panels/cards.
- Add a `Log` panel showing submitted commands.
- Add placeholder `Crew`, `Ships`, and `Galaxy` screens.
- Keep the animated logo available as a compact home emblem or loading state.

Acceptance criteria:

- User can navigate between screens using keys and/or commands.
- Layout follows the same visual language as splash.
- Prompt remains available at the bottom.

### Phase 6 — Verification and polish

**Goal:** Make the prototype reliable enough to iterate on.

Tasks:

- Test in at least two terminal sizes: 120×36 and 160×48.
- Test in a transparent terminal and an opaque terminal.
- Test with truecolor enabled and with reduced-color fallback if feasible.
- Add basic unit-style checks for pure functions if project structure allows:
  - prompt editing reducer
  - path shortening
  - logo frame generation bounds
  - layout rect calculations
- Add a README with run instructions and terminal requirements.

Acceptance criteria:

- Clean startup/shutdown.
- No crashes on resize.
- Prompt editing works reliably.
- Animation is smooth enough and visually close to target.

---

## 11. Suggested File Evolution

Start minimal:

```text
rebels-tui/
├── main.java
└── PLAN.md
```

Only split once necessary:

```text
rebels-tui/
├── main.java                 # JBang entrypoint
├── src/
│   ├── AppModel.java
│   ├── AppAction.java
│   ├── Theme.java
│   ├── LogoAnimator.java
│   ├── PromptWidget.java
│   └── screens/
│       ├── Screen.java
│       ├── SplashScreen.java
│       └── HelpScreen.java
└── README.md
```

JBang can include extra sources with `//SOURCES src/**/*.java` if/when the single-file script becomes unwieldy.

---

## 12. Design Details to Decide During Implementation

| Decision | Initial recommendation | Why |
|---|---|---|
| TamboUI API layer | `TuiRunner` + widgets/custom renderers | More control over animation than pure Toolkit DSL. |
| Backend | JLine 3 | Most compatible first choice. |
| Java version | 21+ | Modern enough without requiring the newest JDK. |
| Background | Transparent/default | Screenshot transparency comes from terminal emulator. |
| Logo source | Procedural points | Avoids asset licensing and terminal image compatibility issues. |
| Animation FPS | 30 FPS first | Smooth enough, less CPU than 60 FPS. |
| Minimum terminal | 90×28 | Keeps prompt + hero usable. |
| First app scope | Splash + prompt shell | Small, validates the hard visual/interaction pieces first. |

---

## 13. Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| TamboUI APIs are experimental and may change | Compile breaks after dependency update | Pin versions; document tested version; avoid unnecessary advanced APIs at first. |
| Snapshot dependencies may be unavailable or change | JBang run becomes unstable | Prefer latest stable if it supports needed APIs; otherwise pin snapshot and use `--fresh` only when intentionally updating. |
| Terminal transparency differs by emulator | Screenshot match varies | Treat transparency as user terminal setting; app supports transparent/default and tinted modes. |
| Unicode glyph width differences | Logo/prompt alignment can break | Use conservative one-column glyphs first: `.`, `·`, `•`, `*`; test before using braille/emoji. |
| Full-screen TUI in IDE console is unreliable | Input/color bugs during development | Run from a real terminal; document this clearly. |
| Animation redraw uses too much CPU | Poor idle behavior | Cache frames; cap FPS; add dirty rendering later. |
| GPL upstream license | Legal/project constraints if copying | Use architecture only; create original code/art unless project intentionally adopts GPL compatibility. |

---

## 14. Definition of Done for the First Prototype

The first implementation is complete when:

- `jbang main.java` launches a full-screen TamboUI app.
- The app shows a centered animated dot-matrix sphere/logo similar to the screenshot.
- The welcome/help text appears to the right of the logo.
- A bottom bordered prompt spans the width and supports typing/editing/submitting.
- `?` and `Ctrl+O` open a help popup.
- `Ctrl-C` and `quit` exit cleanly.
- Terminal resize and too-small terminal states are handled gracefully.
- The UI remains readable on both transparent and opaque dark terminals.
- The implementation avoids copying upstream Rebels code/assets.

---

## 15. Near-Term Task Checklist

- [ ] Run and inspect `jbang fakodex-demo@tamboui/tamboui` as the TamboUI coding-assistant reference.
- [x] Confirm TamboUI dependency coordinates/version with a minimal JBang script. Current prototype uses `dev.tamboui:*:0.3.0` stable artifacts.
- [x] Choose `ToolkitRunner` vs `TuiRunner` after the coding-assistant demo/API spike. Chose low-level `TuiRunner` for precise custom prompt/logo rendering.
- [x] Implement `main.java` with the chosen runner startup/shutdown.
- [x] Add `AppModel`, `AppAction`, and reducer. Implemented as compact nested app state and event/action handlers in `main.java`.
- [x] Render body + prompt layout.
- [x] Implement prompt editing and submit behavior.
- [x] Add `Theme` constants and transparent/tinted mode.
- [x] Implement `PromptWidget` border labels and horizontal scrolling.
- [x] Implement `LogoAnimator` frame generation/cache.
- [x] Render splash hero with logo + welcome text.
- [x] Add help popup and shortcut routing.
- [ ] Test at 90×28, 120×36, and 160×48.
- [x] Add README run instructions after code exists.

---

## 16. Reference Links

- `rebels-in-the-sky`: https://github.com/ricott1/rebels-in-the-sky
- TamboUI docs: https://tamboui.dev/docs/main/
- TamboUI GitHub: https://github.com/tamboui/tamboui
- TamboUI coding assistant demo source: https://github.com/tamboui/tamboui/blob/main/demos/fakodex-demo/src/main/java/dev/tamboui/demo/coding/CodingAssistantDemo.java
- TamboUI coding assistant demo stylesheet: https://github.com/tamboui/tamboui/blob/main/demos/fakodex-demo/src/main/resources/styles/codex.tcss
- TamboUI coding assistant demo JBang command: `jbang fakodex-demo@tamboui/tamboui`
- JBang first script docs: https://www.jbang.dev/documentation/jbang/latest/first-script.html
