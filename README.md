# need it? 📸

every time you screenshot, a material 3 expressive popup slides up and asks if you actually need it. "yeet it" deletes it, "keep" keeps it.

## get the apk
no android studio needed — every push to `main` builds on github actions.
open **Releases** (or the latest run under **Actions**) on your phone → download `NeedIt.apk` → install.
builds use a fixed signing key, so new versions install straight over old ones.

## first launch
grant in the app:
- **photos** — spots new screenshots (pick "allow all")
- **display over apps** — lets the popup show on top of anything
- **media management** *(optional)* — deletes with one tap, no extra android confirm dialog
- **notifications** *(optional)* — fallback prompt if the popup can't show

then flip the big switch on. hit **test the popup** to preview.

## settings
- double-check when keeping ("fr? u sure?")
- send to trash instead of deleting (30-day undo)

## how it works
a foreground service watches the media store for new images in `Screenshots`, then draws the prompt as a system overlay (compose in a `WindowManager` window). deleting goes through `MediaStore.createDeleteRequest` / `createTrashRequest`.

android 12+ (minSdk 31), built for pixel.
