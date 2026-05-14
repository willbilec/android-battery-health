# Battery Health

Battery Health is an Android app for Samsung phones that shows battery health and cycle information in a simple, screen-reader-friendly layout.

It reads:

- battery level
- charging status
- battery temperature
- battery voltage
- charge counter
- Samsung battery health percent
- cycle count when Android exposes it
- estimated cycle count from Samsung battery data when Android does not

## Features

- Uses Shizuku for Samsung-specific battery data
- Puts the most important values at the top of the screen
- Includes TalkBack-friendly swipe navigation
- Shows where each value came from
- Keeps a raw details section for troubleshooting

## Requirements

- Android 8.0 or newer
- Shizuku installed
- Shizuku started and permission granted to the app

## How To Use

1. Install Shizuku from its official source.
2. Start Shizuku on your phone.
3. Open Battery Health.
4. Grant Shizuku access when prompted.
5. Use Refresh to read the latest values.

## What The App Shows

- `Health`
  - Samsung battery health percent when available
- `Cycle count`
  - Android cycle count when available
- `Estimated cycles`
  - Samsung-derived estimate when Android does not expose a cycle count
- `Samsung details`
  - raw Samsung values such as ASOC, usage, BSOH, and first use date

## Accessibility

- Important values are grouped into short swipeable items
- Section titles are exposed as headings
- TalkBack should read rows in a short format such as:
  - `Health, 96 percent. Source, Samsung dumpsys.`
  - `Estimated cycles, 415. Source, Samsung dumpsys.`

## Release Download

Download the latest APK from the GitHub Releases page for this repository.

## Notes

- Some Samsung battery values are vendor-specific and may vary by device
- If Shizuku is not running, the app will still open but Samsung-only values will be unavailable
- Going Home only backgrounds the app; a full close stops the privileged worker

## Development

Developer notes are in [docs/development.md](docs/development.md).
