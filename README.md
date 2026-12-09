# FitLife AI – Android starter

This is a local-first Android starter for a recovery-aware food diary and Health Connect activity dashboard.

## Included
- Health Connect permission request and daily aggregate read for steps, distance, active calories, total calories burned and weight.
- Manual meal entry with calorie totals, stored locally on the phone.
- Daily intake / total expenditure comparison.
- Recovery reminder for right humerus ORIF.

## Not yet included
- AI food-photo recognition or automatic nutrition estimation.
- Background sync / scheduled reports.
- Cloud backup or sending data to ChatGPT.
- A full protein / macro food database.
These need a secure backend or additional implementation. Never put an AI API key in the Android app.

## Build from an Android phone using GitHub Codespaces
1. Create a private repository on GitHub.
2. Open the repository in GitHub Codespaces (browser menu: Code → Codespaces → Create codespace).
3. Upload this ZIP into the Codespaces file explorer, then use the terminal:
   `unzip FitLifeAI-Android-source.zip -d .`
   The ZIP expands the project files into the current repository root.
4. Commit and push the project to GitHub. The included GitHub Actions workflow builds a debug APK.
5. Open the repository → Actions → latest successful `Build FitLife AI APK` run → Artifacts → download `FitLifeAI-debug-apk`.
6. Extract the artifact ZIP on your phone and install `app-debug.apk`. Android may ask you to allow installation from your browser or file manager.

Codespaces availability and free usage depend on your GitHub account. You may also use any Android-capable Gradle build environment.

## First launch
1. Open FitLife AI.
2. Tap “Connect / Refresh Health Connect”.
3. Grant the five requested read permissions.
4. Tap refresh again to read today's data.
5. Add meals and their estimated calories manually.

## Health data privacy
This starter reads health data only after explicit Health Connect permission. Meal entries are stored in app-private SharedPreferences on the phone. No network permission or remote upload is included. You can revoke access in Health Connect settings.

Before public Play Store release, complete the Health Connect declaration and publish a privacy policy. See:
https://developer.android.com/health-and-fitness/health-connect/publish

## Important health note
The calorie target shown is the user's provisional estimate, not a medical prescription. This app does not provide medical diagnosis. Follow the treating orthopaedic team's postoperative restrictions.
