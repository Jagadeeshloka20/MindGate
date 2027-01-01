# 10. Launch checklist

1. Create a Google Play Console developer account (one-time US$25). Use your real details.
2. Host the privacy policy: repo Settings -> Pages -> deploy from `main` -> use `.../PRIVACY` URL, or link the GitHub file.
3. Create the app in Play Console: free, app, not a game.
4. Complete: Content rating, Target audience (18+ is simplest), Data safety (no data collected or shared), Ads (none).
5. Accessibility API declaration: explain the core purpose (pause screen and scroll limits), that it is user-enabled, and what it does not read. The in-app disclosure dialog already exists.
6. Store listing: text from 09-brand.md, icon 512x512, feature graphic 1024x500, at least 2 phone screenshots.
7. Testing track: Google has asked new personal accounts to run a closed test with a group of testers for about 14 days before production. Check the current rule in Play Console and recruit friends and family early.
8. Fix crashes from tester feedback, bump versionCode, release to production.

Soft launch idea: share the GitHub APK with 10 friends first.
