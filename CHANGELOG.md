# My Launcher — изменения

Основа: Vulcan Launcher 0.37.3. Первые три числа версии — от Vulcan, четвёртое — номер выпуска My Launcher.

Первый выпуск: 0.37.3.1 (44), 2026-12-28.

## 0.37.3.47 (90)

- An empty drawer folder's window is larger, with Add and Delete of a full touch size: 0.37.3.46 drew them at less than half the height meant.

## 0.37.3.46 (89)

- App drawer: a folder left empty no longer goes or stays depending on how its last app was taken out. It stays and asks: its window says it is empty and offers Add and Delete.
- Settings → Folders → Empty folder question: in the folder (default) or in a separate window.

## 0.37.3.45 (88)

- WiFi Traffic card: the network is chosen on the card itself, then Connect. Needs WiFi Traffic 1.35.6.

## 0.37.3.44 (87)

- WiFi Traffic card: Choose opens the network window at once, instead of only sending a notification. Needs WiFi Traffic 1.35.5.

## 0.37.3.43 (86)

First release with the changes of 0.37.3.42 below.

- Side page with cards: Frequent apps has a switch of its own in Page settings; before, only Apps hid it, together with your own app cards. Hidden before, it stays hidden.

## 0.37.3.42 (85)

- Dock: Icons as on home keeps the glass behind the icons in the dock too. Off by default; shown only while app icons stand on glass.

## 0.37.3.41 (84)

- Smart folders work with Gemma 4, as Premium News 1.13 can hand it over: the model is asked not to think, or its answer comes empty.
- First release with the changes of 0.37.3.39 and 0.37.3.40 below.

## 0.37.3.40 (83)

Not released; not checked on a device yet. From GPT's audit of 0.37.3.39, each finding checked against the code.

- Something pinned from another app is checked for room on the screen it goes to, folded or unfolded.
- A widget whose setup the phone was folded or unfolded in goes on the screen it was picked on.
- A widget in a stack or in place of the search bar is drawn again once its app is back.
- A Now page card keeps its height when the drag that resizes it is cut short.
- Resetting custom icons covers both screens of a foldable.
- A work profile's shortcut shows its profile's badge.

## 0.37.3.39 (82)

Not released; not checked on a device yet. Fixes from Vulcan 0.38.1 (`fd1487e0`), adapted by hand.

- A widget stays while Android's widget host still owns it, even if its app can't be read for a moment; it is drawn again once its app is back.
- A new widget is added to the layout as stored now, so nothing saved meanwhile is undone.
- A widget that fails on a touch, or runs out of memory or stack, no longer takes the launcher down; the same for the widget list and the shortcut picker.
- After an action shortcut or the settings button on App info, unfolding the phone no longer restarts home.
- Resetting custom icons keeps apps' badge switch, and resets night icons too.
- A photo picked as an icon is turned the way it was taken. Such icons are drawn anew once.
- Infinite scroll has no blank frame as the last page wraps to the first.

## 0.37.3.38 (81)

The owner approved release; not checked on a device yet.

- Free panel-picker slots for confirmed uninstalled apps without forgetting apps that are temporarily unavailable.
- Add As on home (auto) to return to automatic selection for the chosen Fold profile.
- Consolidate the slide-out panel guide.

## 0.37.3.37 (80)

Not checked on a device yet.

- Hide the dock, page dots and slide-panel notification indicator before the launcher sends the lock action. Keep their space and restore them on unlocked home; the double-tap timeout and normal app launches are unchanged.

## 0.37.3.36 (79)

Not checked on a device yet.

- Show saved desktop icons during drag and widget resize, even without home zoom.
- Close the slide-out tray before opening the drawer or search; the drawer arrow no longer toggles the tray.
- Automatic selection fits the panel. Keep explicit selections when reducing its capacity and explain overflow. Reject a 28th selection in place, without losing the list.

## 0.37.3.35 (78)

Not checked on a device yet.

- Closed slide-out panel notifications: off, red dot, total count or up to three mini app icons with counts and overflow. Uses existing badge access and exclusions, with a separate setting for each Fold profile.
- Single empty-space taps wait for a configured double-tap gesture; double taps no longer open the panel between taps.

## 0.37.3.34 (77)

Not checked on a device yet.

- Save the slide-out panel app selection in one step. Reordering is optional; the keyboard no longer opens with the picker.

## 0.37.3.33 (76)

Not checked on a device yet.

- Optional dock slide-out panel: tap empty home space to reveal selected apps, tap again or launch to close. Widgets and saved home items stay in place. Configure rows, columns, labels, style, transparency and motion per Fold layout.

## 0.37.3.32 (75)

The app order was not checked on a device yet; released at the owner's word.

- Folder view (an open folder's grid button) has App order for that folder, on home and in the app menu: its own, A to Z or the most used first. It is put once and the apps can be moved by hand afterwards; Own takes it back while the sheet is open.

## 0.37.3.31 (74)

The owner confirmed on 2026-12-31 the Z to A order. Released as part of 0.37.3.32. Eight more fixes from Vulcan's 0e042a69, adapted.

- Icons in a folder set larger than everywhere else are drawn at that size, not stretched. Every icon is drawn anew once after the update.
- Z to A keeps the phone's own alphabet first: Russian names, then Latin ones, each reversed.
- An app with several icons that switched the one it opens by still opens.
- Making room for a widget also finds spots between whole cells.
- The dock's glass tint fades evenly on Samsung.
- Icon pack previews follow a switch between System and Themed icons.
- Reset gives back the access to the backup folder; a phone that can't open the uninstall screen says so.

## 0.37.3.30 (73)

The owner confirmed on 2026-12-31, on both screens of his Fold: an icon leaves a folder without shrinking home, and goes back into the same folder.

- An icon dragged out of a home or dock folder no longer shrinks the page unless "Zoom out while dragging" is on, as any other drag on home. Remove, App info and Uninstall come when it nears the top.

## 0.37.3.29 (72)

Stage 1 only. Not checked on a device yet.

- Dropping a folder child over its own folder leaves the layout unchanged, including in the dock.
- Notification badges update in open folders and app cards, including a prebuilt side page.
- A visible dock has touch-target priority over home icons; widget slots, including a stack reduced to one slot, are not hidden by the dock cover.
- Saving an arranged app list finishes the pending move once. Back in the move-apps question keeps the selection and other groups.

## 0.37.3.28 (71)

The new icon was not checked on a device yet.

- My Launcher has its own icon, an M of panels like an opening foldable, instead of Vulcan's sunset: the app icon and its themed version, the app's shortcuts, Settings and About, the search bar's logo and the first-run screen.
- Settings keys, permissions, package and signing are unchanged.

## 0.37.3.27 (70)

The owner confirmed on 2026-12-30 that it works on his phone. Released as part of 0.37.3.28.

- Add a separate search-bar visibility switch to the fallback page gear.
- The Apps visibility switch hides both frequent apps and custom app groups.
- Hidden cards retain their data, order and widget IDs.

## 0.37.3.26 (69)

Released as part of 0.37.3.28.

- Cards / fallback side page gets the tested calendar in three sizes, local events, optional cards and widgets. Existing widget IDs and card order are kept.
- News stays selectable with Premium News; the master Off setting still disables the page. No quick-settings tiles.
- Calendar size and section visibility can be changed through the page's gear.

## 0.37.3.25 (68)

Not checked on a device yet.

- Undo removal from the inner Fold dock reinserts the item and shifts neighbors if there is room.
- Existing unchanged overlaps no longer block undo; new blockers still do.
- Set the widget/block drag threshold to 12 dp.
- Refresh outdated prebuilt news pages on media changes.
- Always complete asynchronous import review, even if home was destroyed, to release Settings' I/O state.

## 0.37.3.24 (67)

Not checked on a device yet.

- Undo removal restores the original widget coordinates, free-size offsets and layer order when the original slot remains valid.
- Reduce expensive chrome and feed redraws during side-page swipes; slightly soften workspace and side-page settling.
- Faster widget drag recognition, resize feedback and size reporting; preserve the final touch position.
- No changes to app identity, signing, permissions or experimental branch.

## 0.37.3.23 (66)

Not checked on a device yet.

- Protect the desktop layout when moving an already removed widget between layers.
- Keep a confirmed backup file until the restore worker finishes, and keep Settings alive during the restore.
- Ignore outdated widget setup results for IDs already in use, including on the other Fold display.
- Compare folder backup snapshots by contents and source timestamp; retry failed reads and writes.
- Ignore invalid Android pin requests safely, and do not reopen a closing side page.
- Move system receiver and LauncherApps registrations off the UI thread, with lifecycle-safe cancellation.

Selected fixes from Vulcan PRs #350 and #355, adapted for My Launcher's separate Fold layouts. App identity, signing, settings and UI stay unchanged.

## 0.37.3.22 (65)

Device checks confirmed by the owner on 2026-12-30: direct dial on realme GT 7T (Android 17), permission grant, repeat call, dialler fallback on refusal, and ordinary shortcuts on Samsung.

- A Direct dial shortcut made the old way (some phones' Contacts, such as realme's) calls again: the launcher asks for the call permission on its first use. Refused, the dialler opens with the number typed in.
- A shortcut that doesn't open says so, instead of always asking to make My Launcher the default launcher.

## 0.37.3.21 (64)

The swipe list was seen working on the owner's Fold.

- A swipe on an app's icon can open a list of that app's shortcuts (Edit → Swipe up or down action → "The app's shortcuts, as a list"), or any one of them, named with the app so its Search isn't taken for the launcher's.
- The list of swipe actions starts with these, then an app shortcut, an app and a website; the launcher's own actions follow.

## 0.37.3.20 (63)

Released as part of 0.37.3.21.

- Ready themes leave the icons as they are; "Change the icons too" in a theme's sheet, off at first, gives them the theme's shape and one-colour icons. My themes are whole looks and bring their icons.

## 0.37.3.19 (62)

Released as part of 0.37.3.21.

- Settings → Look & feel → Ready themes: Dark, Smoke, Light, AMOLED, Wallpaper and Minimal set glass, colours, icon shape, folders, dock and labels at once, on both screens of a foldable. A sheet says what changes first, and home offers Undo after.
- My themes: the current look saved by name; hold one to update, rename, share or delete it. The look you had is saved by itself before the first theme. They are in backups.

## 0.37.3.18 (61)

Released after the owner's "ok".

- News and Wi-Fi pages: with music playing, every notification built the open side page again. The news jumped back to the top, and the Wi-Fi page could turn into the news. Only the page of cards follows the music now.

## 0.37.3.17 (60)

Released as part of 0.37.3.18.

- Notification badges: "Number color" for the number on a badge: Auto (as before, whichever of black and white reads better), White or Black.

## 0.37.3.16 (59)

Released as part of 0.37.3.18. From Vulcan's code (30ecc5ba, f7aa9191).

- Colour editor: the − and + keys, the "From theme" chip and the hex field are 48 dp tall.
- Import from other launchers: a damaged value in a backup no longer stops it, emoji in names are kept, a Nova dock with several pages is told apart better, and apps of a removed work profile don't land in the main one.

## 0.37.3.15 (58)

Tried on the owner's Fold: the settings search was seen working, nothing else reported wrong. After Vulcan 0.38.

- App menu: a shortcut's long-press menu no longer covers its name.
- A search bar at the bottom of the screen stays above the navigation bar when the dock runs under it.
- Folders with a border: in the dark theme the border can be seen.
- App menu with folders first: the folders follow the chosen sort, as the apps do. Arranged by hand, they keep the order of the Folders page.
- Settings search also finds a setting by the names of its options.

## 0.37.3.14 (57)

Released as part of 0.37.3.15. From Vulcan's code (30ecc5ba, 5278d2e9).

- Pages: a page's name is no longer cut off at a large font, and is 48 dp tall to tap.
- First run: every step scrolls, and on a low screen the sun, titles and gaps shrink so the buttons fit.
- Dark theme without glass: a chosen button stands out from the card under it; error text in the light theme is a little darker.
- Night mode: at a large font or on a narrow screen its five cards stand in two rows, so words don't split.

## 0.37.3.13 (56)

Released as part of 0.37.3.15.

- Page dots: at the left, in the middle or at the right, and "Hide after swiping", which shows them only while the pages move. As before until changed. A tap where they stand still turns pages.
- A widget being moved shows dashed lines where its edge meets a neighbour's (yellow) and where it is in the middle of the page (blue). They only show; the light catching at edges is as it was.
- Wallpaper on a foldable: small pictures of both screens' wallpapers, the open screen's outlined. The other is only to look at: a tap says to fold or unfold the phone.
- App menu: a shortcut or a website can leave home for the app menu ("To the app menu" in its long-press menu). It stands with the apps, is found by the search and in a backup, and can go back home (from Vulcan's code, #243).

## 0.37.3.12 (55)

Not checked on a device.

- Folder view: a lower sheet in the glass of the launcher's theme, as the menus wear it: close rows with hairlines between, no notes and no Done (a tap outside or a swipe down closes it). What each row does is behind an "i" at the top right. The first row says which screen's grid it is; the choices open as a list by their button.

## 0.37.3.11 (54)

More fixes from Vulcan's code after 0.37.3. Not checked on a device.

- Notification badges: a late "disconnected" from the old listener no longer clears the badges of the new one, and Settings → Badges asks Android to connect a dropped listener again (Vulcan #292).
- Icons by the phone's theme: the four system settings home watches are watched each on its own, so one missing on a phone no longer stops the rest.
- Colours: the list of themes scrolls when it doesn't fit; a colour typed over "follow" is saved. An icon whose colour or shadow can't be worked out no longer spoils the pass.
- Suggested shortcuts: one that can't be read is left out, not all of them. The drawer finishes a tab swipe only after it is hidden.

## 0.37.3.10 (53)

Not checked on a device.

- Holding an icon and moving it at once no longer flashes its menu: the menu opens 0.2 s after the hold, if the finger is still in place, or when it lets go. Held longer and then moved, the icon's menu goes at once, without the glass changing its shade.

## 0.37.3.9 (52)

Seven fixes taken from Vulcan's code after 0.37.3 (its 0.37.4 and 0.37.5, not released yet). Not checked on a device.

- Home pages no longer flicker when swiped with a transition effect (Vulcan #279).
- The pages at the left and at the right (Wi-Fi) follow the finger when pulled again while they close (#299).
- Paused work profile: icons and app menu folders no longer flicker, and the profile's badge is grey too (#336, #337).
- Icon pack list: small previews instead of whole packs in memory, and a broken pack no longer closes Settings (#291).
- App menu: the "Frequently used" row no longer makes the icons smaller (#335).
- App menu: opens and scrolls faster with many folders; their shadows are made off the main thread (#269).
- A drop, a stack of widgets, a folder's apps and a widget's size are saved from the layout as stored now, so an icon added meanwhile is not lost or doubled.

## 0.37.3.8 (51)

Not checked on a device.

- An open folder looks as on One UI: its name at the top left (tap to change it, for folders of the app menu too), at the right a button for the view and a plus; the ⋮ is gone. Longer folders have pages side by side with dots, instead of scrolling down.
- Plus: all apps on the whole screen, those of the folder first, with round ticks and a search. An app from another folder says so and moves over; one unticked goes back to the list of all apps. On home the icon moves from its page or folder; the dock keeps its icons.
- View: the folder's grid (of its own on the unfolded screen), over the screen or on all of it, and the grid on folder icons, seen on the open folder at once. More columns than fit make the icons smaller. "Auto" is 4 across, 6 on a wide screen.
- App menu: an app in a folder is no longer in the list of all apps too, once for the folders there already; a folder can still be told to keep them (Edit).
- Settings, Folders: the place of the name, "Bottom" as the window and the direction of scrolling are gone. Sorting A to Z is in the menu of a long press on the folder.

## 0.37.3.7 (50)

Accepted by the owner, 2026-12-28.

- Weather on home: any touch makes it fade at once, in 0.6 s, whatever "How long to show" says, and a show still loading doesn't come after the touch. "Always" is now "Until you touch the screen".
- Weather: "React to swipes" is gone; it only answered to turning home's own pages. The wind stays. The wallpaper is no longer read when there is no weather to show. The weather page says when power saving keeps it off.
- Backups: a copy that home can't be restored from no longer takes the place of a good one when a folder is taken in; a copy that still waits for its place isn't written over.
- Wi-Fi: when two warnings come at once, the second shows after the first is closed.

## 0.37.3.6 (49)

Accepted by the owner, 2026-12-28: the search, moving a widget and undoing it, the icons and the unfolded grid are checked on a Fold.

- Search in Settings finds every row by the name it has on its page, such as "Grid & padding", and the pages and rows it never knew: Smart folders, weather, the Wi-Fi monitor, backups, permissions, wallpaper. A setting inside such a row says which row it is in. Hyphens and accents no longer matter. The app menu's search knows the same rows and leaves out settings that aren't shown.

## 0.37.3.5 (48)

The unfolded grid is checked on a Fold.

- Icons: white plates behind icons that have no shape of their own (a Theme Park theme's) are gone again. 0.37.3.4 forced the default "reshape" on everyone; it and the older icon bitmaps are once more as each phone has them stored.

## 0.37.3.4 (47)

Fixes from two code reviews. Not checked on a device.

- Unfolded screen: "Grid & padding" no longer doubles the columns each time it is applied.
- Restore: the widgets of the unfolded screen's home come back as spots to add again, as the folded one's do, instead of vanishing or turning into another widget.
- Backup & restore: a folder with copies shows each of them (date, pages, icons, widgets, a small picture) and the chosen one is restored; a damaged file is shown and not written over unasked. Taking in the folder's copies no longer deletes the launcher's own older ones while there is room. If the current home can't be saved first, nothing changes. Each copy in the folder is read back after it is written, and one that is already there isn't written again.
- Restore, import, reset: if the backup of what was replaced can't be put in its place, it is kept and put there later.
- Wi-Fi: an app's window stops asking WiFi Traffic while it isn't on screen; the page asks less often for a day or a week; a warning that comes while something is open over home shows once it closes; an answer that didn't reach WiFi Traffic says so.
- Wallpaper: folding the phone while a photo is being set no longer notes it for the wrong screen, and the launcher says to set it again. Weather no longer takes the other screen's photo on a Samsung foldable.
- Widgets: the resize handle nearest to the finger is taken; a resize the system interrupts goes back; "Undo" after a widget is moved or resized.
- Glass: the common settings come first, those of single elements are on a sheet of their own.
- The long Menu key, the dock's endless scroll and the app launch animation, long gone from Settings, now have the value of a new install, also with old backups.

## 0.37.3.3 (46)

Not checked on a device.

- Wi-Fi windows: the question before connecting and the warnings look like the cards of Settings, in every glass theme: the blurred glass with its gloss, the icon of the application the warning is about (or a Wi-Fi sign), the details in a panel with the amounts brighter, and the launcher's own buttons. In the question each application has its icon, speed and tick, and the whole line can be tapped. The words come from WiFi Traffic as before; it needs no update.

## 0.37.3.2 (45)

Accepted by the owner, 2026-12-28.

- Backup & restore: automatic copies every day, week or month, with the date of the next one. "Make a copy now" saves to both places at once, also with the automatic copies off, and says how it went.
- Backup & restore: a folder that holds copies of another install (picked again after a reinstall) is not written over: the launcher asks whether to restore from it, keep the current home screen (the two latest old copies stay behind the new one) or pick another folder.
- Home screen: the search bar and its settings are gone, for old backups too; search stays in the app menu. "Pages" and "Default page" are gone from Settings: the Pages screen does both. Its hint is no longer cut off.
- App menu: under a glass theme "Background opacity" and "Panel theme" are hidden, as the theme sets both; the opacity no longer changes the status bar icons and label shadow there. "Close after launch" is gone: the menu always closes, after a shortcut too. "Remember tab and scroll position" moved to the browsing section.
- Folders: "Swipe to open" is gone, a tap always opens a folder; a single folder can still open on a swipe (Edit). The window's corner radius is hidden while the glass theme sets one for folders.
- Settings: About opens from the name and version at the end of the page; its text now also names the search for an object on the wallpaper.

## 2026-12-28

- Settings of apps that aren't installed are hidden. Without WiFi Traffic: the whole "Right: Wi-Fi monitor" block, the page itself and "Add Wi-Fi monitor" in the home menus. Without Premium News: the News / Cards choice, the two news settings (also in Settings search) and the News card of the home overview; the left page shows the cards. The choices are kept and work again once the app is installed. Not checked on a device.

## 2026-12-27

- Backup & restore: "Quick start" is removed, it did nothing on a Fold; the first run keeps its "Make it yours" step.
- Page dots: a tap on a dot opens its page, with a touch area larger than the dot (never over an icon or a widget); quick taps along the dots no longer count as a double tap, and a tap far from the dots does nothing. Also in the drawer's pages and in folders with pages. Not checked on a device.
- App menu: the search bar at the bottom rises with the keyboard; it no longer shows for a moment at the end of its way.
- App menu: folders no longer shake while the keyboard closes; with the search bar at the bottom an app can be dropped into the first row of folders, and leaves for home only at the very top of the screen. Checked on a Fold.
- Settings no longer blink black as they open: with a wallpaper set through the launcher the blurred background is the launcher's own picture. Another app's wallpaper is still shown live. Checked on a Fold.
- Wallpaper: a photo is dragged and zoomed into place on the whole screen, for home, the lock screen or both; each screen of a Fold keeps its own photo, place, size and saturation, and the same photo is offered for the other screen. A photo set this way does not scroll with the pages. Checked on a Fold.
- Wallpaper: the photo is placed under home itself, its real widgets, icons and dock, instead of drawn cells; two buttons at the top hide home (or the lock screen's clock) and the panel. A screen the phone was folded or unfolded to meanwhile shows home as last seen there, else its dock. Folding or unfolding the phone there now brings up the wallpaper of the screen that opened, not the other one's photo; only a photo just set is offered for both. Checked on a Fold.
- Backup & restore: the automatic copies stand as two places, inside the launcher and your own folder, each with its last date, what happens to it when the launcher is uninstalled, and its buttons; a folder that can't be written says so with the date of its last copy. Saving to a folder is checked on a Fold; the once-a-day timing is not yet.
- Backup & restore: daily copies can be switched off, for both places at once; the old ones stay and can be deleted, and a copy is still saved before a reset or a restore. Not checked on a device.
- Privacy policy of My Launcher's own, in English and Russian.
- Wi-Fi windows: the question before connecting and the warnings stand at the top, in the center or at the bottom (Settings → Now page → Wi-Fi monitor), with a sample to look at; no wider than 420 dp on the unfolded screen. They wear the glass of the launcher's menus, blur and buttons included; the question's right button is the brighter one, and long words no longer cut it off. WiFi Traffic needs no change. The sample from Settings is checked on a Fold; the real windows in the new theme are not yet.
- Widgets on home are no longer tied to the grid: a new number of rows or columns leaves their size and place on the page, and a drag of the frame sets any size, not whole cells. A widget moved on home lands where it is let go, not on the cells, so two can stand with no gap between them. Edges catch lightly on the page's and other widgets' edges only; icons a widget comes to cover move to the nearest free cell. The dock still counts whole columns. Checked on a Fold.
- Widget resize: a see-through widget no longer flashes in other shades, and still melts into its new size instead of being squeezed or stretched to it: the old picture fades out as the new one fades in. Not checked on a device.
- Widgets: the resize handles show again after a widget is held and let go (lost in the 0.37.3 merge), also when the finger shifts slightly during the hold. Not checked on a device.
- News: a lamp by the title. Green: updated and the first 10 stories are ready to open; yellow: on its way, with a count; red: old or stopped, with the reason. A story opens as one retelling without the feed's line, and the whole text on a tap. Needs Premium News 1.12.0; the retelling needs its "Worker for the launcher". Not checked on a device.
- Vulcan 0.37.2 and 0.37.3 merged: Android 17 widget taps, whole widget stacks restored from a backup, a failed widget no longer harms home, new Private Space apps stay off home, drawer centring and navigation bar, icons follow Samsung themes, better search, badges and import. Left out: rotation in place and corner resize, which would break the unfolded layout and our resize frame. Not checked on a device.
- About: "Copy diagnostics" gives the crash log; Restart also refreshes the icons.
- The widget list leaves out widgets whose app asks to be hidden from it (three old sizes of Clock and weather showed as bare icons). Not checked on a device.

## 2026-12-26

- WiFi Traffic warnings (heavy background use, forgotten Starlink session) and its question before connecting show as cards in the theme of home (needs WiFi Traffic 1.20.1); a card goes away when its warning is over and replaces the notification (1.20.2). Not checked on a device.
- Wi-Fi page: a tap on "Blocking works" lists only the blocked apps; a tap on an app opens its own window with speeds and connections (needs WiFi Traffic 1.18.0 with access). Not checked on a device.
- Wi-Fi page, "Right now": speed per app and open connections when WiFi Traffic (1.17.0) has Shizuku access; as before without it. Not checked on a device.
- Wi-Fi page: a button to block or allow each app's internet and a label saying whether blocking works (needs WiFi Traffic 1.16.0 and Shizuku). Not checked on a device.
- Smart folders: "Smart sorting" in home More and in the app list menu; reset of hand-made category choices.
- The AI token and header value are sealed with Android Keystore.
- Weather: each effect can be turned off; optional weather colour over the screen; optional softer effects in the dark (light sensor).
- A new app of no known category is offered any of the folders; the weather colour is stronger.

## 2026-12-25

- Weather on your own wallpaper: drops bend the picture and sun catches bright edges; outline an object by finger or with AI and rain, snow and light fall on it.
- A story opens on the whole cover screen in the home theme (needs Premium News 1.11.0).
- Weather: realistic, cinematic and minimal styles, time of day, moonlight, and particles that answer to swipes.
- The unfolded screen keeps its own grid, size, label and dock settings.
- Rain, snow, clouds and fog follow the wind (needs clock app 3.79).
- Weather plays after unlocking by default; every return home is a choice.
- Weather effects on home (rain, drops, snow, sun, clouds, fog, storm, night) with the FlipClock app: intensity, show time with a fade, economy mode.
- Resizing a widget is smooth: the frame follows the finger and the widget glides to each new size, its content fading into the new layout.
- App drawer: a tap outside the search bar puts the keyboard away.
- Smart folders: your own categories, and merging two categories.
- Opening the app list offers a folder for a newly installed app (switch on the Smart folders page).
- Smart folders can ask your Cloudflare AI about apps the phone can't place (new INTERNET permission; Offline switch, daily limit, settings taken from Premium News).
- Smart folders (Settings): sorts apps by purpose on the phone, with a preview, per-app correction and undo. Replaces "Suggest folders".
- With a glass theme, the home screen's edit buttons and the Settings icons sit on rounded glass squares.
- Settings: clock style, status bar, orientation and night mode are trimmed (home follows the phone's rotation); the launch animation is Android's own. Side pages now really has the Wi-Fi monitor switches and no duplicate custom colours.
- Settings: rarely used options are off the screens ("Show all settings" brings them back); Dock and Side pages (with the Wi-Fi monitor) are on the first page; Restart is in About. Fixed: the folder preview and window rows were missing.
- With a glass theme, buttons, Settings tiles and switches of options wear the theme instead of opaque dark fills; the Wi-Fi periods look like the news categories.
- Wi-Fi page: the app list fills the height the other blocks leave, shorter with the limit shown and taller without.
- Fixed: the launcher crashed on every start after the Wi-Fi page was switched on (its switch was rewritten as text).
- Wi-Fi monitor page to the right of the home screens (needs WiFi Traffic 1.14.0; 1.14.1 for the scrolling list and opening an app): the day's limit and speed, apps (including "right now"), the last 7 days. Added with "+" in Pages or Add in the home menu; blocks can be hidden.
- Уведомление «Элемент удалён» — округлое, в цветах темы стекла.
- Обои через лаунчер с насыщенностью 0–150% (новое разрешение: установка обоев).
- Стекло по элементам: у дока, новостей, меню, папок, меню приложений и настроек могут быть свои параметры.
- Настройки почищены: убраны редкие и бесполезные пункты (значения сохраняются), настройки дока, «Сейчас» и альбомной сетки видны только когда применимы, второстепенное перенесено в «Дополнительно».

## 2026-12-24

- Свой идентификатор и подпись ключом Premium News.
- Страница новостей слева из Premium News, выключатель по удержанию стола. «Назад» из новости возвращает на неё.
- Темы «Графит», «Дымчатое стекло», «Светлый иней»: стол, док, новости, меню приложений, настройки.
- Изменение размеров виджета сразу по удержанию.
- Стеклянная подложка под значки (не в доке и не под значками с собственной плашкой).
- Переключатель «Приватное пространство в меню»; поиск не включает инкогнито на клавиатуре.
- Настройка «Эффекты»: полные, экономия ресурсов, без эффектов. Длительности анимаций по ТЗ.
- Непрозрачность дока работает и со стеклом.

## Не сделано

- Отдельные раскладки для двух экранов Fold, двухколоночная лента.
- Плавная смена темы на рабочем столе; своя непрозрачность стекла для новостей и контекстных меню (насыщенность не сделана: лаунчер не получает изображение обоев).
- Раскрытый экран: сетка стола ровно вдвое шире обычной, в меню приложений не меньше 7 колонок, новости и главная страница настроек в две колонки.
- Новости на раскрытом экране: слева неподвижно главная новость и AI-резюме, прокручивается только лента.
- Статья на раскрытом экране открывается окном на месте ленты; прочитанные новости приглушены, новые отмечены синим (нужен Premium News 1.9.0).
- Название My Launcher во всех надписях вместо Vulcan; автор и лицензия Vulcan Launcher указаны в «О приложении».

- Исправлено: значки в списках выбора приложений иногда становились крошечными из-за миниатюр папок.
- Меню приложений: пункт «Новая папка»; значок можно перетащить на папку.
- Значки: оригинальные, по теме, тёмные, светлые.
- Док: скругление и размытие.
- Смена темы: пример в листе темы проявляется плавно.
- Док: настройка высоты.
- Значок из папки можно перетащить обратно в меню приложений или в другую папку.
- В меню значка «Добавить» переименовано в «На стол».
- Fold, этап 1: переключатель «Отдельный стол для раскрытого экрана» (Настройки → Рабочий стол). Свои значки, виджеты и страницы на внутреннем экране, сетка вдвое шире.
- Fold, этап 2: док раскрытого экрана по центру и по ширине значков, вмещает до 7.
- Значок в доке можно вставить в любое место и поменять местами: соседние плавно раздвигаются.
