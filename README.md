# Androïde: French Gate for Android

[![Tests](https://github.com/MustansirS/androide/actions/workflows/tests.yml/badge.svg)](https://github.com/MustansirS/androide/actions/workflows/tests.yml)

**Instagram, YouTube or any other apps you choose stay closed until you finish a short French exercise.** Finish one and they all open for 15 minutes. You can also turn the blocking off and use the app just to learn French.

Everything works offline and stays on the phone. The app has no internet permission, needs no account and no Google services, and so suits GrapheneOS. It is a personal app, installed from a file.

It is the twin of the iPhone app, [pomme](https://github.com/MustansirS/pomme), with the same exercises and the same rules.

| Medieval | Cyberpunk | Greek Myths | Eclipse | Transhumans | Cat King |
|:-:|:-:|:-:|:-:|:-:|:-:|
| <img src="docs/medieval.jpg" width="160" alt="The Medieval theme"> | <img src="docs/cyberpunk.jpg" width="160" alt="The Cyberpunk theme"> | <img src="docs/greek-myths.jpg" width="160" alt="The Greek Myths theme"> | <img src="docs/eclipse.jpg" width="160" alt="The Eclipse theme"> | <img src="docs/transhumans.jpg" width="160" alt="The Transhumans theme"> | <img src="docs/cat-king.jpg" width="160" alt="The Cat King theme"> |

**Contents:** [What it does](#what-it-does) · [Install it](#install-it) · [Set up blocking](#set-up-blocking) · [Get a French voice](#get-a-french-voice) · [How it decides what to ask](#how-it-decides-what-to-ask) · [How answers are checked](#how-answers-are-checked) · [Compared with the iPhone](#compared-with-the-iphone) · [Privacy](#privacy) · [Build it](#build-it) · [Project layout](#project-layout) · [Change things](#change-things) · [Tests](#tests) · [Limits](#limits) · [Ideas for later](#ideas-for-later) · [Credits and licences](#credits-and-licences)

## What it does

### Nine sections, five levels

One switch on the home screen sets the level for the whole app, from A1 to C1. Questions are a mix around it that adapts to your answers: about half at your level at first, most of the rest from the levels below, and now and then one from the level above. This is how many there are at each level, counting the easier ones:

| Section | What you practise | A1 | A2 | B1 | B2 | C1 |
|---|---|--:|--:|--:|--:|--:|
| Vocabulary | Words by theme | 142 | 318 | 555 | 780 | 892 |
| Verbs | Infinitives, participles, 14 tenses, and whether *à*, *de* or nothing follows | 898 | 3,944 | 7,759 | 11,798 | 13,351 |
| Nouns | Gender, plurals, meanings | 78 | 141 | 186 | 222 | 240 |
| Prepositions | Place, time, countries, *à* and *de* | 25 | 47 | 64 | 72 | 75 |
| Adverbs | Meaning, forming, placing | 12 | 33 | 52 | 61 | 66 |
| Cognates and faux amis | Friends and false friends | 16 | 37 | 54 | 66 | 72 |
| Grammar | 19 topics, from articles to the subjunctive | 65 | 186 | 272 | 299 | 305 |
| Sentences | Whole sentences, both ways | 543 | 1,136 | 1,676 | 2,116 | 2,145 |
| Mixed | Any of the above in one exercise | | | | | |

### Exercises you can shape

Each section comes with ready-made exercises, and you can change, delete or add your own. An exercise has:

- 1 to 50 questions, in either direction or both
- its own topics, and for verbs its own tenses and verb groups
- relaxed, normal or strict checking
- 5 to 120 minutes of unlocked time, or none if it is only for practice

### The rest

- **Your progress** (tap your day streak) shows how long you practised in the last 7 or 30 days, per day and per section, and how much was right first time. It also shows how each level is going, and which mix of levels that gives you. A table counts how many questions you have answered and got right, for every section and level. Time stops counting when you leave the app or do nothing for a minute.
- **Your next level**: once you are ready for it, the home screen offers it. "Not yet" puts it off for two weeks. *Your progress* always shows how close you are.
- **Your skills** shows what is weak and what is strong, with an exercise made from your weak spots.
- **Sort words** lets you swipe away words you already know, from all levels or from one you choose. Words you get right on the first try in practice join them. They come back only as an occasional check, or when you test yourself on them.
- **Answer by speaking** (off until you turn it on in Settings) adds a microphone button wherever the answer is in French. It fills in the answer box and you check it yourself, so being misheard never counts against you. It goes by sound, so it can't tell "parle" from "parlent": what sounds right is written right.
- **Speaking test** (in Settings): say 20 things, four of them deliberately wrong, and see how well your phone understands you. The results can be copied. Both use Vosk, which comes with the app and works without internet.
- **Words you're learning** lists what you said you don't know or haven't got right yet, and lets you practise just those. They also come sooner in your normal exercises.
- **Words you know** can be sorted from A to Z, grouped by gender or by 21 topics, and tested by kind, level or topic. You can also go through them like when sorting, and swipe away those you forgot.
- **Example sentences** with translations show every word in use, after you answer, on the card while you sort it, and in the list of words you know.
- **De or du, à or au?** (in Grammar) practises when *de* and *à* stand alone and when they take an article. The rule and a contrasting example follow every answer, and a guide has all the rules on one page.
- **What follows a verb** is explained whenever its meaning depends on it: *penser à* is to have in mind, *penser de* to have an opinion. A switch in Settings, off at first, also shows it in brackets after every verb, as in *penser (– / à / de)*.
- **Conjugation tables** appear after a verb answer, so you see the form among the others.
- **French read aloud**, once the phone has [a French voice](#get-a-french-voice). Nothing is read by itself on silent or vibrate.
- **A widget** shows a new word every ten minutes. Tap it for the next one, or tap its tick if you know the word.
- **Six themes**, each with its own scene, characters, lettering and app icon: Transhumans (the one you start with), Medieval, Cyberpunk, Greek Myths, Eclipse and Cat King.

| A right answer | Whole sentences | Every tense | Sort words |
|:-:|:-:|:-:|:-:|
| <img src="docs/answer.jpg" width="200" alt="A right answer, with the wizard cheering"> | <img src="docs/sentence.jpg" width="200" alt="A sentence with the wrong word struck out and other ways to say it"> | <img src="docs/tenses.jpg" width="200" alt="The same person of a verb in every tense"> | <img src="docs/sort.jpg" width="200" alt="A word to swipe right or left"> |

## Install it

You need Android 10 or later.

1. On the phone, download [French-Gate.apk](https://github.com/MustansirS/androide/releases/latest/download/French-Gate.apk). It is always the latest version.
2. Tap it, and allow installing from there when asked.

You can also [build the app](#build-it) yourself, which makes `app/build/outputs/apk/release/app-release.apk`.

The app never expires. To update it, install the new file over the old one, and your progress stays.

> [!IMPORTANT]
> Updates only install if they are signed with the same key. For the downloads, that is `~/.android/debug.keystore` on the Mac of the owner, with a copy in the secret `SIGNING_KEY` on GitHub. An app you build yourself has your own key, so to change between the two you have to remove the app first, which deletes your progress.

## Set up blocking

It takes about two minutes, once. The app shows the same steps under **Finish setting up blocking**.

1. Tap **Open accessibility settings**, choose **French Gate** and switch it on.
2. Android probably says "Restricted setting" or "App was denied access" the first time, because the app doesn't come from a store. Go back to French Gate and tap **Open app info**.
3. Tap the three dots at the top right, then **Allow restricted settings**. The dots only appear after Android has refused once.
4. Go back to the accessibility settings and switch French Gate on. Tap **Allow**.
5. Open Instagram. You should land in a French exercise.

Instagram and YouTube are blocked to start with. To change that, go to **Settings › Choose apps to block**. Settings, the phone app, home screens and keyboards are not in the list, because blocking them could lock you out.

```mermaid
flowchart LR
    A[A blocked app<br>is on the screen] --> B{Time left?}
    B -- Yes --> C[It stays open]
    B -- No --> D[French Gate starts an exercise]
    D -- Finished --> E[All of them open<br>for the time you earned]
    E -- Time runs out --> B
    D -- Left early --> F[Still locked. You can carry on<br>within 10 minutes]
```

To stop blocking for a while, use the switch in the app's settings.

## Get a French voice

Many phones without Google services have no French voice. One free way to get one:

1. Install [SherpaTTS](https://f-droid.org/packages/org.woheller69.ttsengine/) from F-Droid, and download a French voice in it.
2. In French Gate, go to **Settings › Choose a voice**, which opens Android's speech settings.
3. Choose SherpaTTS as the preferred engine.

Any other speech app with a French voice should work too.

## How it decides what to ask

- **New material** is a mix of levels that follows your answers, in each section separately. At first, about half comes from your own level, 45% from the levels below (mostly the nearest one) and 5% from the level above. When the easier questions go well, they shrink to about 15% (30% for verbs) and harder ones grow to at most 15% for vocabulary and 4% for grammar and sentences. When they go badly, they grow to 60% or more, and harder ones stop. Only your first answer to a question counts, and only the last 20 questions of each level. About one new conjugation in seven is of *être*, *avoir*, *aller* or *faire*.
- **Ready for the next level** means at least 40 different questions at your level, 85% of them right, and no section below 70%. It looks at the last 20 questions of each section, and at your latest answer to each, so what you have learned since the first time counts. A section only counts against you after 10 questions.
- **Reviews** come back after a day, then less and less often. Something counts as *learned* once you have got it right three times over at least four days, or for a single word, as soon as you get it right on the first try.
- **Skills** such as "Imparfait" or "Nouns: Gender" get a score in which recent answers count more. They are shared: missing the imparfait in Verbs also brings up sentences that use it.
- **Lean towards**, in the exercise editor, sets the mix: balanced, weak spots, new material or reviews.
- Only the **first try** counts. Unless you turn it off, a missed question returns later in the same exercise until it is right.

## How answers are checked

| Checking | Small typo | Missing accent | Casual French (*J'aime pas*) |
|---|---|---|---|
| Relaxed | forgiven | forgiven | accepted |
| Normal | forgiven in sentences, and pointed out | forgiven, and pointed out | shown the written form |
| Strict | wrong | wrong | shown the written form |

Verb and grammar forms must always be exact: *parle* is never accepted for *parlé*.

**Masculine or feminine**: either is right for adjectives (*grand*, *grande*) and for words for people (*le voisin*, *la voisine*), because the English doesn't say which one is meant. The other form is shown after the answer, also for sentences (*je suis fatigué*, *je suis fatiguée*) and verb forms (*je suis allé*, *je suis allée*).

For sentences, any correct wording should count. The app works out question forms, *tu* or *vous*, *nous* or *on*, and *je vais faire* or *je ferai*, and about 1,650 sentences have more answers added by hand. Slang words are marked as slang. When the app still misses a correct answer, **I was right** makes it count from then on.

## Compared with the iPhone

| | iPhone | Android |
|---|---|---|
| Blocking | A Shortcuts automation, when an app opens | An accessibility service, when an app opens and when time runs out while you use it |
| Blocked apps | Those you choose in Shortcuts | Those you choose in the app. Instagram and YouTube to start with, also as Instagram Lite and from ReVanced |
| French voice | Built in | From a speech app |
| Widget | Lock Screen and Home Screen | Home screen, and lock screens that take widgets |
| Fonts | Apple's | Free ones that look similar |
| Speech recognition | Built in, on the phone only | Vosk, which comes with the app |
| Expiry | After 7 days to a year, depending on how it was installed | Never |

Progress is not shared between the two.

## Privacy

Android warns that an accessibility service can have "full control". It says that about every such app. What French Gate really asks for is in [`gate_service.xml`](app/src/main/res/xml/gate_service.xml) and the [manifest](app/src/main/AndroidManifest.xml):

- Android only tells it about the apps you block and the home screen, and not about any other. It needs the home screen to tell an open app from its widget.
- It can see which apps are installed, to list them for you.
- It does not ask to read what is on the screen.
- It has no internet permission, so it cannot send anything anywhere.
- Its other permissions are for the optional "time is up" notice and for the microphone, which it asks for when you first speak. Android shows a green dot whenever the microphone is on.

Android may include the app's progress in the phone's own backups, if you have those switched on.

## Build it

The easy way is to open this folder in Android Studio. From the Terminal on a Mac with Android Studio installed:

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleRelease
```

It needs the Android 37.2 SDK platform, which Android Studio offers to install.

## Project layout

```
core/                 The rules and all French content. Plain Kotlin, so it is tested on the Mac in seconds.
  src/main/kotlin/            Exercises, conjugation, answer checking, reviews, skills, unlocking
  src/main/resources/content/ Words, sentences and drills, as text files
app/                  The app, in Kotlin with Jetpack Compose
  art/                        Drawings, characters and themes
  ui/                         Screens
  widget/                     The widget
  GateService.kt              The blocking
tools/                Scripts for tests and icons
docs/                 Pictures for this page
```

Apart from Google's own Android libraries and Kotlin's JSON library, it uses [Vosk](https://alphacephei.com/vosk/) with its small French model to understand speech. These make up most of the app's 58 MB.

## Change things

| To | Do this |
|---|---|
| Correct a word's topics or gender | Edit `content/words.tsv`: `French\|topic;topic\|gender\|singular of a plural`. Every new word needs a line, and the tests name any that is missing |
| Add words | Add `french = english` lines to `content/vocabulary.txt`. Separate several right answers with ` / ` |
| Correct a sentence, or accept more answers | Edit `content/more_answers.tsv`. Its first lines explain the format |
| Change what follows a verb (*à*, *de* or nothing) | Edit `content/verb_links.tsv`. Its first lines explain the format |
| Change the rules or questions of "De or du, à or au?" | Edit `content/article_rules.tsv`. Its first lines explain the format |
| Change an example sentence | Edit `content/examples.tsv` |
| Add an adjective or a word for a person | Add its forms for both genders to `content/genders.tsv` too, unless they are the same |
| Change which apps are blocked at first | `STANDARD` in `BlockedApp.kt`, and `gate_service.xml` |
| Add a theme | A name and colours in `art/Theme.kt`, a scene and cast in `art/ThemePacks.kt`, and an icon in the manifest |
| Make an app icon | `swift tools/icons.swift OUT_FOLDER PICTURE...` fits square pictures into Android's round icons |

A change to the content or rules has to be made in [pomme](https://github.com/MustansirS/pomme) too. One test compares everything the rules produce with a saved fingerprint, `core/src/test/resources/golden.txt`, so it fails after any such change until the fingerprint is renewed.

## Tests

```
./gradlew :core:test              # the rules, on the Mac
tools/test.sh SERIAL...           # everything, shared between the phones or emulators named
tools/golden-on-phone.sh SERIAL...  # whether a phone decides the same as the Mac
```

`adb devices` lists the serials. `tools/test.sh -p FOLDER SERIAL...` also saves pictures of the screens. On a phone, the tests put a test build over the app but leave its progress alone.

GitHub runs all of them for every pull request and after every merge, on Android 10 and Android 16 (`.github/workflows/tests.yml`). The emulator for Android 17 crashes on GitHub's computers, so run the tests on Android 17 on a Mac now and then.

The tests have been run in emulators with Android 10 and Android 17, with stand-ins for Instagram and YouTube. Real phones have only been tried by hand, and not every part of the app on them yet.

## Versions

The number says how much changed: **1.1.1** only repairs something, **1.2.0** adds something, and **2.0.0** is a very big change. The two apps are numbered separately.

To make a new version, add it at the top of `core/src/main/resources/content/whats_new.md`, with a few lines on what changed, written for the people who use the app. The build takes its number from there. Once it is merged and all tests have passed, GitHub makes a release with the same notes and the app file, `French-Gate.apk`.

After an update, the app shows these notes once, with those of any version that was skipped. They can be read again in Settings.

## Limits

- Websites are not blocked, unless you block the browser itself.
- If time runs out while a video plays untouched, the gate may only close at the next touch.
- Only apps in the same user profile are blocked.
- **Force stop** in Android's app settings switches the blocking off. The home screen then says so.
- There is no export of your progress yet, B1 and above have few questions in some topics, and there is no C2.

## Ideas for later

- Your own word lists, and multiple choice as a way to answer
- Export and import of your progress
- Listening exercises, and "listen and repeat"
- More questions at B1 and above, and C2

## Credits and licences

- Most sentences, and most questions in "De or du, à or au?", come from [Tatoeba](https://tatoeba.org), written and translated by its volunteers, under [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/). Some were given extra accepted answers.
- The fonts are Libre Bodoni, Barlow Condensed, Marcellus and Jost, under the SIL Open Font License. The licences are in `app/src/main/assets/licences`.
- Speech is understood by [Vosk](https://alphacephei.com/vosk/) and its model `vosk-model-small-fr-0.22`, under the Apache License 2.0. The licence is in `app/src/main/assets/licences`.
- The pictures in Greek Myths are by the Etsy seller terrafique, bought and used with permission. They are not free to take from here: please buy your own copy from the seller.
- The characters in Transhumans are drawn by [Pablo Stanley](https://www.transhumans.xyz), who gave them away under [CC0](https://creativecommons.org/publicdomain/zero/1.0/). The colours were added for this app.
- The characters in Cat King are by Josef Sparrow ([facesfilledwithflies](https://www.deviantart.com/facesfilledwithflies)), used with his permission. They remain his, all rights reserved, so ask him before using them in anything else.
- The rules in "De or du, à or au?" were checked against [Tex's French Grammar](https://www.laits.utexas.edu/tex/gr/det4.html), the [Académie française](https://www.dictionnaire-academie.fr/article/QDL064), the [OQLF](https://vitrinelinguistique.oqlf.gouv.qc.ca/23514/la-grammaire/les-determinants/determinants-indefinis/de-dans-une-phrase-negative) and [French Today](https://www.frenchtoday.com/?p=646). The explanations are our own.
- The other drawings are drawn in code, and the remaining content was written for this app. Levels follow common CEFR practice but are a judgement.

**The code has no open licence.** You are welcome to read it and learn from it, but please ask before you copy it or publish an app made from it. The material listed above keeps its own terms.
