# TimberConnect Native (pure Android, Kotlin + Jetpack Compose)

Native app (no WebView). Timber marketplace for India with state/district recommendations, live shared listings,
verified shops, wood calculator and an AI chatbot (Google Gemini).

## Tech stack
| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 (state-driven UI, dark mode) |
| Architecture | MVVM + Repository (UI -> AppVM -> Repo -> Firebase) |
| Async | Coroutines, Flow, StateFlow |
| Backend | Firebase Authentication (email/password) + Cloud Firestore (real-time listener) |
| AI | Google Gemini via REST (generateContent), grounded with live app data |
| Local | SharedPreferences (location), bundled JSON assets (720 districts, 23 shops) |
| Build | Gradle 8.13, AGP 8.11.1, Kotlin 2.1.20, compile/target SDK 36, min SDK 24 |

## Files
- `MainActivity.kt` : theme, bottom navigation, screen switching
- `Screens.kt`      : all Compose screens (Home, Detail+bargain meter, Shops, Chat, Tools, Sell, Login)
- `AppVM.kt`        : ViewModel (UI state, login, post listing, chatbot prompt)
- `Repo.kt`         : Repository (Firestore real-time Flow, add listing) + Gemini call
- `Data.kt`         : models, rates, fair-price formula, volume formula, asset loaders
- `assets/districts.json`, `assets/shops.json`
- `firestore.rules` : security rules (publish them in the Firebase console)

## Setup (10 minutes)
1. Firebase console > your project > Project settings > Your apps > **Add app > Android**.
   Package name: `com.ashwani.timberconnectnative`. Download **google-services.json** and put it in `app/`.
2. Firebase console > **Authentication > Sign-in method > Email/Password > Enable**.
3. Firebase console > **Firestore > Rules**: paste `firestore.rules` and Publish.
4. Get a free Gemini API key from Google AI Studio. Create/open `local.properties` in the project root and add:
   `GEMINI_API_KEY=your_key_here`
   (optional) `GEMINI_MODEL=gemini-2.5-flash`
5. Open the folder in Android Studio (JDK 17), Sync, Run on emulator.

## How the features work
- Fair price = base rate x grade (A 1.15, B 1.0, C 0.8) x local factor (0.92 if the timber grows in the state, else 1.08).
- Volume (cft) = length(ft) x width(in) x thickness(in) / 144.
- Listings: Firestore `market` collection, streamed in real time with `callbackFlow` + `addSnapshotListener`
  (`awaitClose` removes the listener = cleanup).
- Bargain meter: offer >= 97% of ask -> accept; >= 95% of fair price -> counter at midpoint; else refuse.
- Chatbot: sends chat history + a system prompt containing the user's location, local rates, live listings and shops,
  so answers use real data (grounding). The prompt tells the model not to invent shops or phone numbers.

## Limitations (say these in your viva)
- The Gemini API key is read from local.properties and compiled into the app, so it can be extracted from the APK.
  For production, call Gemini from a backend (e.g. Cloud Functions) or Firebase AI Logic with App Check.
- Rates and recommendations are indicative estimates, not live market data.
- Email/password login only; phone OTP, edit/delete screens, image upload and offline cache are future work.
- Free Gemini quota is limited; if AI errors appear, check key, model name and quota.
