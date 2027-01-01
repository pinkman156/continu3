# Continue

A native Android app for one person's Motorola Edge 50 Ultra (Android 17). Each slot (Gym, Guitar) holds private cards: pictures and words that make them want to go. A reminder leads to a card, the card leads to one small first move.

The problem it solves is that one bad day breaks a routine, and then they forget they want it. It reminds them why, and never what they missed.

## What it must never do
- No timer, streaks, counts of sessions, scores or mention of days missed.
- No internet permission, account, server or AI at runtime.
- **This repo is public.** Cards, starter cards, screenshots with cards in them and `personal.keystore` never go in it. Keep code, comments and commits neutral about what cards contain.
- Notifications show the slot's name only. Nothing from a card goes into a notification, a log or Recents.
- Cards never go to Android's backup. They leave the phone only through Settings, Save everything.
- The app doesn't judge, filter or rewrite what they add.

## How it behaves
The owner agreed these. Propose changes, never slip one in.
- As many reminders per slot as they like, each with its own time and days. "In 10 minutes" on the notification.
- A set has parts. Part 1 goes up full screen with the first move and **Let's go**, which closes the app. **Not feeling it** shows the next part ("You sure you don't want this?", then "Really?"). After the last open part the app closes.
- The last part is the ending. It stays locked until **I did it**, and the app believes them. In lists, previews of pasted text and the editor it's hidden until tapped.
- Single cards lead to up to two other single cards.
- Nothing repeats until everything has been seen. Reopening within two hours gives the same set.
- After a few days away: the easier move, and a starred card if there is one.
- **Let's go** is forgotten after 18 hours without a word.
- Where I stopped is optional. Left empty, the old note stays.

## Where things are
- `data/FutureRules.kt`: every decision, as plain functions. `data/PasteParser.kt`: pasted text into cards.
- `data/ContinueRepository.kt`: changes to saved things. `data/Entities.kt`, `ContinueDao.kt`: Room. Any change to a table needs a migration from version 1.
- `data/CardArchive.kt`: the private zip. `BackupJsonCodec.kt`: the notes inside it, which also reads files from 1.1.
- `data/Starters.kt`: first cards, from `assets/starters.txt`, which isn't in the repo.
- `remind/Reminders.kt`: alarms and the notification.
- `ui/ContinueViewModel.kt`: which screen is up. `ui/ContinueApp.kt`: draws it. `ui/screens/`, `ui/components/`.
- `MainActivity.kt`: reminders, shares, pickers.

## The look
An old handheld: yellow screen, pixel icons, olive keys, or dark amber. Pictures fill the screen. Words are plain and short.

## Working on it
- `./gradlew :app:testDebugUnitTest` runs everything and paints each screen into `app/build/sheets/`. Look at those PNGs after a visual change.
- `./gradlew :app:assembleRelease` builds the app file. It needs `app/personal.keystore` to install over the one on the phone. Without it the build uses this computer's debug key.
- `adb logcat -s Continue` shows its errors.
- The Mac has 8 GB: don't run an emulator and Gradle together.
- The owner knows React and Python, not Kotlin. Keep replies short.
