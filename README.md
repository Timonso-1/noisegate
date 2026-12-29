<p align="center">
  <img src="docs/icon.png" width="128" alt="Noisegate logo">
</p>

<h1 align="center">Noisegate</h1>

<p align="center">
  Client-side chat filter for Minecraft 26.3 and 26.4.1 (Fabric).<br>
  Named after the audio effect that mutes everything below a threshold, so only the signal gets through.
</p>

<p align="center">
  Made by <a href="https://github.com/Timonso-1">Timonso</a>. If you like it, leave a star.
</p>

<p align="center">
  <a href="https://github.com/Timonso-1/noisegate/actions/workflows/ci.yml"><img src="https://github.com/Timonso-1/noisegate/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

## Features

- **Rules** that hide, censor, replace or highlight messages, or always let them through
- **Matching** by text, whole word, start, exact line or regex, for player chat, system messages or both
- **Several patterns** per rule and window, one in each line
- **Long history**: 16384 lines instead of 100 (off by default)
- **Search** through the messages of the session
- **Lock** in the open chat: unlocked windows are moved and resized right there
- **Profiles**: switch between your own sets of rules and windows, choose what a new profile starts with and which rules, windows and settings you take over from another one; every server remembers your choice, "Standard" applies everywhere else
- **Export and import**: choose rules and tabs, share them as a code, see what is new before importing
- **Right click** on a message to copy it (with a short confirmation), make a rule from it or hide the player
- **Evasion check** that also finds spellings such as `b4d`, `b.a.d` or `bäd`
- **Live preview** in the rule editor: type a message and see what the rule does to it
- **Deck**: your own buttons with an item icon that send a message or command, like a stream deck inside the game, as a grid or a wheel and with own hotkeys (off by default)
- **Chat tabs** with their own filters, colours and a counter for unread messages
- **Chat windows** that can be placed anywhere, for example for team chat, joins or deaths
- **Boxes with tabs**: several windows, or a window and the main chat, share one place
- **Repeats** are merged into one line with a counter
- **Log** of everything that was hidden or changed, so nothing gets lost
- **Timestamps**, optional, with 12 or 24 hours, seconds and any colour
- **Statistics** for today and for all days, with your own numbers apart from those of the whole chat

Hover texts, links and colours of a message stay intact when a part of it is changed.

## Screenshots

Chat windows with their own filters and colours, placed freely on the screen (names of the server and of other players are covered):

<img src="docs/screenshots/chat.png" alt="Minecraft with separate windows for team chat, private messages, joins, deaths and spam next to the main chat">

The settings:

<img src="docs/screenshots/settings.png" alt="Settings page Tabs and windows with the main chat, two chat windows and a tab, each with its switches">

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.3 or 26.4.1.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api), [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) and the Noisegate jar for your Minecraft version from the [releases](https://github.com/Timonso-1/noisegate/releases/latest) into the `mods` folder.
3. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings button to the mod list.

## Usage

Open the settings with <kbd>N</kbd>, with `/noisegate` or with the gear next to the chat tabs.
Three example rules are included and switched off.

To use the deck, switch it on in the settings under "Deck" and add buttons. <kbd>B</kbd> opens it, <kbd>1</kbd> to <kbd>9</kbd> press the first buttons, and the title bar moves it. Every button can also get its own key, which sends its message right away while playing. The deck can also open as a wheel like the one for emotes: hold <kbd>B</kbd>, move the mouse towards a button and let go. With "Toggle" instead of "Hold", a tap opens the wheel, a click sends and another tap closes it. It can also stay on the screen, where it is clickable while the chat is open. Two buttons cannot have the same name. There is a pause of one second between two messages, so the server does not take it for spam.

The statistics are kept in `config/noisegate-stats.json`. The file holds numbers and the names of rules and chats, never messages.
Private messages you send are counted for `/msg`, `/tell`, `/w`, `/pm` and `/r`, received ones show up in the count of their chat window.

Rules run from top to bottom:

| Action | Effect |
|---|---|
| Hide | The message only appears in the log, later rules are skipped |
| Censor | The match becomes `***` |
| Replace | The match becomes your own text |
| Highlight | The match is coloured and the line gets a marker |
| Always show | Later rules are skipped |

| Match | Pattern | Finds | Does not find |
|---|---|---|---|
| Contains | `gold` | `Goldbarren` | `silver` |
| Whole word | `gold` | `my Gold!` | `Goldbarren` |
| Starts with | `[Shop]` | `[Shop] Sale` | `The [Shop]` |
| Exact | `gg` | `GG` | `gg wp` |
| Regex | `buy\|sell` | `I sell iron` | `trade` |

"Starts with" and "Exact" look at the whole line, including a name such as `<Steve>`.

`{player}` in a pattern stands for your own name.

### Chat windows

A window is a tab with its own place on the screen. Open "Arrange" with the button next to the chat tabs or on the
"Tabs & windows" page. Drag a window to move it, pull its corner to resize it and right-click it to edit it.
In the open chat an unlocked window can be grabbed anywhere. New messages always appear at its bottom edge.
Windows snap to the edges of the screen and to each other. The editor shows how many of the latest messages match.

The main chat always exists. It can be moved and resized in the same way, a right-click puts it back to its original place.
Every other tab and window can be switched off without deleting it.

Drag a window onto the title of another one, or of the main chat, to put both into one box with tabs, for example joins and deaths.
With the chat open a click on a tab switches between them, and pulling a tab out of the title gives it its own place
again. On the "Arrange" screen, pull a name out of the box instead.
While the chat is closed, the box shows the tab that was chosen last.

Messages in a window disappear from the normal chat unless "Main chat too" is switched on. Tabs have the same switch:
it is on at first, and switching it off leaves their messages to the tab alone.
While the chat is open, every window shows its frame and name, even if it is empty.
Links, commands and hover texts work in windows as well, and the mouse wheel scrolls them.

| Command | Effect |
|---|---|
| `/noisegate` | Opens the settings |
| `/noisegate toggle` | Turns the filter on or off |
| `/noisegate reload` | Reads `config/noisegate.json` again |

Many servers send player chat as system messages. If a rule for "Players" does not match there, set it to "All messages".

## Build

```bash
./gradlew build                                       # jars in fabric-*/build/libs, runs the unit tests
./gradlew :fabric-26.4:runClient                      # starts the game with the mod
./gradlew :fabric-26.4:runProductionClientGameTest    # plays through the mod and takes screenshots
```

Requires Java 25.

## Structure

| Package | Content |
|---|---|
| `core` | Rules, matching and tabs. Does not use Minecraft, so it is covered by unit tests |
| `config` | Reads and writes the JSON file |
| `chat` | Applies the rules to incoming messages |
| `gui` | Settings screens and tab bar |
| `mixin` | The single hook into Minecraft's chat |

The code in `src/` is shared by all Minecraft versions. The folders `fabric-26.3` and `fabric-26.4` only contain
the version numbers and the few classes that differ (`compat`).

## Made with AI

The code, the logo and the texts of this mod were created with Claude, an AI by Anthropic.
The ideas, the decisions and the testing on real servers came from [Timonso](https://github.com/Timonso-1).
He also reviewed the code.

## License

[GPL-3.0](LICENSE)
