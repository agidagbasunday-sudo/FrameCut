# FrameCut

FrameCut supports on-device editing without an account. Google sign-in, Firestore backup, and
Firebase AI features require Firebase configuration for the Android application ID
`com.aistudio.framecut.kqvrmt`.

For local builds, place the matching Firebase `google-services.json` at
`app/google-services.json`. For the GitHub Actions APK, add a repository Actions secret named
`GOOGLE_SERVICES_JSON` containing the full JSON file. Builds without this configuration still
open in local-only mode; cloud sign-in and Firebase-backed features are unavailable.
