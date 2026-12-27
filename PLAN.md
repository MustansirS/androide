# French Gate for Android: plan

Our shared reference for the Android app. What every section, level and setting does is described in `pomme/PLAN.md` and is the same here.
Status: `[x]` built and tested in an emulator, `[ ]` not done.

## The same as on the iPhone
- [x] All levels, sections, exercises, questions, accepted answers and checking rules. The questions and answers were compared with the iPhone's, about 278,000 lines: identical, apart from the order of nine participles
- [x] Skills, reviews, streak, known words with their test and "Do you remember it?" cards, words you're learning, order and groups (gender, topic), words known from a right first try, example sentences for every word, word sort (all levels, or one you choose), "I was right", verb groups, tense tables
- [x] The themes with all characters, moving pictures, mascots and an app icon each. Transhumans is the standard one
- [x] French read aloud, on by default
- [x] Common English pairs are both right when the French allows it: "I finished" and "I've finished", "I eat" and "I'm eating", "must" and "have to", "his" and "her"
- [x] English phrases of time and place may stand first or last, and in a correction right words in another place get a softer colour

## Different from the iPhone

| | iPhone | Android |
|---|---|---|
| Blocking | A Shortcuts automation, when an app opens | An accessibility service, when an app opens, and also when time runs out while you are using it |
| Which apps | Those chosen in Shortcuts. The app itself speaks of Instagram and YouTube | Any, chosen under **Settings › Choose apps to block**, except Settings, the phone app, home screens and keyboards. Instagram and YouTube to start with (`BlockedApp.kt`) |
| Voice | Built in | From a speech app. The app explains this if there is no French voice |
| Speech recognition | Built in, on the phone only | Vosk, which comes with the app, as GrapheneOS may have none |
| Widget | Lock Screen and Home Screen | Home screen, with a tick. Also offered to lock screens that take widgets |
| Fonts | Apple's | Free ones that look similar, with licences in `app/src/main/assets/licences` |
| Expiry | Install again every 7 days | Never expires |

## Limits
- Websites are not blocked, unless the browser itself is.
- If time runs out while a video plays untouched, the gate may only close at the next touch.
- **Force stop** in Android's app settings turns the service off. The home screen then says so, and it must be switched on again.
- Only apps in the same user profile are blocked.
- Progress isn't shared between the two phones.

## Tested
- [x] Emulators with Android 10 and Android 17
- [x] After an exercise, a button leads back to the blocked app, only if opening it led to the exercise. The iPhone can't tell which one it was, so there it is a line of text
- [x] Blocking, unlocking and running out of time, with stand-in apps that carry the names of Instagram and YouTube
- [x] Time-up notice, home screen widget (tap, tick, new word after ten minutes), icon change with each theme. The icon changes once you leave the app, because Android closes an app whose icon is switched off. It is also set right after an update, in case the update removed a theme
- [x] Vosk with the 20 lines of the speaking test, read by five of the Mac's French voices: 95 of 100 judged rightly with the answer as a hint, 82 without. With the hint it often lets "un chien" pass for "un chat"
- [x] "Answer by speaking", as on the iPhone: off by default, only fills in the answer box, and listens without knowing the answer, because the hint hides mistakes
- [ ] The speaking test and answering by speaking on a real phone, with a real voice
- [ ] On the Pixel with GrapheneOS: blocking the real apps, a French voice, the widget on the lock screen, smoothness

## Later
The open points in `pomme/PLAN.md` (own word lists, multiple choice, backup, listening) apply here too. A change to the content must be made in both apps: `core/src/main` here, `FrenchGateCore` there.
