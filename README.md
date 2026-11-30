# MessQ – AI-Powered Smart Mess & Canteen Management (CSE226, Problem P01)

Native Android app (Kotlin, Jetpack Compose, Material 3, MVVM + Repository, Hilt, Room, DataStore) with a Firebase backend
(Auth, Firestore, Cloud Messaging, Cloud Functions, Storage, App Check) and a Gemini-powered mess assistant behind a secure Cloud Function.

**Application ID:** `com.ayushshankhdhar.messq` · **Version:** 1.0.0 (code 1)

> ## Verification status (please read)
> | Part | Status |
> |---|---|
> | Cloud Functions (TypeScript) | Compiled with `tsc` and the 3 logic unit tests passed in the build sandbox. Functions were **not** run against Firebase/Gemini. |
> | Android app (Kotlin) | **Written but NOT compiled or run.** The build sandbox cannot reach Google's Maven repository and has no Android SDK. Expect to fix a few compile errors on first Gradle sync; send them back and they are quick fixes. |
> | Android unit/UI tests, Firestore rules tests | Written, **not executed**. |
> | Play Store | **Not published.** Release material only; publication requires your Play Console account and Google review. |

## 1. Features
Student: splash, onboarding, register/login/reset, home dashboard (greeting, live queue, quick actions, active order, today's menu, announcements), menu with search + category/meal filters, food details, cart, checkout with pickup-slot picker (Pay at Counter), order tracking (progress indicator), order history (Active/Completed/Cancelled) with reorder, live queue, slot booking, notifications (FCM + in-app), feedback, AI assistant, profile (edit, photo, theme, notifications, password reset email), offline banner + cached menu/orders/announcements.
Admin: dashboard (real stats), order management (confirm → preparing → ready → complete, cancel with reason, validated transitions), menu CRUD with image upload and availability, queue management (count, service time, thresholds, status override, pause ordering), slot generator/capacity/close/delete + bookings, announcements (visibility, start/end dates), feedback viewer/filter, analytics (orders/day, popular items, meal split, completed vs cancelled, ratings), settings (mess timings for the AI, theme, demo-data loader).

## 2. Architecture
```
presentation (Compose screens, ViewModels, StateFlow)  →  domain (models, repository interfaces, pure rules/validators)  →  data (Firebase + Room + DataStore implementations)
```
* `core/` Resource/error mapping, formatting, connectivity · `domain/usecase/Rules.kt` Validators, PriceCalculator, QueueCalculator, OrderTransitions, SlotValidator (unit-tested)
* `data/repository/*Impl` one per repository; Firestore is the source of truth, menu/orders/announcements are written through to Room and used as fallback offline.
* `di/Modules.kt` Hilt bindings · `navigation/` root NavHost (auth + role-guarded Student/Admin hosts, each with nested NavHost + bottom bar).
* `functions/` Cloud Functions: `createOrder`, `updateOrderStatus`, `chatAssistant`, `onAnnouncementCreated`.

### Security model
* **Role** = Firebase custom claim `admin` (set by `functions/scripts/set-admin.js`). The app routes by claim; **Firestore/Storage rules and Cloud Functions enforce it server-side**. Students cannot create an ADMIN profile or change `role` (rules).
* **Orders** are created only by `createOrder` (server re-reads prices/availability, checks queue pause, slot validity, and increments `bookedCount` in one Firestore transaction → no overbooking; idempotent via `requestId` → no duplicate orders). Clients cannot write `orders`, and admins cannot write `bookedCount`.
* **Status changes** only via `updateOrderStatus` (admin + transition table). Completing marks payment PAID; cancelling frees the slot.
* **Gemini key** exists only as a Firebase secret; the app never sees it.
* `registrationNumbers/{REG}` create-only docs guarantee unique registration numbers.

### Firestore schema (field names)
Boolean fields are named `available`, `vegetarian`, `active`, `read` (not `isX`) because the Firestore POJO mapper strips the `is` prefix on Kotlin properties. Timestamps are epoch milliseconds (Long).
`users` (uid, fullName, email, registrationNumber, department, hostel, phoneNumber, profileImageUrl, role, createdAt, updatedAt, active, fcmToken) · `registrationNumbers` · `menuItems` (itemId, name, description, category, mealType, price, imageUrl, available, vegetarian, ingredients, allergens, availableFrom, availableUntil, createdAt, updatedAt, createdBy) · `orders` (…, items[{itemId,itemName,quantity,unitPrice,itemSubtotal}], subtotal, fees, totalAmount, paymentMethod, paymentStatus, orderStatus, pickupDate, pickupSlotId, pickupSlotLabel, specialInstructions, cancellationReason) · `queue/main` (currentQueueCount, averageServiceTime, lowThreshold, highThreshold, orderingPaused, statusOverride, servingNote, updatedAt, updatedBy) · `pickupSlots` (date yyyy-MM-dd, startTime/endTime HH:mm, capacity, bookedCount, available) · `feedback` · `notifications` · `announcements` · `settings/mess` (messName, timings) · `aiRateLimits` (server-only).
Additional vs spec: `registrationNumbers`, `settings`, `aiRateLimits`. `aiConversations` is **not** implemented (chat history is kept in memory only, deliberately, for privacy).

## 3. Setup
### 3.1 Prerequisites
Android Studio (Ladybug or newer), JDK 17, Node 20, Firebase CLI (`npm i -g firebase-tools`), a Google account, a Gemini API key from https://aistudio.google.com/apikey.

### 3.2 Firebase project
1. https://console.firebase.google.com → create project (e.g. `messq-prod`). **Upgrade to Blaze plan** (required for Cloud Functions + secrets; has a free tier).
2. Add Android app, package `com.ayushshankhdhar.messq`. Add SHA-1/SHA-256 of your debug key (`./gradlew signingReport`) and later of the Play app-signing key. Download `google-services.json` → `app/google-services.json` (see `app/google-services.json.template`).
3. Enable **Authentication → Email/Password**, **Firestore Database** (production mode), **Storage**, **Cloud Messaging**, **App Check** (Play Integrity provider).
4. `firebase login && firebase use --add` (select the project).
5. Deploy rules + indexes: `firebase deploy --only firestore:rules,firestore:indexes,storage`.

### 3.3 Gemini + Cloud Functions
```bash
cd functions && npm install
firebase functions:secrets:set GEMINI_API_KEY      # paste key when prompted (never commit it)
cd .. && firebase deploy --only functions
```
Optional env (functions/.env): `GEMINI_MODEL` (default `gemini-2.0-flash`; change if Google retires it), `MESS_TIMEZONE` (default `Asia/Kolkata`; slot times are interpreted in this zone, the app uses the phone's zone), `ENFORCE_APP_CHECK=true` (turn on only after the app is registered with App Check; for debug builds register the debug token printed in Logcat under Firebase Console → App Check → Apps → Manage debug tokens).
Functions region is `us-central1` (must match `Constants.FUNCTIONS_REGION`).

### 3.4 Run the app
Open the project in Android Studio → Gradle sync → run on a device/emulator (API 26+). The Gradle wrapper JAR is not included: Android Studio regenerates it, or run `gradle wrapper --gradle-version 8.9`.

### 3.5 Create the admin account
1. Register a normal account in the app (or create a user in Firebase Console → Authentication).
2. Console → Project settings → Service accounts → Generate private key → save as `serviceAccountKey.json` **outside git**.
3. `cd functions && GOOGLE_APPLICATION_CREDENTIALS=../serviceAccountKey.json node scripts/set-admin.js you@example.com`
4. Log out and back in; the app opens the Admin dashboard.

### 3.6 Sample data
Log in as admin → More → Settings → **Load demo menu** (demo items/prices only). Then set queue values (Queue tab → Save), create slots (More → Pickup slots → Create slots) and fill mess timings (Settings). Optional student test account: register in-app (e.g. reg. no. `TEST2026`).

### 3.7 Demonstration scenario
1. Admin: load demo menu, create today's slots (e.g. 11:30–13:00, 15 min, capacity 2), set queue count 12 / 2 min, post an announcement.
2. Student A: onboarding → register → home shows queue "Moderate, ~24 min", menu, announcement → add Dal + Chapati → Checkout → pick slot → Confirm.
3. Student B: try the same slot until it shows "Fully booked" (capacity enforced server-side).
4. Admin: Orders → Confirm → Start preparing → Mark ready → student gets push + in-app notification → Complete.
5. Student: Assistant → "Suggest a vegetarian lunch", "What are the mess timings?" (answers use live Firestore data; unknown info → "I don't have that").
6. Admin: Analytics, Feedback.

## 4. Tests
* Kotlin unit tests (`app/src/test`): validators, price, queue level/wait, transitions, slot rules, LoginViewModel, cart → `./gradlew testDebugUnitTest`
* Compose UI tests (`app/src/androidTest`, login screen + components; emulator needed) → `./gradlew connectedDebugAndroidTest`. Flows beyond the login screen (cart → checkout, assistant, navigation) need the Firebase Emulator Suite wiring and are listed under Known limitations.
* Cloud Functions logic → `cd functions && npm test` (passed in sandbox).
* Firestore rules → `cd rules-tests && npm install && npm test` (needs Firebase CLI + Java; not yet run).
Integration testing with the Emulator Suite: `firebase emulators:start` and point the app via `useEmulator` (not wired by default).

## 5. Release build (Play Store)
See `docs/PLAY_STORE.md`. Summary: copy `keystore.properties.template` → `keystore.properties`, create keystore with `keytool -genkeypair -v -keystore release-keystore.jks -alias messq -keyalg RSA -keysize 2048 -validity 10000`, then `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`. Back up the keystore and passwords yourself (they are never generated or stored by this project).
Play requires new apps to target the latest Android API level at submission time; `targetSdk` is 35 – raise it if Play Console demands a newer one.

## 6. Known limitations
* Android code not compiled in the build environment (see top). No Room schema export / migrations (destructive fallback; it is only a cache).
* Cart is in-memory (cleared on process death). Payment is Pay-at-Counter only; no online gateway.
* Item ratings are not shown (no per-item rating data exists). Queue is staff-entered, not sensed; the wait time is `people × average service time`, an estimate, not AI.
* Students can't cancel their own orders in-app. Admin analytics read the latest 300 orders client-side (fine for a campus mess; use scheduled aggregation at scale).
* Push needs Play Services; notifications to a user are skipped if they disabled them in Settings (token removed).
* Date/slot checks use the phone's time zone on the client and `MESS_TIMEZONE` on the server.
* Instrumented tests cover only login/components; no Firebase-emulator integration tests yet.

## 7. Future work
Online payments (UPI/Razorpay), per-item ratings, student order cancel window, QR pickup tokens, demand forecasting (real ML), multi-mess support, WorkManager reminders, localisation.

## 8. Work distribution (group of two – adjust to real contributions)
**Student 1 – Android & UI:** project setup, Compose UI/theme/components, auth screens, student dashboard, menu/cart/checkout, booking screens, order tracking, navigation, UI tests.
**Student 2 – Backend & AI:** Firebase setup, Firestore schema + rules, Auth integration, admin dashboard, queue management, Cloud Functions, Gemini integration, backend tests.
Both: integration, testing, demo, documentation.
