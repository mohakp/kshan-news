# Security

If you find a security problem in Kshan, please report it privately through GitHub's **Report a vulnerability** button on the Security tab rather than in a public issue.

## What the app does to stay safe

- **Encrypted connections only.** A network security config refuses plain-HTTP traffic on every Android version and trusts only the phone's built-in certificate authorities. Picture addresses given as `http://` are upgraded to `https://`.
- **Only real web links.** Every article link and picture address from a feed is checked before use: it must be `http` or `https`, name a real host, carry no user name or password, and not point at a bare IP address or a local network name. Anything else (`javascript:`, `intent:`, `file:`, `content:` and so on) is dropped, so a feed can't make the app open another app or read local files.
- **Size limits.** A feed larger than 5 MB is refused, each feed is cut off at 80 stories, and only the first 150 KB of an article page is read when filling in a missing picture.
- **No XML entity tricks.** Feeds that declare their own XML entities are refused, which blocks "billion laughs" expansion attacks. The parser never fetches external entities.
- **No secrets.** The app uses public RSS feeds only: no API keys, accounts or tracking.
- **Approximate location only, kept on the phone.** The app asks for coarse location, never precise, and names the place with Android's own geocoder (Google's location service on most phones). The approximate spot is kept only on the phone and never sent to a news site; only the place's name goes into a news search. Saying no just means picking a city by hand.
- **Saved stories stay on the phone.** They're kept in the app's private storage, are never backed up or sent anywhere, and links are re-checked as plain web pages when they're loaded.
- **Notifications only if you ask.** The notification permission is requested only when you turn on the morning headlines, and tapping the notification just opens the app.
- **No backups of app data**, and the only exported screen is the launcher.

## Build and repository

- GitHub Actions runs with read-only permissions; only the job that publishes the APK on pushes to `main` can write, and pull requests never publish.
- The checkout doesn't keep its token, and the Gradle wrapper jar is verified on every build.
- Dependabot opens weekly updates for Gradle dependencies and GitHub Actions.
- Each published APK comes with a SHA-256 checksum file.
- Debug APKs are signed with a key that lives only in an Actions secret, never in the repo. CI checks that every published APK carries exactly that key.
