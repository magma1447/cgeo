<img align="right" src="main/src/main/res/mipmap-xxhdpi/ic_launcher_round.png">

# c:geo, magma1447's fork

A personal fork of [c:geo](https://github.com/cgeo/cgeo), the open-source geocaching app for Android.
It follows upstream's `master` closely and adds a Material 3 look, a redesign of the main screens and
a few features of its own. For c:geo itself, how to build it and how to contribute, see the
[upstream README](https://github.com/cgeo/cgeo#readme).

This fork is not affiliated with the c:geo team. A build of it is published every night as the
["nightly" release](https://github.com/magma1447/cgeo/releases/tag/nightly): a debug build without any API keys, so
Google Maps does not work in it (OSM/Mapsforge maps do). It installs next to official c:geo.

<sub><b>Light theme</b></sub><br>
<img src="docs/fork/home-fork.jpg" width="200"> <img src="docs/fork/list-fork.jpg" width="200"> <img src="docs/fork/details-fork.jpg" width="200"> <img src="docs/fork/map-popup-fork.jpg" width="200">

<sub><b>Dark theme</b></sub><br>
<img src="docs/fork/home-fork-dark.jpg" width="200"> <img src="docs/fork/list-fork-dark.jpg" width="200"> <img src="docs/fork/details-fork-dark.jpg" width="200"> <img src="docs/fork/map-popup-fork-dark.jpg" width="200">

## Index

- [How the fork is organised](#how-the-fork-is-organised)
- [How to install](#how-to-install)
  - [Data and folders](#data-and-folders)
  - [Google Maps](#google-maps)
- [Features](#features)
  - [Fetch all logs](#fetch-all-logs)
  - [Sizes in KiB and MiB](#sizes-in-kib-and-mib)
  - [Cache name in the basic filters](#cache-name-in-the-basic-filters)
  - [Material 3 theme](#material-3-theme)
  - [Material 3 corrections](#material-3-corrections)
  - [Home: cards](#home-cards)
  - [Home: notices](#home-notices)
  - [Home: fits short screens](#home-fits-short-screens)
  - [Cache list as cards](#cache-list-as-cards)
  - [Cache details as cards](#cache-details-as-cards)
  - [Stored-cache actions behind one button](#stored-cache-actions-behind-one-button)
  - [Hint and personal note on the details page](#hint-and-personal-note-on-the-details-page)
  - [Translation](#translation)
  - [Log entries](#log-entries)
  - [Map popups](#map-popups)
  - [Hint in the map popup](#hint-in-the-map-popup)
  - [Popups stay open on "set as target"](#popups-stay-open-on-set-as-target)
  - [Update notice for fork nightlies](#update-notice-for-fork-nightlies)
  - [Map buttons on the details screen](#map-buttons-on-the-details-screen)
  - [Project-GC](#project-gc)
  - [Challenge checker status](#challenge-checker-status)
  - [Running challenge checkers](#running-challenge-checkers)
  - [Project-GC metadata](#project-gc-metadata)

## How the fork is organised

- `master` is upstream's `master`, unchanged.
- Every feature below is a branch of its own. The branches are stacked in the order of this README:
  each one starts where the one before it ends, so it holds its own feature plus everything before it.
- `build/magma1447` is the top of the stack: every feature, plus this README.
- Every night the whole stack is rebased onto the commit of upstream's latest successful nightly build,
  checked and published.

Each feature shows upstream c:geo → this fork, first in the light theme, then in the dark theme. They are
taken on the same emulator with the same sample caches, and show the whole fork, so later features are
visible in them too.

## How to install

The fork is a **debug build**, so Android treats it like any app from outside an app store:

1. On the phone, open the [nightly release](https://github.com/magma1447/cgeo/releases/tag/nightly) and
   download the APK.
2. Open it. The first time, Android asks you to allow your browser (or file manager) to install unknown
   apps: allow it. Google Play Protect may warn that the app comes from an unknown developer. It is signed
   with this fork's own debug key, not by the c:geo team.
3. Later nightlies install over it as updates, and your data stays.

Next to other c:geo installations:

- **Official c:geo** (release or nightly, app ID `cgeo.geocaching`): installs next to it. The fork has its
  own app ID (`cgeo.geocaching.developer`), the developer icon, and its own settings and stored caches.
- **Other c:geo debug builds**, for example one built from upstream's source: not side by side. They use
  the same app ID, and since they are signed with a different key, Android refuses to install one over the
  other. Uninstall the other one first; that deletes its data, so back it up before.

### Data and folders

Each app keeps its stored caches, lists, logs and settings in its own private storage, which belongs to its
app ID, so the fork and official c:geo never share them. What they can share is the *base folder for public
local data* (Settings → System), which you pick when the app is set up. It holds offline maps and map themes,
routing data, GPX files, backups, field notes, spoiler images, log files and Wherigo cartridges.

- **Same base folder as official c:geo:** works, and the offline maps and routing data exist only once. On
  first start the fork offers to restore the newest backup in that folder, which is the easiest way to take
  your data along: make a backup in official c:geo (*Backup / restore* in the menu) before installing.
  The catch: the backups of both apps then share one backup folder, and c:geo counts them together when it
  removes old ones (it keeps the four newest automatic backups, and as many manual ones as configured). So
  one app's backups can push out the other's, and *Restore* picks the newest backup, whichever app made it.
- **A base folder of its own:** if you back up both apps, give the fork its own base folder. To still share
  the big downloads, point only its offline maps folder (Settings → Map Sources) and its routing data
  folder (Settings → Routing / Navigation) at official c:geo's folders.

### Google Maps

Google Maps does not work in the public build, because the build contains no API key; the OpenStreetMap-based
map sources do. If you want Google Maps, you can build the fork yourself with a key of your own:

1. Get a free *Maps SDK for Android* key from Google, see
   [Get an API key](https://developers.google.com/maps/documentation/android-sdk/get-api-key).
2. Copy `templates/private.properties` to the root of the repository and put the key in `maps.api2.key`.
3. Build the branch `build/magma1447`, as described in upstream's README under
   [API keys installation](https://github.com/cgeo/cgeo#api-keys-installation). If
   `main/src/main/res/values/keys.xml` exists from an earlier build, delete it first, otherwise the key is
   not picked up.

## Features

### Fetch all logs

*Branch: `feat/fetch-all-logs`*

Upstream loads only the first page of a cache's logbook from geocaching.com, so older logs never reach the
app. The menu of the logbook page gets a "Fetch all logs" action: it pages through the whole logbook, shows
its progress while doing so, and stores every log.

Upstream also shows at most 100 stored logs; here all of them are shown.

### Sizes in KiB and MiB

*Branch: `feat/binary-byte-units`*

Sizes that are counted in 1024s are labelled KiB, MiB, … instead of KB (wrong prefix), MB, ….

### Cache name in the basic filters

*Branch: `feat/filter-basic-name`*

The filter screen of maps and cache lists opens in Basic mode, which upstream limits to type, D/T and status;
filtering by cache name needed Advanced mode and "Add filter criteria". Here Basic mode starts with the cache
name, as a plain search field: the name contains the text, in any case. The other ways to match, such as
"starts with", patterns or "Match case", stay in Advanced mode.

On the live map, geocaching.com is asked for the name as well, and it only matches whole words: "mill" finds
"Ledge above the old mill", "mil" does not.

<img src="docs/fork/filter-name-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/filter-name-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/filter-name-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/filter-name-fork-dark.jpg" width="180" align="middle">

### Material 3 theme

*Branch: `feat/material3`*

The app moves to the Material 3 theme, light and dark. All colours are derived from c:geo's orange
(#F5981D), which itself stays exact, so the app still looks like c:geo. The toolbar and the status bar stay
readable in the light theme. The filter and search screens below are changed by the theme only.

<img src="docs/fork/filter-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/filter-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/filter-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/filter-fork-dark.jpg" width="180" align="middle">

<img src="docs/fork/search-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/search-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/search-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/search-fork-dark.jpg" width="180" align="middle">

### Material 3 corrections

*Branch: `feat/material3-fixes`*

Things the Material 3 theme made worse, put right:

- Dialog titles are large and medium-weight again; Material 3 made them smaller than the items below them.
- The header of a long-press menu looks like a title instead of one more item.
- The bottom navigation bar is 64dp high instead of Material 3's 80dp, which leaves more room on every screen.

<img src="docs/fork/list-menu-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/list-menu-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/list-menu-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/list-menu-fork-dark.jpg" width="180" align="middle">

### Home: cards

*Branch: `feat/home-cards`*

The home screen is rebuilt from cards:

- A search field at the top, with the same suggestions as the toolbar search, instead of the magnifier in
  the toolbar.
- The quick-launch buttons are tiles with their name under the icon, up to four per row. Upstream shows a
  row of bare icons whose names appear only when you hold one.
- Cards for your accounts (avatar, name, finds and status), your position, and storage: stored caches,
  lists, unsent logs and database size. Upstream shows one line, "1234 caches stored offline".

<img src="docs/fork/home-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/home-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/home-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/home-fork-dark.jpg" width="180" align="middle">

### Home: notices

*Branch: `feat/home-notices`*

The notices at the top of the home screen (no location permission, not logged in, map and routing updates,
new messages, server status) are coloured by what they are: red boxes with a warning icon for problems,
listed first, and blue boxes for information. Each has an arrow that shows it can be tapped and an X that
dismisses it.

Upstream shows grey boxes with centred text. Tapping one does its action, and postponing it is a long tap
that nothing hints at.

<img src="docs/fork/home-notice-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/home-notice-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/home-notice-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/home-notice-fork-dark.jpg" width="180" align="middle">

### Home: fits short screens

*Branch: `feat/home-fit-height`*

On a short screen the home screen tightens its spacing first. If that is not enough, the storage card
shrinks to a single line, and then the search field moves into the toolbar as on other screens. With
notices or a large font the screen scrolls instead.

### Cache list as cards

*Branch: `feat/list-cards`*

- Every cache is a rounded card, about as dense as the original list.
- The name sits on its own line. Dragging it sideways scrolls all names in the list together, so long names
  can be read without opening the cache.
- The second line holds the configured info items, then favourites as a heart and a number, and the
  trackable count. Distance and direction line up with the text.
- Selecting caches: drag sideways from the cache icon, right to select, left to leave selection mode. It
  replaces the fling on the whole row, which needed a narrow speed and distance and was easy to miss.

<img src="docs/fork/list-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/list-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/list-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/list-fork-dark.jpg" width="180" align="middle">

### Cache details as cards

*Branch: `feat/details-cards`*

The details page is rebuilt from cards:

- A header with the cache icon, the name and the geocode (long tap shares it).
- Tiles for difficulty and terrain (tap them to switch between numbers and stars), size, and favourites
  with their percentage.
- A distance card with the live direction. Tapping it opens the compass, and it holds both navigation
  buttons, so the title bar keeps only the log button.
- The details, the attributes and the actions are cards, with rows as close together as before.
- A new "Last visited" row: the date of your latest found or didn't-find log.

<img src="docs/fork/details-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/details-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/details-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/details-fork-dark.jpg" width="180" align="middle">

### Stored-cache actions behind one button

*Branch: `feat/details-stored-actions`*

In the box that shows where a cache is stored, lists, refresh and delete sit behind one menu button
whenever more than one of them applies. The "stored … ago" text gets the room, and every row ends in a
single icon.

<img src="docs/fork/details-lower-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/details-lower-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/details-lower-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/details-lower-fork-dark.jpg" width="180" align="middle">

### Hint and personal note on the details page

*Branch: `feat/details-hint-note`*

The hint is a row of the details page: tap it to decode it, long tap to share it, and a button next to it
translates it. The personal note is a card at the end of the details page. Both are gone from the
description page, which keeps the description and the spoiler images.

### Translation

*Branch: `feat/translation`*

- Offline translation is a split button that shows the source language; its other half changes the
  language. Upstream changes it through a note to tap.
- The external translator sits next to it, with the translator app's own icon, or a globe for the website.
  Upstream shows both as rows with the same icon.
- The hint gets the same two buttons, and every menu uses the same icons in the same order.

<img src="docs/fork/description-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/description-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/description-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/description-fork-dark.jpg" width="180" align="middle">

### Log entries

*Branch: `feat/log-cards`*

Every log shows the author and the log type and date on top, with a short found/DNF marker next to the
author.

<img src="docs/fork/logbook-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/logbook-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/logbook-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/logbook-fork-dark.jpg" width="180" align="middle">

### Map popups

*Branch: `feat/map-popups`*

The cache popup on the map:

- A thinner header with the cache name; the geocode is the first row.
- Distance and direction in the top right corner. Tap them to navigate, long tap for the second navigation
  app.
- A shorter toolbar: "set as target" and the choice of navigation apps; the rest is in the overflow menu.
- A compact stored row: "Stored ~7 h ago", "Stored + N lists" and "Matches N filters"; the list and filter
  counts open a chooser.
- A lower "More details" button.

The waypoint popup gets the same distance corner and toolbar.

<img src="docs/fork/map-popup-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/map-popup-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/map-popup-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/map-popup-fork-dark.jpg" width="180" align="middle">

<img src="docs/fork/waypoint-popup-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/waypoint-popup-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/waypoint-popup-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/waypoint-popup-fork-dark.jpg" width="180" align="middle">

### Hint in the map popup

*Branch: `feat/popup-hint`*

A hint button in the cache popup shows the hint as a row of the popup. For a cache that is only known from
the live map, the cache details are loaded first.

<img src="docs/fork/map-popup-hint-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/map-popup-hint-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/map-popup-hint-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/map-popup-hint-fork-dark.jpg" width="180" align="middle">

### Popups stay open on "set as target"

*Branch: `feat/popup-stay-open`*

The cache and waypoint popups stay open after "set as target", which is usually followed by choosing a
navigation app.

### Update notice for fork nightlies

*Branch: `feat/fork-update-check`*

c:geo's own update check never reports fork nightlies. Once an hour the public nightly asks GitHub whether a
newer nightly of the fork has been published. If so, a blue notice on the home screen offers it: tap it to
open the release page, or dismiss it to hide that nightly until the next one.

### Map buttons on the details screen

*Branches: `feat/details-map-buttons` (location card), `feat/waypoint-map-buttons` (waypoints)*

The compass screen's map button, which opens the map with the cache and a line to it, is also on the details
screen:

- on the location card, left of the compass;
- on every waypoint, left of its compass, with a navigate button to the right of it that offers the navigation
  apps. The waypoint buttons are as large as the waypoint icons on the left.

<img src="docs/fork/map-buttons-details-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/map-buttons-details-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/map-buttons-details-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/map-buttons-details-fork-dark.jpg" width="180" align="middle">

<img src="docs/fork/map-buttons-waypoints-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/map-buttons-waypoints-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/map-buttons-waypoints-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/map-buttons-waypoints-fork-dark.jpg" width="180" align="middle">

### Project-GC

*Branch: `feat/pgc-api`*

A new service in the settings, right after the geocaching.com services, that connects c:geo to
[Project-GC](https://project-gc.com)'s API. This first step is the service itself: the connection and a test
of it; features that use the API come later.

- It needs geocaching.com: Project-GC uses the same account. c:geo learns the numeric geocaching.com user ID
  when it logs in, so it never has to be typed.
- You enter only your Project-GC access token. It is on
  [project-gc.com/User/Settings](https://project-gc.com/User/Settings), with two buttons next to it: the copy
  button copies it, for pasting into c:geo, and the eye button shows it together with a QR code that c:geo
  can scan (on phones with Google Play services).
- "Test the connection" shows who you are connected as, and whether you have Project-GC Plus, which most of
  the API needs. The membership is checked again at every app start.

The Project-GC service is not available in the nightly builds yet.

<img src="docs/fork/pgc-settings-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/pgc-settings-fork-dark.jpg" width="180" align="middle">

### Challenge checker status

*Branch: `feat/pgc-challenge-checker-status`*

With the Project-GC service set up and Project-GC Plus, challenge caches on the map show your challenge
checker status in the bottom left corner of their marker, as on Project-GC's own map: a green check if you
qualify, a red bar if you don't, and a blue question mark if there is no result (no checker, or you have not
run it). There, the status takes the place of the personal note marker.

- c:geo fetches Project-GC's list of challenge caches once every 24 hours, and asks for your status of each
  challenge cache the map shows, the newest first.
- If Project-GC's rate limit is reached, c:geo waits as long as Project-GC asks. Meanwhile the map shows a
  warning icon in Project-GC's colours, below c:geo's own status icon; tap it to see how long the wait is.
- The cache's popup on the map and its details screen have a "Challenge" row, after the cache's status: the
  same icon as on the map, with how long ago the checker last ran, or an hourglass while c:geo waits for
  Project-GC.
- The status is kept with the cache, and goes when c:geo removes the cache. Refreshing the cache (in its
  popup or on its details screen) asks Project-GC again.
- "Challenge checkers" in the Project-GC service settings turns all of this off.

<img src="docs/fork/challenge-popup-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/challenge-popup-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/challenge-popup-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/challenge-popup-fork-dark.jpg" width="180" align="middle">

### Running challenge checkers

*Branch: `feat/pgc-challenge-checker-run`*

With Project-GC Plus, the "Challenge" row has a "Run checker" link after the status, which runs the cache's
challenge checker on Project-GC for you. A run can take a minute or longer: meanwhile it says "Checking…", and
you can leave the screen. The result replaces the status on the map and in the row. If Project-GC can't run it, for
example because the cache has no checker or another of your checkers is running, c:geo says why.

Tapping "Run checker" → while the run goes on, in the light and the dark theme:

<img src="docs/fork/run-popup-fork.jpg" width="180" align="middle"> → <img src="docs/fork/run-popup-checking-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/run-popup-fork-dark.jpg" width="180" align="middle"> → <img src="docs/fork/run-popup-checking-fork-dark.jpg" width="180" align="middle">

### Project-GC metadata

*Branch: `feat/pgc-metadata`*

With Project-GC Plus, the details screen of a cache shows Project-GC's location, elevation and Wilson score:

- Location: geocaching.com's region is struck through, and Project-GC's region and county follow below it.
- The elevation follows the coordinates, in metres above sea level ("87 masl").
- The favorites card adds the Wilson score of the favorite points ("21% · 18W", as on Project-GC's live map).

c:geo asks Project-GC when you open the details screen of a cache, keeps the answer with the cache, and asks
again when you refresh the cache. "Project-GC metadata" in the Project-GC service settings turns it off.

<img src="docs/fork/metadata-details-upstream.jpg" width="180" align="middle"> → <img src="docs/fork/metadata-details-fork.jpg" width="180" align="middle"> &nbsp;&nbsp;&nbsp;&nbsp; <img src="docs/fork/metadata-details-upstream-dark.jpg" width="180" align="middle"> → <img src="docs/fork/metadata-details-fork-dark.jpg" width="180" align="middle">
