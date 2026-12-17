# Roof Bomber 💩🏢

Chhat par phansa aadmi, lift kharab, toilet nahi — neeche ki traffic par nishana lagao!

## 📱 APK download (phone par test)
1. Is repo ke **Releases** section mein jao (right side ya `…/releases`).
2. Sabse naye release mein **RoofBomber.apk** dabao, download hoga.
3. Phone par file kholo → "Install unknown apps" allow karo → **Install**.

Har baar jab `main` branch par code push hota hai, GitHub Actions apne-aap naya APK, AAB aur Windows build bana kar naya Release daal deta hai (5–10 minute).

## 📦 Folder
| Folder | Kya hai |
|---|---|
| `web/` | Poora game (HTML5). Kisi bhi HTTPS hosting / itch.io par chalega |
| `src/roof-bomber.html` | Ek-file version (Claude artifact wala) |
| `android/` | Android app (WebView). Game `web/` se andar copy hota hai |
| `desktop/` | Windows app (Electron) — Steam / itch.io ke liye |
| `store/` | Store ke liye icon, feature graphic, description |
| `tools/build-web.py` | `src/roof-bomber.html` se `web/index.html` banata hai |

## 🏪 Play Store ke liye (AAB)
Play Store sirf **aapki apni upload key** se sign hua `.aab` leta hai. Bina key ke jo AAB banta hai woh sirf test ke liye hai.

1. Ek computer par (Java install ho) ek baar key banao:
   ```
   keytool -genkeypair -v -keystore upload.jks -alias roofbomber -keyalg RSA -keysize 2048 -validity 10000
   ```
   `upload.jks` aur password **sambhal kar rakho** — kabhi repo mein mat daalna (repo public hai).
2. File ko base64 banao: `base64 -w0 upload.jks > upload.txt` (Windows: `certutil -encode upload.jks upload.txt`, phir upar-neeche ki BEGIN/END lines hata do).
3. GitHub repo → **Settings → Secrets and variables → Actions → New repository secret**, ye 4 secret banao:
   - `RB_KEYSTORE_BASE64` = upload.txt ka poora text
   - `RB_KEYSTORE_PASSWORD` = keystore password
   - `RB_KEY_ALIAS` = `roofbomber`
   - `RB_KEY_PASSWORD` = key password
4. **Actions → Build APK, AAB and Windows → Run workflow**. Naye release ka `RoofBomber-release.aab` Play Console mein upload karo (Internal/Closed testing se shuru karo).
5. Play Console ko ek **privacy policy** link chahiye — `store/listing.txt` dekho.

## 🎮 Steam / itch.io (Windows)
Release mein **RoofBomber-Windows.zip** hai — andar `RoofBomber.exe`. Steam ke liye Steamworks partner account (one-time fee) chahiye; wahan "depot" mein ye folder upload hota hai. itch.io par seedha zip upload kar sakte ho, ya `RoofBomber-web.zip` ko HTML5 game ke roop mein.

## 🌐 Online (asli players, Google login)
`web/rb-config.js` mein apne Firebase project ki values daalo (`PASTE_HERE` ki jagah). Bina iske game offline single-player chalta hai.
Note: Google ka login Android app ke andar (WebView) Google allow nahi karta — app mein online ke liye baad mein native Google Sign-In jodna padega. Web version (Chrome) mein ye chalega.
