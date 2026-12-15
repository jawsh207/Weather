# Contributing

See README.md for the build setup.

## Commits

Commit as the repo owner, `jawsh207 <76641448+jawsh207@users.noreply.github.com>`. Don't add
co-author trailers or session links, and don't credit any tools or services in files, commit
messages, release notes or pull requests.

## Code

- Kotlin and Jetpack Compose, Material 3 Expressive (material3 1.5).
- Original code only. Code from Calendar, Notes, Contacts and Dialtone (Apache 2.0, same owner)
  can be reused freely.
- Keep the look in step with Calendar, Notes, Contacts and Dialtone: theme, cards and the
  typeface match them.
- Android 16 (API 36) and later only.
- No Google Play services: location comes from the phone's own location manager.
- No API key goes into the app or the source. AirNow's key lives in the weather relay
  (github.com/jawsh207/weather-relay); the app only knows the relay's address.

## Documentation

Describing the code is part of every change, not a follow-up:

- Every Kotlin file, and every class, object, interface and function in it that isn't private,
  starts with a `/** … */` description: in plain words, what it is and why it's there, plus
  anything surprising.
- When you change code, re-read its description and fix anything the change made wrong.
- Comments inside functions explain why, not what.
- Describe only what the code does. Check each claim against the code.
- Update `README.md` when a change affects building, installing, permissions, data sources or how
  a feature behaves.
- Update `docs/HOW-IT-WORKS.md` in the same commit when a change adds, removes, renames or moves a
  feature, screen, permission, data source or file.

## Tests

Logic that doesn't need a phone (parsing the weather services' answers, the wording-to-icon rules,
the air-quality and UV bands) has unit tests in `app/src/test`. Keep that logic in plain functions
so it can be tested, and add or update tests when you change it. CI runs the tests on every build
and stops on a failure. Run them locally with `./gradlew :app:testDebugUnitTest`.

`python3 scripts/check-docs.py` lists anything missing a description. CI runs it on every build
and stops the build if something is missing.
