# Branding: logo, tagline and where they go (OPEN-103)

Agreed with Ayan on 3 Dec 2026: the **Runtime Trace** mark (refined from a ChatGPT concept, mockup v2) and the tagline
**"AI-driven debugging. Real runtime evidence."** The mockup Ayan approved is kept next to this note:
[branding/logo-mockup.html](branding/logo-mockup.html) (open it in a browser).

## The mark

The program's path, step by step, down to the line where it stops: blue step (start), purple step (the agent's step),
red step with a ring (the stop). It matches what Agent Activity draws (Timeline, Runtime sequence) and names no AI
provider or IDE, so the same mark can serve "for IntelliJ IDEA" and "for Java (VS Code)" later; only the subtitle
changes.

| Colour | Light | Dark |
|---|---|---|
| Blue (steps, path) | `#2563eb` | `#60a5fa` |
| Purple (the agent's step) | `#7c3aed` | `#a78bfa` |
| Red (the stop) | `#e11d48` | `#fb7185` |
| Guides | `#cbd5e1` | `#475569` |
| Tile, tile border | `#ffffff`, `#d5dfea` | `#152238`, `#2d3b50` |

Sizes: the full mark (tile, guides, three steps) from 64 px up. Below that, separate drawings without tile and guides:
32 px (three steps, ring kept) and 16 px (two steps down to the red step). Fallback for 16 px if the trace does not
read in Eclipse: the red breakpoint dot with a white "continue" chevron. All of them are drawn in the mockup.

Rules: original drawings only; never the Eclipse, Claude, Anthropic, GitHub or Copilot marks, in the logo or next to it
(the README says the project is not affiliated with them).

## Files

| File | For |
|---|---|
| `docs/images/logo-light.svg`, `logo-dark.svg` | README header (GitHub picks one by the viewer's theme) |
| `docs/images/social-preview.png` (1280×640) | The card shown when the repository link is shared |
| `docs/images/logo-square.png` (512×512, transparent corners) | Avatars, listings, the website |
| `docs/design/branding/logo-mockup.html` | The approved mockup: every size and place, light and dark |

The social card prints `github.com/j2eeexpert2015/agentic-debugger-for-eclipse`; make it again if the repository moves
to an organization.

## Where each piece goes

| # | Place | What | Who, how | When |
|---|---|---|---|---|
| 1 | README header on GitHub | Logo (light/dark) beside the title, tagline under it | This change (`README.md`) | Now |
| 2 | Repository social preview | `social-preview.png` | Ayan: repo **Settings → General → Social preview → Edit → Upload an image** | After merging |
| 3 | Repository "About" | Description, website, topics (below) | Ayan: the ⚙ next to **About** on the repo page | After merging |
| 4 | Organization avatar | `logo-square.png` | Ayan, if the repository moves to an organization | With the move |
| 5 | learningfromexperience.org, course pages, YouTube and Udemy material | `social-preview.png` or `logo-square.png`, the tagline | Ayan | Any time |
| 6 | Update site page (`https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/`) | Logo and tagline at the top of the page | Code: the page is written by `.github/workflows/update-site-pages.yml` (logo inline) | Done (OPEN-104) |
| 7 | Inside Eclipse | 16 px icon on the Agent Activity view tab and window title bar and on the project menu "Agentic Debugger"; 32 px image for the feature in Help → About | Code: PNG icons (with `@2x`) in `eclipse-plugin/icons/`, `plugin.xml`, `ActivityWindow`, feature branding (`about.ini`); UI test UI-06h | Done (OPEN-104); the Show View category keeps Eclipse's folder icon (it takes none) |
| 8 | Eclipse Marketplace listing | `logo-square.png`, tagline | Ayan | When the plugin is listed |
| 9 | IntelliJ IDEA plugin, VS Code extension | Same mark, own subtitle | Decide when those are published | Later |

Eclipse shows one icon file for light and dark themes, so the in-Eclipse icons use mid-tone colours that read on both:
blue `#3b82f6`, purple `#8b5cf6`, red `#f43f5e` (sources `docs/images/icon-16.svg`, `icon-32.svg`; approved mockup of
the places: [branding/icons-mockup.html](branding/icons-mockup.html)).

## Repository "About" text

- **Description:** AI-driven debugging. Real runtime evidence. Your AI agent (Claude Code, GitHub Copilot) debugs Java,
  Spring Boot and JUnit with Eclipse's real debugger through MCP.
- **Website:** `https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse#install`
- **Topics:** `eclipse-plugin`, `eclipse-ide`, `mcp`, `model-context-protocol`, `claude-code`, `github-copilot`, `java`,
  `debugging`, `spring-boot`, `junit`, `ai-agents`
