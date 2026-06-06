# Rebels TUI

A JBang-powered Java terminal UI prototype inspired by the architecture of `rebels-in-the-sky` and the visual direction in `PLAN.md`.

The app is intentionally a single-file prototype for now:

- TamboUI low-level runner and direct buffer rendering
- animated procedural dot-matrix sphere logo
- centered splash/welcome layout
- bottom bordered prompt with labels
- prompt editing, command submission, help popup, and quit confirmation
- transparent background by default, optional tinted purple mode

## Run

```bash
jbang main.java
```

Use a real terminal rather than an IDE console. A 120×36 or larger terminal is recommended; the minimum supported size is 90×28.

## Shortcuts and commands

| Input | Behavior |
|---|---|
| `Ctrl+C` | Exit immediately |
| `?` or `Ctrl+O` | Toggle help popup |
| `Esc` | Clear prompt, or open quit confirmation when prompt is empty |
| `Enter` | Submit prompt command |
| `help` | Open help |
| `clear` | Clear command log |
| `theme` / `theme tinted` | Enable purple background fill |
| `theme transparent` | Return to transparent/default mode |
| `logo slow` / `logo fast` | Adjust animation speed |
| `quit` | Exit or confirm exit |

## Notes

Terminal transparency is controlled by your terminal emulator. By default, the app avoids painting a full-screen background so your terminal theme/opacity can show through.
