# Working on the plugin

How the plugin is put together, and how to try it against a copy of the website on your own
machine. What it does for a player is in the [README](README.md).

The plugin is written beside the website, whose code is not public, and copied here for each release.

## How it works

| File                                                 | What it does                                                                                                                                           |
| ---------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `SpoonedPlugin`                                      | Lifecycle, the logged-in account and its session, and what the panel shows. All state is on the client thread.                                         |
| `EventSender`                                        | Sends claims, big drops, kill counts and logouts as the player's settings allow, tries again later, and keeps the last few for the panel.              |
| `PanelActions`                                       | What each press in the panel does.                                                                                                                     |
| `DropWatcher`                                        | Loot, collection log and kill time events from the game, turned into claims for tiles that take them, and into big drops for a player who shares them. |
| `PetNames`                                           | Which new collection log item or untradeable drop is the pet that the game's pet message announced.                                                    |
| `SeenWatcher`                                        | Laps, raid clears, combat tasks, diaries, loot value and player kills, for tiles that count them: sessions and their claims.                           |
| `SeenWatch`, `SeenKind`                              | Which of those the tiles of the events being played ask for, and with which settings.                                                                  |
| `SeenChat`                                           | Parses the game's lap, raid, combat task and diary lines. Each pattern says where its wording comes from.                                              |
| `PlaySession`, `RaidClears`, `PlayerKills`           | A session from its first lap, task, drop or kill to its end; raid clears and the deaths since going in; each player kill counted once.                 |
| `Diaries`, `CombatTasks`                             | The diaries and combat tasks already complete at login.                                                                                                |
| `Shots`, `Camera`                                    | Which of a claim's screenshots are kept and in what order; taking them and their double takes.                                                         |
| `SeenRecords`, `SeenLines`                           | The record a claim of play carries, field for field; the chat lines and the panel's session box.                                                       |
| `EventCodeDays`                                      | Event codes that change at 00:00 UTC: asking for the new one and saying it in chat.                                                                    |
| `PairingFlow`                                        | Pairing: the request, the long-poll for approval, storing the token.                                                                                   |
| `NewsFeed`                                           | The news long-poll, the boards refresh, and the chat lines and notifications they cause.                                                               |
| `SpoonedApi`                                         | The HTTP API, on RuneLite's `OkHttpClient`. Listeners are called on the client thread.                                                                 |
| `Session`, `Watch`                                   | The server's response about a character, the items and bosses worth sending because of it, and what counts as a big drop.                              |
| `Boards`, `News`, `Messages`                         | Response and request bodies, field for field.                                                                                                          |
| `Plays`                                              | The parts of a board that only one event type has, field for field.                                                                                    |
| `Names`                                              | Item and boss names normalised the way the server compares them.                                                                                       |
| `GameChat`                                           | Parses kill count, kill time, collection log, pet and pickpocket messages.                                                                             |
| `KillTimes`                                          | Pairs a kill time with the boss from the kill count line of the same tick, and decides whether it can still count for the team.                        |
| `Worlds`                                             | Which worlds' play counts: not Leagues, Deadman and the like.                                                                                          |
| `RecentDrops`                                        | Stops a drop that arrives as loot and as a collection log line being claimed twice.                                                                    |
| `Pairing`                                            | A pairing request: an id, a secret and the code the player checks in the browser.                                                                      |
| `Account`                                            | The character's name, and its account hash after SHA-256.                                                                                              |
| `Screenshots`                                        | The next frame as a PNG in memory, taken the way the Screenshot plugin takes it.                                                                       |
| `Outbox`                                             | In-memory retry queue for events that could not be sent.                                                                                               |
| `SentEvent`, `SendResult`                            | An event that was sent and what became of it, for the panel's list.                                                                                    |
| `ChatLines`, `NewsLines`                             | The chat lines for a sent event and for news.                                                                                                          |
| `EventCodeOverlay`                                   | The event code and the date and time, at the top of the game screen.                                                                                   |
| `SpotlightOverlay`, `Spotlight`                      | The card for a big moment at the top of the game screen, and what it says.                                                                             |
| `PinnedTilesOverlay`, `Pins`                         | The pinned box on the game screen, and the pins saved in the plugin's config: tiles, or whatever the team is on.                                       |
| `SpoonedPanel`                                       | The sidebar panel: header, pairing card, the list of bingos and recently sent events.                                                                  |
| `BingoCard`                                          | One bingo in the panel's list.                                                                                                                         |
| `BingoTabs`                                          | For a live bingo: the team card, the tab strip and which tab is selected.                                                                              |
| `RandomEventBox`                                     | The box over the tabs while a random event runs: its time left, the team's progress, what it pays.                                                     |
| `BoardTab`                                           | The first tab of a bingo and of a Broadside: the board, the list of what is still to do, and the waters.                                               |
| `BountiesTab`, `WeekTab`, `ContractsTab`, `TrailTab` | The first tab of each other event type.                                                                                                                |
| `StandingsTab`, `ClaimsTab`                          | The other two tabs, the same for every event type.                                                                                                     |
| `TileCards`                                          | The parts of a tile's card that the first tabs share: its picture and name, the player's claim, its links.                                             |
| `Opened`                                             | Which bounty, clue or contract the player has opened in each event.                                                                                    |
| `Squares`                                            | Numbered squares painted as one component: which was clicked, and which opens on the website.                                                          |
| `BoardGrid`, `TrailPath`, `WatersMap`                | The team's board, the trail it walks, and each team's waters. The wanted list is in `BountiesTab`.                                                     |
| `Pictures`                                           | The game's own item pictures and skill icons, from RuneLite, in shades of one colour.                                                                  |
| `PanelPaint`                                         | Shared colours, fonts and drawing for what the panel paints itself.                                                                                    |
| `ClaimStatus`                                        | A claim's status, with the colour and icon the Claims tab shows for it.                                                                                |
| `PanelComponents`, `PanelIcons`                      | Shared Swing building blocks, and the small icons drawn in code.                                                                                       |
| `Countdown`                                          | Durations as the panel shows them: "Ends in 3 days", "12m".                                                                                            |

### Pairing

Nothing is typed. When the player presses Pair, the plugin makes a request of its own (`Pairing`):
a random id, a random secret and a six-character code, all from `SecureRandom`. It gives them to
the website (`POST /plugin/pairing/start`) and opens the website's approval page in the browser,
with the id in its address. The player checks that the page shows the code the panel shows, and
approves. Meanwhile the plugin asks whether the request was approved (`POST /plugin/pairing/wait`),
held by the website for up to 20 seconds at a time like the news, and with the secret collects a
token of its own, once. The token is kept in RuneLite's settings (hidden) and sent with every
request. A player whose browser did not open types the panel's code on the website instead, on any
device. Unpairing, from the panel or the website, stops the token working. Until Pair is pressed
the plugin makes no request at all.

Each RuneLite profile has settings of its own, so each is paired on its own. A switch of profile, like
unpairing, drops everything that belongs to the old pairing: answers still to come, events waiting to
be sent again, and sessions in progress. Turning the plugin off calls off screenshots still to come as
well, so nothing is sent afterwards.

### Accounts

People often play more than one character. Each request names the character logged in and a key
for its account: RuneLite's account id, scrambled with SHA-256, so the website can tell accounts
apart (and notice a name change) without learning RuneLite's id. The website verifies a sign-up
when the character it names logs in with the plugin of the person who signed up. The panel says
when a bingo is waiting on another of the player's characters.

### Where drops come from

RuneLite's Loot Tracker reports kills from the game server's own record of them, and loot from
chests and activities by name. While the Loot Tracker is off the plugin reads the server's record
itself. The collection log's message and popup name new items, pets among them, and a few drops
are announced only in chat. A pet the player has had before is not new to the collection log, so the
game's untradeable drop line names it. Loot another plugin hands the Loot Tracker is left alone, and
so is a chat line another plugin writes as if it were the game's.

### Play beyond drops

The session response names the tile parts that count play the plugin sees (`seen`): laps, raid
clears, combat tasks, diaries, loot value, player kills and Last Man Standing kills. The plugin
watches for a kind only while one of those asks for it, and records only what one of them counts:
laps of the course a tile names, clears of its raid, tasks of its tier or harder, loot from its
source, kills in the Wilderness where it asks for that. The website decides which tile a record
fills. The plugin records and submits. A tile that counts only kills of rival teams' players is not
in `seen`: the plugin never sends who was killed, so players submit those on the website.

Laps, combat tasks, loot and kills come in sessions (`PlaySession`), one per kind and, for laps, per
course. A session runs from the first lap, task, drop or kill until a logout, a world hop, the
event's `sessionMinutes` with nothing new, a press of **Submit now** under the tile in the Board
tab, the end of an event it counts for (`ended: "idle"`), or as much as one claim can carry
(`ended: "full"`: 500 drops or about 180 KB of loot, 200 tasks or kills). It is then one claim,
with a record of what it saw (`SeenRecords`). Sessions are kept in memory only. A raid clear and a
diary are each a claim of their own, at once.

Only the game's own chat lines are read (GAMEMESSAGE and SPAM, plus the friends chat notification that
Chambers of Xeric's completion comes as, and the message box, MESBOX, that tells of a completed
diary), so no other player can write one. Deaths in a raid are
`ActorDeath` on the player's own character since going into an instance: every raid is one, entered
from a lobby that is not. Diaries and combat tasks complete at login are read from the game's varbits
and varps, a few ticks in, and are then never claimed: with the game's setting for repeat completions
on, an old task is announced as a new one is. A player kill is seen by its loot (RuneLite's
`PlayerLootReceived`), by a new loot key in the inventory, or by Last Man Standing's own count of
kills (`BR_KILLCOUNT`), and `PlayerKills` counts it once. The game's Wilderness varbit says where it
was. Loot is the Loot Tracker's, as for drops, priced with
`ItemManager.getItemPriceWithSource(id, false)`: RuneLite's own Grand Exchange price, never the
wiki's, which RuneLite uses by default.

Screenshots (`Shots`): a session keeps its first and its latest, a raid clear or a diary its
completion, a loot session its biggest drops worth the tile's `shotsFrom`. Where the event sets a
double take, each kept one gets a second screenshot that many seconds later (`Camera`), and the
event code on screen shows seconds so the two differ. One claim carries at most four pictures and
24 MB, as `file`, `file1`, `file2` and `file3`, in the order of `record.shots`.

### News and the board

While the character is on a team in a running bingo, the plugin keeps one request for news open
(`POST /plugin/news`). The website holds it until there is news for the person, a mod's decision
or a teammate's tile, or for 25 seconds with none, and the plugin asks again at once with the
cursor it was given, so nothing is told twice. That is how a decision reaches chat within a second
or two without the plugin asking every few seconds. If the website cannot be reached it waits, 5
seconds and doubling to a minute, before asking again.

The panel's tabs come from `POST /plugin/board`, asked for when the bingo starts, after news, after
a claim is made, and once a minute while playing, since other teams' tiles bring no news. The
website works out every word the panel shows (a tile's progress, a team's place, the gap to the
next team), so the plugin draws what it is given and works nothing out.

The first tab is the event type's own. A board carries one of `bounties`, `week`, `contracts`,
`trail` or `broadside` (`Plays`), or none of them for a bingo, and `BingoTabs` picks the tab by which
it is. Each has what only that event type needs, such as where each team is on a trail; the tiles,
the standings and the claims are the same in all of them.

A tile's picture arrives as an item id or a skill's name, and RuneLite's `ItemManager` draws it, so no
picture is downloaded. `Pictures` keeps how light each pixel is and gives it the colour of the tile's
state, as the website does.

Two kinds of pin are saved (`Pins`): a tile's id, and for a bounty, a clue or a week `@followed`,
which shows whatever the team is on now (`followed` in the board) and so moves on when the team does.

"I'm hunting this tile" and "Stop hunting" in a tile's card send `POST /plugin/hunts`, which tells
the team as the website's own button does, then ask for the board again. Pinning a tile sends
nothing: hunting is for the team, a pin only for the player's screen.

### Big drops

"Share my big drops" is off until the player switches it on, and its state goes with every session
and board request so the event's organizers can see how many share. While it is on, each item of a
drop that no tile of a running event counts is priced with RuneLite's own Grand Exchange price, the
whole stack, and sent as `big_drop` when a running event that posts big drops would take it (worth at
least its `minGp`). A drop a tile counts is a claim and never a big drop. A pet is sent whatever its
value, to an event that posts pets: the game's message for a pet the player received, then the
collection log's name for it (`PetNames`). A duplicate pet, which the player does not get, is not
sent. No screenshot goes with a big drop. The website decides again, event by event, and its answer
names the events that posted it, which the chat says.

### Addresses

The plugin calls one website, `https://spooned.rs`, which is a constant in `SpoonedApi`. Every
address it calls or opens in the browser is built there from that constant and path segments
written in the plugin. Three pages also take values from the server's answers: a bingo's page (its
two slugs), a tile on it (the tile's id) and the player's claims. Those values are added as single
path segments or query values, so they cannot change the host. The approval page carries the id of
the plugin's own request.

Only in developer mode, which is how `./gradlew run` starts the client and how no player's client
runs, the address comes from a hidden setting, so the plugin can be pointed at a local copy of the
website.

## Trying it out

1. Start a copy of the website on your machine (`pnpm dev` in the website's own repository).
2. From this folder, run `./gradlew run` (`gradlew.bat run` in PowerShell). It starts RuneLite in
   developer mode with this plugin loaded. Logging in to a development client with a Jagex account
   needs the steps in RuneLite's wiki, "Using Jagex Accounts".
3. Log in to any character and open the grey spoon (the Spooned test panel). Pick an event and a
   player on a team in it. The plugin is paired to that player's account and sends their
   character's name, whichever character you are logged in to, until you pick Myself again. It
   keeps playing as them after a restart.
4. Pick one of the event's tiles and press Fake it: the plugin is handed what the game would do to
   count toward the tile (a drop, a kill count line, a lap, a raid clear) and sends it to the
   website as in play. The buttons below make up what the website or the game would tell the
   plugin, and hand it to this plugin alone.

Playing as a player needs the website's development sign-in (`AUTH_DEV_LOGIN`), which the example
`.env` turns on; the website answers 404 without it, and refuses to turn it on in production. To try
the real way in instead, pick Myself, point the plugin at your copy
(`::spoon website http://localhost:5173`), press Pair in the plugin's panel, approve it in the
browser, and log in to a character signed up to a running event.

`./gradlew test` runs the unit tests; `./gradlew build` builds the plugin and runs them.

The panel shows its tabs only to a character logged in to a running bingo. To see them without
logging in, set `SPOONED_PANEL_SHOTS` to a folder and run `./gradlew test --tests
rs.spooned.SpoonedPanelTest`: the panel is drawn with each tab open and saved there as pictures.
`PinnedTilesOverlayTest` saves the box of pinned tiles the same way.

Tests have no game to draw item pictures, so every one of them is a plain disc. To see the real
ones, set `SPOONED_ITEM_PICTURES` to a folder of the game's pictures named by item id (`4151.png`).

The test folder also holds `::spoon` chat commands, loaded only by `./gradlew run`, that make the
events a real drop would and hand them to this plugin alone. They are never put on RuneLite's event
bus, where every other installed plugin would hear them. `::spoon lap 1216 Ardougne Rooftop` is a
lap, `::spoon game <line>` any line of the game's (a raid's, a combat task's),
`::spoon notice <line>` a notification line as Chambers of Xeric tells of a clear, `::spoon death` your
own death and `::spoon pk` a player kill. `SpoonedTestCommandsPlugin` lists them all.

## Conventions

- Java 11, tabs, braces on their own lines, the licence header on every file.
- RuneLite's own `OkHttpClient` and `Gson`, injected. No dependencies of our own: the plugin builds
  as `build=standard`, and `build.gradle` stays the template's.
- No sleeping, reflection or file access, and nothing that blocks the client thread.
- Comments say why, not what.
