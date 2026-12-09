# Kshan

**Kshan** (क्षण, "a moment") is a small Android app that shows the news as short cards. Each card has one story: a picture, the headline, a summary of about 60 words and the source. Swipe up for the next story, tap a card to read the whole article on the publisher's site.

Android only. Written in Kotlin with Jetpack Compose.

## What it does

- **One story per screen.** Full-screen cards in a vertical pager. Swipe up for the next one.
- **Back to the top on refresh.** Refreshing goes back to the first story. While the app is open it checks quietly for newer stories every minute, and again when you come back to it. Most publishers update their feeds every few minutes, and the app's web cache keeps repeat checks small. This works on every tab, for the tab you're on: switching to a tab checks it again if its copy is more than a minute old. New stories never move the card you're reading; a small "new stories" pill appears at the top instead, counting only that tab's new stories, and tapping it loads the tab afresh and jumps up.
- **Short summaries.** The summary comes from the publisher's own feed text, trimmed to about 60 words at a sentence break.
- **Categories.** Top, Near you, Saved, India, Business, Tech, Sports, World, Science, मराठी (Marathi) and Entertainment.
- **News from where you are.** On first launch the app asks for approximate location and names the town or suburb with Android's geocoder, so it works anywhere. That place gets its own tab with Google News for the town and its district, plus the local papers of a big city within 50 km. Top mixes in two of those papers. If you say no, type any town or pick one of about 40 cities. The approximate spot stays on the phone, apart from the lookup by Android's geocoder (Google's location service on most phones); only the place's name goes into the news search.
- **One card per story.** When several papers carry the same story, it shows once, as the copy with the fullest summary and a picture, with an "Also in" button that lists the other papers so you can read their version. Headlines count as the same story when they share most of their key words, were published within a day and a half of each other, and don't quote different figures.
- **Less crime and film news.** Crime stories and film or TV gossip move down every tab: among the first cards, at most one in six is one of them, and the rest come after the other news, so nothing is hidden. The Entertainment tab keeps its films. The widget and morning alert follow the same order. Stories are spotted by their headline, in English, Marathi or Hindi, and by the section in their address.
- **Pick your sources.** The gear at the top lists every paper, with the tabs it appears in. Switch one off and its stories disappear at once from every tab, search, the widget and the morning alert. Saved stories stay.
- **Listen mode.** The "Listen" button over the picture has the phone's own text-to-speech voice read the card's headline, summary and paper, then swipe to the next card by itself, like a short bulletin. It pauses briefly after the headline, picks the most natural voice the phone has installed (an Indian English one where there is one), reads a little slower than the default, and stops a cut-off summary at its last full sentence instead of mid-word. Marathi cards use a Marathi voice (or Hindi if the phone has none). The "Voice" button beside Listen lets you pick the voice for English and for Marathi cards; tap one to hear a sample. Phones rarely say which voices are male or female, so you pick by ear. Swipe to skip a story, tap "Stop" to end. The screen stays on while it reads; leaving the app or opening a story stops it.
- **Full story in one tap.** Opens the publisher's page in a Chrome Custom Tab, so you're always reading the original.
- **Share.** Sends the headline and link to any app.
- **Search.** The magnifier searches headlines, summaries and source names across every tab and your saved stories. Tabs you haven't opened lately are loaded first so search covers them.
- **Home-screen widget.** "Kshan headlines" shows the latest Top stories (with your city's papers), as many as fit whole at its size, refreshed every 30 minutes and whenever the app loads Top. Tap a headline to read it, or the refresh button to check now.
- **Save for later.** The bookmark on each card keeps the story in the Saved tab, newest first, up to 500 stories. The headline and summary are kept on the phone, so they're there offline; the full story still needs a connection.
- **Morning headlines.** The bell at the top sets a daily notification with the top three stories, at a time from 6:00 to 9:00 AM. It uses Android's WorkManager, so the phone may deliver it a few minutes late to save battery. On Android 13 and up it asks for permission to show notifications when you turn it on.
- **Works offline.** Each category's stories are saved on the phone, so the last batch is still there without a connection.
- **Fills in gaps.** If a feed has no picture or only a one-line description, the app reads the article page's own share picture and description (its Open Graph tags).
- **Dark theme** throughout.

## Where the news comes from

Public RSS feeds that Indian publishers offer for news readers. No API key, no account, no server of our own.

| Category | Feeds |
|---|---|
| Top | Indian Express, Times of India, Hindustan Times, NDTV, Moneycontrol, India Today |
| India | Indian Express, Hindustan Times, Times of India, NDTV, India Today, ThePrint |
| Business | Indian Express, Hindustan Times, Business Standard, Moneycontrol (Business, Markets, Economy), Bloomberg (Markets, Economics), CNBC (International), Reuters |
| Tech | Indian Express, Hindustan Times, Times of India (Gadgets), Bloomberg (Technology) |
| Sports | Indian Express, Hindustan Times (Sports, Cricket), Times of India |
| World | Indian Express, Hindustan Times, BBC News, Al Jazeera, DW, France 24, WION, The Guardian, Semafor, Axios, Financial Times, Bloomberg (Politics), Reuters |
| Science | Indian Express (Science, Health), Times of India (Science) |
| Near you | Google News searches for your town and its district, plus the nearest big city's own Times of India and Hindustan Times pages, plus ABP Majha for Mumbai, Pune, Nagpur, Nashik, Kolhapur, Chhatrapati Sambhajinagar and Beed (and TV9 Marathi for Pune) |
| मराठी | TV9 Marathi, ABP Majha (home and Maharashtra), Pudhari, Saam TV, Lokmat, Sakal, Loksatta and Maharashtra Times (both through Google News) |
| Entertainment | Indian Express, Hindustan Times, Times of India |

Many Bloomberg and Financial Times stories are for subscribers, so the full article may ask you to sign in. Reuters stopped offering public RSS feeds in 2020, and Loksatta, Maharashtra Times, ThePrint and WION have no feed that loads in a news reader, so their stories come from Google News searches limited to their sites. Google News cards show the headline and the real publisher's name, and open the story through Google News. The Hindu is left out everywhere, including stories that a Google News search brings in.

### Feed check

The **Feed check** workflow loads every feed in `Feeds.kt` and `Cities.kt` and lists which ones work. It runs when either file changes, every Monday, and on demand from the Actions tab. Indian Express often turns away GitHub's servers, so it can show as broken there while still loading on a phone.

The feed lists live in [`Feeds.kt`](app/src/main/java/app/kshan/news/data/Feeds.kt) and [`Cities.kt`](app/src/main/java/app/kshan/news/data/Cities.kt). Add or swap a feed there and it shows up in the app. The app shows only what each feed publishes (headline, short description, picture) with the source's name, and every card links to the original article. All news content belongs to its publishers.

## Get the app

Every push to `main` is built by GitHub Actions. The newest debug APK is attached to the **Latest debug build** pre-release on the Releases page, with a SHA-256 checksum beside it. Download `kshan-debug.apk` on an Android phone (Android 8.0 or newer) and allow installs from your browser when asked.

Each build is signed with the same key, kept in the `KSHAN_DEBUG_KEYSTORE` Actions secret (a base64 PKCS12 file, alias `kshandebug`), so a new APK installs over the old one. CI checks the signature on every build. If the secret is missing, the build still works but gets a one-off key and warns about it.

## Build it yourself

You need a recent Android Studio, or JDK 17 with the Android SDK (API 37).

```bash
git clone <this repo's URL>
cd <repo folder>
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`. Install it on a connected phone with:

```bash
./gradlew installDebug
```

Or open the folder in Android Studio and press **Run**.

Run the unit tests (feed parsing, summaries, dates) with:

```bash
./gradlew testDebugUnitTest
```

## How it's built

| Part | Choice |
|---|---|
| Language and UI | Kotlin 2.4, Jetpack Compose, Material 3 |
| Swiping | Compose `VerticalPager` |
| Networking | OkHttp |
| Feed parsing | Android's `XmlPullParser` (RSS 2.0 and Atom) |
| Images | Coil |
| Offline cache | JSON files per category (kotlinx.serialization) |
| Opening articles | Chrome Custom Tabs |
| Min / target Android | 8.0 (API 26) / 16 (API 36) |

```
app/src/main/java/app/kshan/news/
├── MainActivity.kt
├── data/
│   ├── Article.kt         card model and saved-feed model
│   ├── Feeds.kt           categories and their RSS feeds
│   ├── RssParser.kt       RSS and Atom reader
│   ├── TextUtils.kt       HTML cleanup, ~60-word summaries, dates
│   └── NewsRepository.kt  downloads, merges, de-duplicates, caches
└── ui/
    ├── NewsViewModel.kt
    ├── NewsScreen.kt      top bar, categories, pager
    ├── NewsCard.kt        one story card
    └── theme/Theme.kt     colours and type
```

## Security

How the app guards against bad feed data, and how to report a problem: see [SECURITY.md](SECURITY.md).

## License

MIT. See [LICENSE](LICENSE). News text and pictures belong to their publishers.
