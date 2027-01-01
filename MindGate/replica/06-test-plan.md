# 6. Test plan

## Automated (runs in CI, does not block the APK)
`LogicTest`: delay growth and cap, quiet hours across midnight, streak, brain state.

## Manual checklist (on a real phone)
1. Install APK, open MindGate, tap "Open Accessibility settings", accept the disclosure, enable the service.
2. Tap "Guard my social & video apps". Open Instagram: pause screen appears, Continue is disabled until the countdown ends.
3. Open it again: the wait is longer by the "extra wait" value.
4. Set daily time to 15 min, use the app, confirm it is blocked after about 15 min.
5. Set scroll cap to 25, swipe through reels, confirm the block at 25.
6. Turn on Sleep & family time with a window that includes now: guarded apps show "Not now".
7. Lock the phone while a guarded app is open, unlock, confirm time is not counted for the locked period.
8. Back button and Home button on the pause screen both return Home.
9. Reboot the phone: confirm the service is still enabled.
10. Next day: yesterday appears in the chart and the streak updates.

## Devices to try
One Samsung, one Xiaomi/Realme/Oppo (aggressive battery savers), one Pixel or stock Android.
