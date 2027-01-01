# Clock

A simple alarm clock for Android (8.0 and later): alarms, reminders, timers, stopwatch, daily sunrise and sunset,
your own audio as the alarm sound, light and dark looks.

## Install
Download `Clock-GitHub.apk` from [the latest release](https://github.com/quietude05-source/Clock/releases/latest),
open it on your phone and allow the install.

## Updates
This edition checks this repository for a newer release (when you open it, at most every ten minutes, or from Settings) and
shows an **Update** pop-up and button. The only network request is to GitHub; alarms work offline.

## Publishing a new version
1. In `build.sh`, raise both the version number (`CODE`) and version name (`NAME`) for the GitHub edition.
2. Build with `EDITION=github sh build.sh`. It needs the private signing key in `keys/`, which is not in this repository.
3. Edit `release/notes.txt`, then commit and push.
4. Open **Actions → Publish update → Run workflow**.

Fonts are under the SIL Open Font License; see `assets/licenses.txt`.
