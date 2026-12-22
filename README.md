# Habit Ring

1. Create a GitHub repo and upload everything in this folder to the `main` branch (keep the `.github` and `signing` folders).
2. Open the Actions tab. "Release APK" runs by itself. About 3 minutes later the APK is under the run's **Artifacts** (HabitRing-apk) and under **Releases**.
3. Install the APK. Turn on "Show swipe handle" and allow "Display over other apps".

No secrets are needed.

## Auto-update and private repos
The app looks for new releases in the repo it was built from, which only works if that repo is public.
To keep your code private, create a public repo named `<yourrepo>-releases` (tick "Add a README") and add a repo secret
`RELEASE_TOKEN` (fine-grained token, only that repo, Contents: Read and write). Releases then go there and updates work.
