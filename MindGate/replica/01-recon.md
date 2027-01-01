# 1. Recon

Sources: public Play Store / App Store listings and reviews of ScreenZen and BrainPal: Quit Scrolling, plus independent reviews. No code or assets were taken.

## Core loop
User picks distracting apps -> opening one triggers friction (pause, limit, block) -> the user gets a moment to choose -> stats and streaks reward restraint.

## ScreenZen (screen-time control, free, donation-supported)
- Delay before opening a flagged app; the wait can grow with each open
- Daily time limit and daily open ("pick-up") limit per app, with optional hard block
- Schedules by day and hour, blackout windows
- Custom messages, mindful options (breathing), "why am I opening this?" prompt
- Streak counter, strict mode, gesture unlock
- Weak spots users mention: total screen time sometimes wrong, some style options buggy, plain UI

## BrainPal: Quit Scrolling (reels tracker)
- Live scroll counter across Instagram Reels, YouTube Shorts, Facebook, Snapchat
- "Brain state" visual that degrades as the count climbs
- Reel-count cap that blocks scrolling inside the app (listed as Pro)
- Scroll battles with friends, streaks, mascot
- Uses the Accessibility Service to detect scrolling in selected apps

## What MindGate v2 combines
Pause with growing delay + time/open/scroll limits + brain state + streak + quiet hours + weekly chart, all free, no account.

## Hard parts
1. Reliable foreground-app detection across phone brands
2. Counting reels rather than any scroll
3. Google Play approval for the Accessibility permission

## Out of scope for now
Friends/"scroll battles" (needs a server), website blocking, iOS.
