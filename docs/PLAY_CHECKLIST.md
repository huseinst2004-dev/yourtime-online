# Play Console checklist — YourTime Online

## Permission declaration: PACKAGE_USAGE_STATS
- Core functionality: tracking and reporting the user's own screen time and per-app usage (digital wellbeing).
- Use is not secondary: the app has no function without it.
- In-app prominent disclosure shown BEFORE opening Settings (see onboarding strings `onb_*`): states what is read, that it stays on device, and why.

## Data safety form
- Data collected: none leaves the device → "No data collected / shared".
- User controls in-app: delete all data, retention period, export to a user-chosen file, shortcut to revoke usage access.
- Encryption in transit: n/a (no network). Deletion: in-app "delete all data".

## Policy-sensitive choices made on purpose
- No INTERNET permission. No QUERY_ALL_PACKAGES (uses <queries> launcher intent).
- No foreground service. allowBackup=false + data extraction rules exclude all.
- POST_NOTIFICATIONS requested only when the user turns on "Gentle reminders" (off by default); silent low-importance channel, max 1 per schedule per day.
- No alarms/exact-alarm permissions; WorkManager only.

## Still to do before submitting
- [ ] Host PRIVACY.md at a public URL and link it in the listing.
- [ ] Release signing key + AAB build (never commit the keystore).
- [ ] Target API: keep targetSdk current with Play's yearly requirement.
- [ ] Screenshots (AR + EN), short/long description, content rating form.
- [ ] Closed test with the required tester count/duration for new personal accounts.
- [ ] Test on real devices: Pixel, Samsung, Xiaomi (OEM background limits).
