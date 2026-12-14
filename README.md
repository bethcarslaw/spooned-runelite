# Spooned

The Spooned RuneLite plugin connects your game to the events you play in on
[spooned.rs](https://spooned.rs). When you get a drop that is on your event's board, the plugin
submits the drop as a claim with a screenshot, and a mod of your event checks the claim. You do not
have to stop playing to post a screenshot.

## What the plugin does

- **Submits your drops as claims.** A drop, a new collection log item or a kill time that
  counts for a tile on your event's board is submitted to the website as a claim. A kill time
  counts when it beats your team's best time at that boss, whether or not it is your personal
  best. No claim is approved automatically: a mod of your event checks every claim and its
  screenshot, then decides.
- **Counts laps, raid clears, combat tasks, diaries, loot and kills.** Only while a tile on your
  event's board counts one of these, the plugin watches for it:
  - laps of an agility course, from the game's own lap count;
  - raid clears (Chambers of Xeric, Theatre of Blood, Tombs of Amascut), with the game's completion
    time and how many times you died in the raid;
  - combat tasks, with their tier and points;
  - achievement diaries you complete (a diary that was already complete is never submitted);
  - what your loot is worth, at RuneLite's Grand Exchange price and at high alchemy;
  - how many players you kill, and which kills were in the Wilderness, but never who;
  - your kills in Last Man Standing.

  Laps, combat tasks, loot and kills are counted in sessions. A session starts with your first lap,
  task, drop or kill, and ends when you log out, hop worlds, do nothing new for the minutes your
  event sets, or your event ends. The whole session is then submitted as one claim, with a
  screenshot of the first and of the last. While a session runs, the tile in the Board tab shows
  what the session has counted, and **Submit now** ends the session early. A raid clear and a
  diary are each submitted at once, with a screenshot of the moment.

- **Counts your kills as they happen.** Where your event counts kills of a boss, the plugin sends the
  game's own kill count line, so the board moves at once. The official hiscores confirm every kill
  before it counts for good.
- **Takes a double take, where your event asks for one.** A few seconds after a claim's
  screenshot, the plugin takes a second screenshot of the same moment, so a mod sees the game move.
  The time on screen then shows seconds.
- **Tells you what happened to each drop.** A chat message names the tile the drop was submitted
  for and what the claim does for your team once a mod approves the claim. If the drop was not
  submitted, the chat message says why and what to do instead.
- **Tells you what a mod decided.** Within a second or two of a mod approving, rejecting or asking
  about one of your claims, a chat message tells you the decision and the mod's reason. You also
  get a RuneLite notification if you want one, and a chat message when a teammate completes a tile.
- **Spotlights the big moments.** When your team completes a tile, a line or the full board, when
  1st place changes hands with your team in it, when a random event starts, and when the event has an
  hour left or ends, a card drops in at the top of the game screen for six seconds, with a chat
  message. You choose which moments get a card, how long it stays and how it looks. Ten minutes after the
  first player says GZ on your drop on the event log, a chat message says how many people said GZ.
- **Keeps your stats current.** When you log out or hop worlds, the plugin tells your event, so
  your event can read your experience and kill counts from the official hiscores again. Where your
  event counts a boss's kill count, the plugin also sends the game's kill count line the moment it
  appears, so your progress moves at once. That progress waits for the official hiscores to
  confirm it, and only kills the hiscores confirm count in the final results.
- **Shows the event code on screen.** While your event is live, its event code and the
  date and time (UTC) show in one line at the top of the game screen. Every screenshot then shows
  which event the screenshot is for and when it was taken. Where your event has a new code each
  day, the plugin shows the new code from 00:00 UTC and tells you the new code in chat.
- **Shows where you stand.** The side panel lists the events your character is in, your team and
  how long is left. While an event is live, the panel has three tabs. The first is for the event
  type: a bingo's **Board**, or its **Still to do** list, closest to done first; a Bounty Hunter's
  **Bounties**; a Skill or Boss of the **Week**; the **Contracts** that are open; a Treasure
  **Trail**; or a Broadside's **Board** and waters. **Standings** shows every team's score and the
  record holders. **Claims** shows your claims from
  the game, the website and Discord, with the mod's decision and reason, and the big drops you
  shared. If your event allows appeals, a rejected claim links to the website to appeal it.
- **Tells your team what you are hunting.** Press **I'm hunting this tile** on a tile in the Board
  tab, or **I'm hunting this contract** on a contract, and your team sees it on the website and in
  the plugin. Press **Stop hunting** when you stop. Hunting a tile is separate from pinning it: a
  pin is only for your own screen.
- **Shares your big drops, if you switch it on.** With **Share my big drops** on, each drop worth
  at least your event's smallest big drop is posted in your event's Discord server, as a line of
  text with no screenshot. A drop a tile counts is submitted as a claim instead. A big drop is not
  a claim and scores nothing.
- **Takes your starting screenshots.** Some events ask for a screenshot from before you start a
  tile, such as your bank with nothing saved up. Open what the tile asks to see in the game, then
  press **Take the starting screenshot** on the tile in the Board tab. If the tile refuses claims
  without a starting screenshot, the plugin submits no claim from you for the tile until you have
  added the starting screenshot.
- **Pins tiles on screen.** Pin up to three tiles from the Board tab, and a small box on the game
  screen shows the progress on each pinned tile. Contracts pin the same way, with the time each has
  left. Pin your bounty, your clue or your week, and the box moves on when you do. Like any RuneLite
  overlay, the box can be moved (hold Alt and drag).
- **Shows random events.** An event can run short random events for a bonus, such as 25 Zulrah kills
  in an hour. When one starts, a card and a chat message say what it asks for and what it pays.
  While it runs, a box in the panel shows the time left, your team's progress and what finishing
  now would pay. Press **Pin on screen** to keep it on the game screen, and the next one after it
  too. Where a random event takes any drop worth enough, the plugin submits such a drop as a claim.

## Getting started

1. Sign in at [spooned.rs](https://spooned.rs) with Discord and sign up for an event.
2. Open the Spooned panel in RuneLite's sidebar and press **Pair**. Your browser opens on the
   website, showing a six-character code.
3. Check that the code in the browser matches the code in the panel, and press **Approve**. Nothing
   is typed. If your browser does not open, go to spooned.rs/pair on any device and enter the code
   the panel shows.
4. Log in on the character you signed up with.

The panel then shows your event. If you signed up with a different character, the panel names that
character.

## What the plugin sends

The plugin sends nothing until you press Pair. To pair, the plugin sends only a request it makes up
itself: a random id, a random secret and the code you check. After pairing, the plugin talks only
to spooned.rs, which, like any website, sees your IP address.

| What                                                                                              | When                                                                                                                                                                                                                                                                |
| ------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Your character's name and a scrambled ID for your account, and whether "Share my big drops" is on | When you log in or open the panel, to ask which events you are in. Every few minutes too, and when the settings of an event change, but only while you are signed up to an event that is live or coming up                                                          |
| That you logged out or hopped worlds                                                              | Only while an event you play in is live and counts your stats, and at most once a minute                                                                                                                                                                            |
| A drop, a new collection log item or a kill time                                                  | Only when a tile of a live event you play in counts the drop or item, or the kill time beats your team's best, and "Submit claims automatically" is on                                                                                                              |
| A drop worth enough for a random event: the item, its price and your kill count                   | Only while a live event you play in runs a random event that takes any drop worth that much, and "Submit claims automatically" is on. Other drops a tile counts are then sent with their price too                                                                  |
| Your kill count at a boss, from the game's own kill count line                                    | With each kill, only while a live event you play in counts kills of that boss, and "Submit claims automatically" is on                                                                                                                                              |
| A session of laps: the course and the game's lap counts                                           | When the session ends, only while a tile counts laps of that course, and "Submit claims automatically" is on                                                                                                                                                        |
| A raid clear: the raid, its time, when you went in and when it ended, and your deaths in it       | When you clear the raid, only while a tile counts clears of that raid, and "Submit claims automatically" is on                                                                                                                                                      |
| A session of combat tasks: each task's name, tier, points                                         | When the session ends, only while a tile counts combat tasks of that tier, and "Submit claims automatically" is on                                                                                                                                                  |
| A diary you completed: its area and tier                                                          | When you complete the diary, only while a tile counts it, and "Submit claims automatically" is on                                                                                                                                                                   |
| A session of loot: each drop's items and their prices                                             | When the session ends, only while a tile counts loot from that source, and "Submit claims automatically" is on                                                                                                                                                      |
| A session of kills: how many, when, and which were in the Wilderness                              | When the session ends, only while a tile counts player kills or Last Man Standing kills, and "Submit claims automatically" is on                                                                                                                                    |
| The times of a session                                                                            | With each session: when its first and last lap, task, drop or kill came, when and how the session ended                                                                                                                                                             |
| A screenshot of your game                                                                         | With each of those claims, if your event keeps screenshots. Up to four with one claim: a session's first and last, a raid's or a diary's moment, the biggest drops, and each one's double take                                                                      |
| A starting screenshot of your game, for one tile                                                  | Only when you press **Take the starting screenshot** on that tile                                                                                                                                                                                                   |
| That you are hunting a tile or a random event, or have stopped                                    | Only when you press **I'm hunting this tile**, **I'm hunting this** or **Stop hunting**                                                                                                                                                                             |
| A big drop: the item, how many, its value and what dropped it                                     | Only when "Share my big drops" is on, no tile counts the drop, and a live event you play in posts drops worth that much (or pets, for a pet). The bot posts it, with your character's name, in the event's Discord server, where everyone in the server can read it |
| Your character's name and scrambled ID, again                                                     | While an event you play in is live, to ask for news and for your team's board                                                                                                                                                                                       |

While an event you play in is live, the plugin keeps one request to the website open. The website
answers that request as soon as there is news for you, or after 25 seconds with no news. The plugin
also asks for your team's board about once a minute. Neither request sends anything more than the
first row of the table.

A screenshot shows your whole game screen, including chat. The screenshot goes to your event's
private proof channel on Discord, where your event's mods check the screenshot. The website keeps
no copy.

The plugin sends nothing about other players, not even the name of a player you kill: a claim for
kills says only how many, and when. The plugin skips loot from other players, and reads chat only
for the game's own messages about your kills, your collection log, your laps, your raids, your
combat tasks and your diaries. A screenshot is a picture of your whole game screen, so other
players and chat on screen at that moment are in it.

Sessions are kept on your computer, in memory only, until they are submitted. Turning the plugin
off drops a session that has not been submitted.

The plugin counts nothing on Leagues, Deadman, Hardcore Worlds, beta and other special worlds, whose
drops and kill counts are separate from your main game's. Last Man Standing kills are the one exception.

Pairing gives the plugin a token of its own, which it keeps in RuneLite's settings for the profile
you are using and sends only to spooned.rs. The token works for the plugin alone: it cannot sign in
to the website. Unpairing stops it working.

The account ID is RuneLite's own ID for your account, scrambled (SHA-256) before the ID leaves your
computer. The scrambled ID lets the website tell your characters apart and follow a name change.

## Settings

- **Submit claims automatically**: on by default. When you get a drop, a new collection log item
  or a kill time that a tile takes, the plugin takes a screenshot and submits a claim. The same
  goes for raid clears, diaries and sessions of laps, combat tasks, loot and kills that a tile
  counts. With this setting off, the plugin counts nothing, kill counts included, and submits no
  claims, including any claim still waiting to be sent, and you submit your claims on the website.
  The plugin still reports your logouts and shows your event.
- **Event code**: whether the event code and the date and time show, their colours, and a
  background. The background is none by default; choose dark glass and set its opacity from 0
  (clear) to 100 (solid). Right-click the event code on screen to open these settings.
- **Spotlight, Show spotlights**: on by default. The card at the top of the game screen for your
  team's big moments. A card for your own claim completing a tile always shows while this setting
  is on.
- **Spotlight, Teammates' tiles, Lines and full boards, 1st place, Random events, Last hour and the
  end**: all on by default. Each moment gets a card only while its setting is on.
- **Spotlight, Time on screen**: 6 seconds by default, from 3 to 20. Resting the mouse on a card
  keeps it on the screen.
- **Spotlight, Style and Animation**: Standard shows the event, the moment and what it was worth;
  Compact shows one line. Full animation drops the card in with a pop and sparks; Simple slides and
  fades it; None shows and hides it at once.
- **Pinned tiles, Show pinned tiles**: on by default. The tiles you pinned from the panel, and the
  random event if you pinned it. Your pins are kept on your computer and never sent.
- **Pinned tiles, Style, Show points and Progress colour**: Standard shows your team, its place and
  each tile; Compact shows one line for each tile. Each tile's points show unless you switch them
  off, and its progress is green unless you choose another colour.
- **Pinned tiles, Background**: none by default; choose dark glass and set its opacity from 0
  (clear) to 100 (solid).
- **In game, Chat: my claims**: on by default. With this setting off, the plugin shows no chat
  messages about the claims the plugin submits, about a mod's decisions or about GZ on your drops.
  The panel still lists your claims.
- **In game, Chat: my team's tiles**: on by default. A chat message when a teammate completes a
  tile or a line, when 1st place changes hands with your team in it, when a random event starts,
  when the event has an hour left or ends, and a chat message with your team's standing when you log
  in.
- **In game, Notify me of decisions**: on by default. A RuneLite notification when a mod decides
  one of your claims. The notification follows RuneLite's own notification settings.
- **Big drops, Share my big drops**: off by default. With this setting on, each drop worth at least
  your event's smallest big drop, and each pet if your event posts pets, is sent to spooned.rs with
  your character's name, and the bot posts it in your event's Discord server. A chat message says
  where each one was shared. RuneLite asks "Are you sure?" whenever you change this setting. A big
  drop's value is RuneLite's own price for it at the time.

## Make sure no drop is missed

- Keep RuneLite's **Loot Tracker** plugin on. Without Loot Tracker, the Spooned RuneLite plugin
  cannot see loot from chests (raids, Barrows, clues).
- Turn on the game setting **Collection log - New addition notification**. The plugin needs this
  notification to learn the name of a new pet.
- Turn on the game settings **Loot drop notifications** and **Untradeable loot notifications**. For
  a pet you have had before and lost, the plugin learns the pet's name from these notifications.
- The plugin sees loot, new collection log items, laps, raid clears, combat tasks, diaries and
  player kills. For anything else a tile requires, such as something you made, bought or caught,
  submit a claim manually on the website.

The panel tells you when Loot Tracker or the collection log notification is off.

## Unpairing

Press **Unpair** in the panel, or unpair the computer on the Spooned RuneLite plugin page of the
website. Either way, the plugin stops sending immediately.

## Help

Is something not working? Use **Report a problem** in the account menu on
[spooned.rs](https://spooned.rs).
