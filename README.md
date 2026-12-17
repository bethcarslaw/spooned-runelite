# Spooned

The Spooned RuneLite plugin connects your game to the events you play in on
[spooned.rs](https://spooned.rs): bingos, Treasure Trails, Boss of the Week and more. When you get a
drop that is on your event's board, the plugin submits the drop as a claim with a screenshot, and a
mod of your event checks the claim. You do not have to stop playing to post a screenshot.

Spooned is free. You need a Discord account to sign in, and an event to play in.

![A Tanzanite fang at Zulrah. The chat box says that the plugin submitted the fang for the Zulrah tile. The event code is at the top of the game screen, and three pinned tiles are in the corner.](docs/drop-submitted.jpg)

The event, the teams and the player in these pictures are made up.

## Getting started

1. Sign in at [spooned.rs](https://spooned.rs) with Discord and sign up for an event.
2. Open the Spooned panel in RuneLite's sidebar and press **Pair**. Your browser opens on the
   website, showing a six-character code.
3. Check that the code in the browser matches the code in the panel, and press **Approve**. Nothing
   is typed. If your browser does not open, go to spooned.rs/pair on any device and enter the code
   the panel shows.
4. Log in on the character you signed up with. The panel then shows your event.

You pair each computer once. The plugin then submits claims automatically, unless you turn off
**Submit claims automatically** in its settings.

## What the plugin does

### Claims

- **Submits what your event counts.** The plugin watches only for what a tile on your event's board
  counts:
  - drops and new collection log items, pets included;
  - kill times that beat your team's best time at a boss, whether or not they are your personal best;
  - laps of an agility course, from the game's own lap count;
  - raid clears (Chambers of Xeric, Theatre of Blood, Tombs of Amascut), with the game's completion
    time and how many times you died in the raid;
  - combat tasks, with their tier and points;
  - achievement diaries you complete (a diary that was already complete is never submitted);
  - what your loot is worth, at RuneLite's Grand Exchange price and at high alchemy;
  - how many players you kill, and which kills were in the Wilderness, but never who;
  - your kills in Last Man Standing.
- **Leaves every decision to a mod.** No claim is approved automatically. A mod of your event checks
  each claim and its screenshot, then approves or rejects it.
- **Counts laps, combat tasks, loot and player kills in sessions.** A session starts with your first
  lap, task, drop or kill. It ends when you log out, hop worlds, do nothing new for the minutes your
  event sets, or your event ends. The whole session is then submitted as one claim, with a
  screenshot of the first and of the last. While a session runs, the tile in the Board tab shows
  what the session has counted, and **Submit now** ends the session early. A raid clear and a
  diary are each submitted at once, with a screenshot of the moment.
- **Takes your starting screenshots.** Some events ask for a screenshot from before you start a
  tile, such as your bank with nothing saved up. Open what the tile asks to see in the game, type
  the event code in chat, then press **Take the starting screenshot** on the tile in the Board tab.
  If the tile refuses claims without a starting screenshot, the plugin submits no claim from you for
  the tile until you have added the starting screenshot.
- **Takes a double take, where your event asks for one.** A few seconds after a claim's screenshot,
  the plugin takes a second screenshot of the same moment, so a mod sees the game move. The time on
  screen then shows seconds.

### Messages

- **Tells you what happened to each drop.** A chat message names the tile the drop was submitted
  for and what the claim does for your team once a mod approves the claim. If the drop was not
  submitted, the chat message says why and what to do instead.
- **Tells you what a mod decided.** Moments after a mod approves, rejects or asks about one of your
  claims, a chat message tells you the decision and the mod's reason, with a RuneLite notification
  if you want one.
- **Tells you about your team.** A chat message says when a teammate completes a tile, and how many
  people said GZ on your drop on the website.

### The side panel

![The panel’s three tabs. Board shows the team’s bingo board with the Zulrah tile open, Standings shows four teams’ scores, and Claims shows five approved claims.](docs/side-panel.png)

- **Shows where you stand.** The panel lists the events your character is in, your team and how long
  is left. While an event is live, the panel has three tabs:
  - The first tab is for the event type: a bingo's **Board**, or its **Still to do** list, closest
    to done first; a Bounty Hunter's **Bounties**; a Skill or Boss of the **Week**; the
    **Contracts** that are open; a Treasure **Trail**; or a Broadside's **Board** and waters.
  - **Standings** shows every team's score and the record holders.
  - **Claims** shows your claims from the game, the website and Discord, with the mod's decision and
    reason. If your event allows appeals, a rejected claim links to the website to appeal it.
- **Tells your team what you are hunting.** Press **I'm hunting this tile** on a tile in the Board
  tab, or **I'm hunting this contract** on a contract, and your team sees it on the website and in
  the plugin. Press **Stop hunting** when you stop.
- **Shows random events.** An event can run short random events for a bonus, such as 25 Zulrah kills
  in an hour. While one runs, a box in the panel shows the time left, your team's progress and what
  finishing now would pay. Where a random event takes any drop worth enough, the plugin submits such
  a drop as a claim.

### On the game screen

![The top of the game screen: three pinned tiles on the left, a card that says Ruby completed Zulrah, and the event code with the date and time under the card.](docs/on-screen.jpg)

- **Shows the event code.** While your event is live, its event code and the date and time (UTC)
  show in one line at the top of the game screen. Every screenshot then shows which event it is for
  and when it was taken. Where your event has a new code each day, the plugin shows the new code
  from 00:00 UTC and tells you the new code in chat.
- **Spotlights the big moments.** A card drops in at the top of the game screen when your team
  completes a tile, a line or the full board, when 1st place changes hands with your team in it,
  when a random event starts, and when the event has an hour left or ends.
- **Pins tiles.** Pin up to three tiles from the Board tab, and a small box on the game screen shows
  the progress on each pinned tile. Contracts pin the same way, with the time each has left. Pin
  your bounty, your clue, your week or a random event, and the box moves on to the next one when you
  do. A pin is only for your own screen: your team does not see it.

Like any RuneLite overlay, each of these can be moved: hold Alt and drag.

### Stats

- **Keeps your stats current.** When you log in, log out or hop worlds, the plugin tells your event,
  so your event can read your experience and kill counts from the official hiscores again.
- **Says where your gains start.** The official hiscores only show what you gained after you log
  out. So the plugin tells your event your experience in each skill when you log in or out, when
  your event starts while you are in game, and when something in your event opens while you are in
  game, such as a shooting star landing. Your event then counts your gains from the right figure,
  and you never have to hop worlds to make them count.
- **Moves kill counts at once.** Where your event counts kills of a boss, the plugin sends the
  game's own kill count line with each kill, so your progress moves straight away. Only kills the
  official hiscores confirm count in the final results.

## What the plugin sends

The plugin sends nothing until you press Pair. To pair, the plugin sends only a request it makes up
itself: a random id, a random secret and the code you check. The plugin talks only to spooned.rs,
which, like any website, sees your IP address.

| What                                                                                        | When                                                                                                                                                                                                                                                                   |
| ------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Your character's name and a scrambled ID for your account                                   | When you log in or open the panel, to ask which events you are in. Every few minutes too, and when the settings of an event change, but only while you are signed up to an event that is live or coming up. The name and ID also go with everything below              |
| That you logged in, logged out or hopped worlds                                             | Only while an event you play in is live and counts your stats. A logout or a hop at most once a minute                                                                                                                                                                 |
| Your experience in each skill                                                               | With each login, logout and hop above, once when an event starts to count your stats while you are in game, and each time something that counts experience opens in the event while you are in game (a shooting star, a locked tile, a clue, a bounty, a random event) |
| A drop: the item, how many and what dropped it                                              | Only when a tile of a live event you play in counts the item, and "Submit claims automatically" is on                                                                                                                                                                  |
| A new collection log item                                                                   | Only when a tile of a live event you play in counts the item, and "Submit claims automatically" is on                                                                                                                                                                  |
| A kill time: the boss, the time and whether it is your personal best                        | Only when a tile of a live event you play in is for that boss and the time beats your team's best, and "Submit claims automatically" is on                                                                                                                             |
| A drop worth enough for a random event: the item, its price and your kill count             | Only while a live event you play in runs a random event that takes any drop worth that much, and "Submit claims automatically" is on. Other drops a tile counts are then sent with their price too                                                                     |
| Your kill count at a boss, from the game's own kill count line                              | With each kill, only while a live event you play in counts kills of that boss, and "Submit claims automatically" is on                                                                                                                                                 |
| A session of laps: the course and the game's lap counts                                     | When the session ends, only while a tile counts laps of that course, and "Submit claims automatically" is on                                                                                                                                                           |
| A raid clear: the raid, its time, when you went in and when it ended, and your deaths in it | When you clear the raid, only while a tile counts clears of that raid, and "Submit claims automatically" is on                                                                                                                                                         |
| A session of combat tasks: each task's name, tier and points                                | When the session ends, only while a tile counts combat tasks of that tier, and "Submit claims automatically" is on                                                                                                                                                     |
| A diary you completed: its area and tier                                                    | When you complete the diary, only while a tile counts it, and "Submit claims automatically" is on                                                                                                                                                                      |
| A session of loot: each drop's items, their prices and what dropped them                    | When the session ends, only while a tile counts loot from that source, and "Submit claims automatically" is on                                                                                                                                                         |
| A session of kills: how many, when, and which were in the Wilderness                        | When the session ends, only while a tile counts player kills or Last Man Standing kills, and "Submit claims automatically" is on                                                                                                                                       |
| The times of a session                                                                      | With each session: when its first and last lap, task, drop or kill came, the longest gap between two of them, and when and how the session ended                                                                                                                       |
| A screenshot of your game                                                                   | With each of those claims, if your event keeps screenshots. Up to four with one claim: a session's first and last, a raid's or a diary's moment, the biggest drops, and each one's double take                                                                         |
| A starting screenshot of your game, for one tile                                            | Only when you press **Take the starting screenshot** on that tile                                                                                                                                                                                                      |
| That you are hunting a tile or a random event, or have stopped                              | Only when you press **I'm hunting this tile**, **I'm hunting this** or **Stop hunting**                                                                                                                                                                                |

While an event you play in is live, the plugin keeps one request to the website open. The website
answers that request as soon as there is news for you, or after 25 seconds with no news. The plugin
also asks for your team's board about once a minute. Neither request says anything about your game
beyond the first row of the table.

**Screenshots.** A screenshot shows your whole game screen, so chat and other players on screen at
that moment are in it. It goes to the private Discord channels where your event's mods check claims.
Your own team and the event's staff can also open it from the website, which keeps no copy.

**Other players.** Apart from what a screenshot shows, the plugin sends nothing about other players,
not even the name of a player you kill: a claim for kills says only how many, and when. The plugin
skips loot from other players. It reads chat only for the game's own messages about your drops, your
kills, your collection log, your laps, your raids, your combat tasks and your diaries.

**On your computer.** Sessions are kept in memory only, until they are submitted. Turning the plugin
off drops a session that has not been submitted. Pairing gives the plugin a token of its own, which
it keeps in RuneLite's settings for the profile you are using and sends only to spooned.rs. The
token works for the plugin alone: it cannot sign in to the website. Unpairing stops it working.

**The account ID.** This is RuneLite's own ID for your account, scrambled (SHA-256) before it leaves
your computer. It lets the website tell your characters apart and follow a name change.

## Settings

| Setting                                                                                  | By default    | What it does                                                                                                                                                                                                                                                                                                                                                       |
| ---------------------------------------------------------------------------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Submit claims automatically**                                                          | On            | Takes a screenshot and submits a claim when you get something a tile counts. With this setting off, the plugin counts nothing, kill counts included, and submits no claims, including any claim still waiting to be sent. You then submit your claims on the website. The plugin still reports your logins, your logouts and your experience, and shows your event |
| **Event code**                                                                           |               |                                                                                                                                                                                                                                                                                                                                                                    |
| Show the event code                                                                      | On            | Shows the event code on the game screen while your event is live                                                                                                                                                                                                                                                                                                   |
| Show the date and time                                                                   | On            | Shows the date and time (UTC) beside the event code                                                                                                                                                                                                                                                                                                                |
| Event code colour, Date and time colour                                                  | Yellow, white | The colours of the line                                                                                                                                                                                                                                                                                                                                            |
| Background, Background opacity                                                           | None          | Puts dark glass behind the line, from 0 (clear) to 100 (solid)                                                                                                                                                                                                                                                                                                     |
| **Spotlight**                                                                            |               |                                                                                                                                                                                                                                                                                                                                                                    |
| Show spotlights                                                                          | On            | Shows the cards for your team's big moments. A card for your own claim completing a tile always shows while this setting is on                                                                                                                                                                                                                                     |
| Teammates' tiles, Lines and full boards, 1st place, Random events, Last hour and the end | On            | Which moments get a card                                                                                                                                                                                                                                                                                                                                           |
| Time on screen                                                                           | 6 seconds     | How long a card stays, from 3 to 20 seconds. Resting the mouse on a card keeps it on the screen                                                                                                                                                                                                                                                                    |
| Style                                                                                    | Standard      | Standard shows the event, the moment and what it was worth. Compact shows one line                                                                                                                                                                                                                                                                                 |
| Animation                                                                                | Full          | Full drops the card in with a pop and sparks. Simple slides and fades it. None shows and hides it at once                                                                                                                                                                                                                                                          |
| **Pinned tiles**                                                                         |               |                                                                                                                                                                                                                                                                                                                                                                    |
| Show pinned tiles                                                                        | On            | Shows the tiles you pinned, and the random event if you pinned it. Your pins are kept on your computer and never sent                                                                                                                                                                                                                                              |
| Style                                                                                    | Standard      | Standard shows your team, its place and each tile with a bar. Compact shows one line for each tile                                                                                                                                                                                                                                                                 |
| Show points                                                                              | On            | Shows each tile's points beside its name                                                                                                                                                                                                                                                                                                                           |
| Progress colour                                                                          | Green         | The colour of each tile's progress                                                                                                                                                                                                                                                                                                                                 |
| Background, Background opacity                                                           | None          | Puts dark glass behind the box, from 0 (clear) to 100 (solid)                                                                                                                                                                                                                                                                                                      |
| **In game**                                                                              |               |                                                                                                                                                                                                                                                                                                                                                                    |
| Chat: my claims                                                                          | On            | Chat messages about the claims the plugin submits, the sessions it starts counting, a mod's decisions, your team and GZ on your drops. With this setting off, the panel still lists your claims                                                                                                                                                                    |
| Chat: my team's tiles                                                                    | On            | Chat messages when a teammate completes a tile or a line, when 1st place changes hands with your team in it, when a random event starts, when the event has an hour left or ends, and with your team's standing when you log in                                                                                                                                    |
| Notify me of decisions                                                                   | On            | A RuneLite notification when a mod decides one of your claims. It follows RuneLite's own notification settings                                                                                                                                                                                                                                                     |

Right-click the event code, a spotlight or the pinned tiles on the game screen to open these
settings.

## Make sure no drop is missed

- Keep RuneLite's **Loot Tracker** plugin on. Without Loot Tracker, the Spooned RuneLite plugin
  cannot see loot from chests (raids, Barrows, clues).
- Turn on the game setting **Collection log - New addition notification**. The plugin needs this
  notification to learn the name of a new pet.
- Turn on the game settings **Loot drop notifications** and **Untradeable loot notifications**. For
  a pet you have had before and lost, the plugin learns the pet's name from these notifications.
- For anything the plugin does not see, such as something you made, bought or caught, submit a claim
  on the website.

The panel tells you when Loot Tracker or the collection log notification is off.

## If something is not working

- **The panel says this character is not in a live or upcoming event.** Check that you are logged in
  on the character you signed up with. The panel lists your events on your other characters, and the
  character each one is for.
- **A drop was not submitted.** Open the event's board on the website and check that the tile counts
  that item, and that the event is live. If the event's card in the panel says **Plugin claims are
  off**, the event's organizer has turned them off: submit the claim on the website.
- **The website cannot be reached.** The plugin keeps your latest claims in memory and tries again
  for about 15 minutes. The Claims tab shows each one as **Retrying soon**, or as **Not submitted**
  with the reason. Submit a claim that was not submitted on the website.
- **Nothing counts on this world.** The plugin counts nothing on Leagues, Deadman, Hardcore Worlds,
  beta and other special worlds, whose drops and kill counts are separate from your main game's.
  Last Man Standing kills are the one exception.
- **You paired with the wrong account.** Press **Unpair** in the panel, sign in to the right account
  on the website, then press **Pair** again.

For anything else, use **Report a problem** in the account menu on
[spooned.rs](https://spooned.rs).

## Unpairing

Press **Unpair** in the panel, or unpair the computer on the Spooned RuneLite plugin page of the
website. Either way, the plugin stops sending immediately.
