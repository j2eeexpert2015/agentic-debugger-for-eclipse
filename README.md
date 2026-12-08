# <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/logo-dark.svg"><img src="docs/images/logo-light.svg" alt="" width="56" height="56" align="absmiddle"></picture> Agentic Debugger for Eclipse IDE

**AI-driven debugging. Real runtime evidence.**

[![Latest release](https://img.shields.io/github/v/release/j2eeexpert2015/agentic-debugger-for-eclipse?include_prereleases&label=release)](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/releases)
[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)
[![Release build](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/actions/workflows/release.yml/badge.svg)](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/actions/workflows/release.yml)

> [!IMPORTANT]
> **Tested on Windows only (Windows 11, Eclipse 2025-12 and 2026-09, JDK 21 and 25). Linux and macOS are not tested
> yet and may not work as described.**

**Preview:** every release is a pre-release build (`v1.0.0-build.N`) until 1.0.0 is called stable; expect changes.

Your AI agent debugs your code with Eclipse's **real debugger**, instead of guessing from the source.

- **Debugs:** Java applications, JUnit 5 tests, Spring Boot applications (including real HTTP requests)
- **Agents:** Claude Code (in a terminal) · GitHub Copilot Chat (inside Eclipse)
- **The agent:** starts the program or test, sets breakpoints, waits for stops, reads variables, steps through the code
- **You see:** every step live in Eclipse, and an HTML report of each investigation
- **Safe:** the agent touches only the breakpoints and launches it created, never yours, and cleans up after itself
- **No extra AI model:** it works with the agent you already use, through MCP

Wrong total, failing test, an endpoint returning 400? Describe the symptom; the agent finds the line and the values
that cause it.

*An independent open-source project, not affiliated with or endorsed by Anthropic, GitHub, Microsoft or the Eclipse
Foundation.*

## Requirements

| | |
|---|---|
| Eclipse | 2025-12 or later: *Eclipse IDE for Java Developers* or *Eclipse IDE for Enterprise Java and Web Developers* |
| Java | JDK 21 or later |
| Agent | Claude Code, or GitHub Copilot for Eclipse 0.22 or later |
| Operating system | Windows (tested). Linux and macOS: not tested yet |

## How it works

Your agent (Claude Code or Copilot) → the plugin's **MCP server** (started by the agent) → a **bridge on your own
machine** (127.0.0.1 only, with a private token) → **Eclipse's Java debugger**.

- Nothing leaves your machine: the plugin sends nothing over the network and has no AI model of its own.
- Your agent decides what to do; the plugin carries it out with the Eclipse debugger and records every step.

## Install

### Online (recommended)

1. In Eclipse: **Help → Install New Software… → Add…**
2. Location: `https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/` → **Add**.
3. Tick **Agentic Debugger for Eclipse IDE** → **Next** → accept the license (Apache-2.0) → **Finish**.
4. Eclipse asks whether to trust the content. The plugin is not signed yet: tick it → **Trust Selected**.
5. Restart Eclipse.

New versions: **Help → Check for Updates**.

### Offline (when your network blocks the site above)

1. On the [Releases page](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/releases), open the newest
   release (`v1.0.0-build.N`, the highest N) and, under **Assets**, download `agentic-debugger-update-site-<version>.zip`.
   Not *Source code (zip)*.
2. In Eclipse: **Help → Install New Software… → Add… → Archive…** → select the zip (do not extract it) → **Add**.
3. Continue with steps 3-5 above.

New versions: download the new zip and install it the same way (**Check for Updates** does not find them).
To check the download: `certutil -hashfile <zip> SHA256` must print the value listed for it in the release's
`SHA256SUMS.txt`.

After installing, open **Window → Preferences → Agentic Debugger**: the setup check lists anything to fix. Then set
up your agent below.

## Use with Claude Code

1. **Window → Preferences → Agentic Debugger → Claude Code → Set up.** This registers the plugin's MCP server with
   Claude Code. In the **Skill** section of the same page, **Install** adds the optional `eclipse-debugger` skill.
2. Keep Eclipse running with your project imported. In a terminal, start `claude`; `/mcp` lists `eclipse-debugger`.
3. Describe the symptom and ask Claude to debug it, for example:

   > My orders API returns 120.00, but I expect 108.00. Debug it in Eclipse and find the cause. Do not change the
   > source code or other running applications.

<details>
<summary>Registering by hand, or with another MCP client</summary>

The plugin keeps the MCP server in `%USERPROFILE%\.eclipse-agentdebug\agentic-debugger-mcp.jar`, refreshed at every
Eclipse start. For Claude Code:

```cmd
claude mcp add --transport stdio --scope user eclipse-debugger -- "C:\path\to\java.exe" -jar "%USERPROFILE%\.eclipse-agentdebug\agentic-debugger-mcp.jar"
```

Any other MCP client that starts stdio servers: command `java` (21 or newer), arguments `-jar <path to the jar>`. The
server connects to Eclipse on port **8765**; when Eclipse uses another port, set `AGENTDEBUG_PORT` for the server.
</details>

## Use with GitHub Copilot

1. Install GitHub Copilot for Eclipse (0.22 or later) and sign in.
2. **Approve the server once:** Window → Preferences → Agentic Debugger → **GitHub Copilot** shows
   "Server approved in Copilot: ✖ Not yet" → **Open Copilot's MCP page** → select *Agentic Debugger for Eclipse IDE* →
   **Approve**. Restart Eclipse afterwards.
3. On the same page, **Agentic Debugger agent → Install** (for all workspaces).
4. In Copilot Chat, choose **Agentic Debugger** in the mode list (next to Ask, Agent, Plan) and describe the symptom.

By default only the Agentic Debugger agent can use the debugger tools, and it runs them without asking each time;
Copilot's own Ask and Agent modes keep working as before. To let every Copilot mode use them (Copilot then asks
before each one), untick *Only the Agentic Debugger agent, without asking each time* on that page.

## What you get

- **Debugger control:** start Java programs, JUnit tests and Spring Boot applications in debug mode; line,
  conditional and exception breakpoints; tracepoints; step into, over and out; pause, resume, restart; step filters.
- **What the agent sees:** threads, stack, variables (nested objects too), program output, JUnit results, and a Spring
  Boot application stopped at a breakpoint while the agent sends it an HTTP request (for example with `curl`).
- **Agent Activity:** a live view (or its own window) with what the agent is doing, where the program is paused and
  the values there, then the agent's conclusion.
- **Session report:** every investigation as one HTML file, in the project's `debug-reports` folder (the agent tells
  you the path). Add `debug-reports/` to `.gitignore` if you do not want to commit reports. Switch reports off with
  `AGENTDEBUG_REPORT=off`, or send them to one folder with `AGENTDEBUG_REPORT_DIR`.

## Privacy and safety

- **Reports and Agent Activity stay on your machine.** They contain values from your program (variables, output, HTTP
  bodies). Values whose names look secret (password, token, secret, API key, authorization and similar) are shown as
  `******`, but other values are not: check a report before you share it.
- **Your breakpoints and launches are never changed.** The agent changes only what it created, and removes it when the
  investigation ends.
- **Code the agent runs in your program** (expressions, tracepoints) can be set to need your approval: Window →
  Preferences → Agentic Debugger → *Ask before running expressions and tracepoints*.
- **The bridge** listens on 127.0.0.1 only and accepts only callers with the private token kept in
  `~/.eclipse-agentdebug`.
- **The conversation (Claude Code).** In a conversation that used the eclipse-debugger skill, your prompts and replies,
  the agent's answers and the shell commands it runs are shown in Agent Activity and the report (secret-looking values
  in commands are masked). They come from hooks in the skill, sent only to 127.0.0.1 with a private token. Switch it
  off on Preferences → Agentic Debugger → Claude Code.

## Updating

Install the new version (online: **Help → Check for Updates**; offline: the new zip, as in
[Install](#offline-when-your-network-blocks-the-site-above)) and restart Eclipse. The MCP server and the skill are refreshed
from the plugin when Eclipse starts; start a **new** Claude Code session afterwards (a running session keeps the old
server). A skill file you edited yourself is kept, and the new version is put next to it as `SKILL.md.new`.

## Troubleshooting

Start with **Window → Preferences → Agentic Debugger**: the setup check runs when the page opens and lists anything to
fix. A problem also shows as "Agentic Debugger: … to review" in Eclipse's status bar. **Copy report** gives the full
details for an issue.

| Problem | What to do |
|---|---|
| Eclipse cannot reach the update site | Your network blocks it: use the offline install |
| "No items found" when installing from the zip | You picked GitHub's *Source code (zip)*; download `agentic-debugger-update-site-<version>.zip` |
| Plugin missing after installing | Help → About Eclipse IDE → Installation Details → Installed Software; restart Eclipse |
| Claude cannot reach Eclipse | Keep Eclipse running with the project imported; `/mcp` must list `eclipse-debugger`; close other Eclipse instances that use the same port |
| Old behaviour after an update | Exit every Claude Code session, start Eclipse normally once, then start a new Claude Code session |
| Copilot shows the server as *Denied* | Approve it again (step 2 above); Copilot asks again when the server's command changes, for example after an Eclipse update on Linux/macOS |
| "Restart Eclipse to finish the Copilot setup" | Approving the server switches our tools on for Copilot's Agent mode; the restart switches them off again |
| *Agentic Debugger* missing from Copilot's mode list | A Copilot issue: open **Configure Agents…** in that list once and close it ([details](docs/user/copilot-mode-list-bug.md)) |
| "Unknown investigationId … Refused" in the chat | The agent mistyped its investigation ID; nothing was changed and it normally retries |
| A breakpoint never stops | The line has code, the right application is launched, a condition is valid there |
| The agent names a cause without debugging | Ask it explicitly to debug in Eclipse; the session report shows what it actually did |

## Uninstall

1. Window → Preferences → Agentic Debugger → Claude Code → **Remove** (removes only the plugin's own Claude Code
   entry, never other entries).
2. Help → About Eclipse IDE → Installation Details → Installed Software → select **Agentic Debugger for Eclipse IDE**
   → **Uninstall**, then restart Eclipse.

## Feedback and issues

Found a bug or have an idea? Open an issue on
[GitHub Issues](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/issues). For a setup problem, paste the
**Copy report** text from Window → Preferences → Agentic Debugger; attach a session report only after checking it
holds nothing private.

## Documentation

| For | Documents |
|---|---|
| Using the plugin | [Features](docs/user/features.md) (everything it does, by area) · [Install from GitHub Releases](docs/user/install-from-github-releases.md) · [Copilot mode list bug](docs/user/copilot-mode-list-bug.md) · [Changelog](CHANGELOG.md) · [Releases](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/releases) |
| Contributing and developing | [Contributing and developer handbook](CONTRIBUTING.md) (set up, build, test, change) · [Feature-to-code map](docs/developer/feature-code-map.md) · [Handoff](docs/developer/handoff.md) · [Agent instructions](AGENTS.md) · [Status and tracking](STATUS.md) |
| Design and decisions | [Designs](docs/design/README.md) · [Architecture decisions](docs/developer/decisions.md) · [Feature catalog and research](docs/developer/feature-roadmap.md) · [Copilot integration notes](docs/developer/copilot-integration-notes.md) |
| Testing and releases | [Test plan](docs/testing/test-plan.md) · [Integration tests](docs/testing/integration-tests.md) · [UI tests](docs/testing/ui-tests.md) · [Debugger test evidence](docs/testing/capabilities.md) · [CI and releases](docs/release/ci.md) · [Release checks](docs/release/release-checks.md) |

## License and trademarks

Licensed under the [Apache License, Version 2.0](LICENSE). Copyright 2026 Ayan Dutta; see [NOTICE](NOTICE).

Claude and Claude Code are trademarks of Anthropic. GitHub and GitHub Copilot are trademarks of GitHub, Inc. Eclipse
is a trademark of the Eclipse Foundation. This project is not affiliated with or endorsed by any of them.
