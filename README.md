# NeedIt

NeedIt asks whether you want to keep each screenshot the moment you take it. A small card floats up at the bottom of the screen: tap **Delete** or **Keep**, or swipe it — left to delete, right to keep, down to decide later. It tucks itself away after 10 seconds, and the rest of the screen stays usable the whole time. Works in portrait and landscape.

Built with Jetpack Compose and Material 3 Expressive, set in Google Sans (Pixel system font).

## Install
Every push to `main` is built by GitHub Actions. Open **Releases** on your phone, download `NeedIt.apk` and install it. Builds share a signing key, so updates install over the previous version.

## Setup
Allow these in the app:
- **Photos** — detects new screenshots (choose *Allow all*)
- **Display over other apps** — shows the prompt on top of any app
- **Media management** *(optional)* — deletes in one tap without a system confirmation
- **Notifications** *(optional)* — fallback prompt if the overlay can't be shown

Then turn NeedIt on and use **Preview prompt** to try it.

## Preferences
- **Confirm before keeping** — asks a second time before keeping
- **Move to bin instead** — deleted screenshots can be restored for 30 days
- **Auto-hide** — tucks the prompt away after 10 seconds

## How it works
A foreground service watches MediaStore for new images in `Screenshots` and shows the prompt as a system overlay. Deletion uses `MediaStore.createDeleteRequest` / `createTrashRequest`. The app has no internet permission.

Requires Android 12 or later.

---
Made by **OWKR**.
