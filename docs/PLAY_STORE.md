x`# Play Store release kit
**Package:** `com.ayushshankhdhar.messq` (permanent once published) · **Name:** MessQ · **Version:** 1.0.0 (code 1; increment versionCode every upload) · **Category:** Food & Drink (alt. Lifestyle).
**Icon/splash:** adaptive launcher icon + Android 12 SplashScreen included (`res/mipmap-anydpi-v26`). Play also needs a 512×512 PNG icon and a 1024×500 feature graphic – create these yourself.
**Short description (≤80):** Skip mess queues: see live crowd, order ahead, book pickup slots, ask AI.
**Full description:** MessQ makes your college mess faster. Check the live queue and estimated wait, browse today's menu, order in advance, reserve a pickup slot, and track your order in real time. Ask the built-in AI assistant about menus, vegetarian options and timings. Admin tools help staff manage menu, orders, queue and announcements. (Pay at counter; online payments are not supported.)
## Build a signed Android App Bundle
1. `keytool -genkeypair -v -keystore release-keystore.jks -alias messq -keyalg RSA -keysize 2048 -validity 10000` (choose your own passwords; back the file up – losing it blocks updates unless Play App Signing is used).
2. `cp keystore.properties.template keystore.properties` and fill your values (file is git-ignored).
3. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` (or Android Studio: Build → Generate Signed Bundle).
4. Enrol in **Play App Signing** when creating the app; add the **Play app-signing SHA-1/SHA-256** to Firebase (Project settings → your Android app) so Auth/App Check keep working.
## Play Console checklist
- [ ] Developer account ($25 one-time), identity verification (personal accounts created recently may need a **closed test with ≥12 testers for 14 days** before production – check current Play rules).
- [ ] Create app → upload AAB to **Internal testing** first, add testers, verify on real devices.
- [ ] Store listing: descriptions, icon 512², feature graphic, ≥2 phone screenshots (checklist below), category, contact email.
- [ ] Privacy policy URL (see `PRIVACY_POLICY.md`); **Data safety** form: collects name, email, user IDs, photos (optional), app activity (orders, feedback), device token; data encrypted in transit; deletion path provided.
- [ ] App access: provide a test student login (and admin login) for reviewers. Content rating questionnaire; target audience (18+); ads: none.
- [ ] targetSdk meets current Play requirement; `release` build tested with R8 (login, order flow, assistant, push).
- [ ] Firebase: Blaze plan, secrets set, rules deployed, App Check enforced only after verifying release build with Play Integrity.
## Screenshot checklist
Splash/onboarding · Login · Home (queue + menu) · Menu with filters · Food details · Cart · Checkout slot picker · Order tracking · Live queue · AI assistant answer · Admin dashboard · Admin orders · Dark mode.
## Testing checklist
Register/login/reset · session persistence · role routing (student can't reach admin) · menu search/filter · cart math · duplicate-tap order · slot full · admin status flow + push · queue pause blocks checkout · offline banner + cached menu · dark/light · rotate/small screen · assistant errors (airplane mode).
**Reminder:** nothing here means the app is published. Publication happens only after you submit and Google approves it.
