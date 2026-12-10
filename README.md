# New Browser (community starter)

A clean-room Android browser starter using Android WebView. This project does **not** copy or redistribute ANP Browser code/assets. The supplied APK was inspected only to identify feature areas. Before reusing any original implementation, branding, assets, or behavior, verify the original app's license and obtain permission where required.

## Version 0.2.0 features
- Professional dark-navy / teal homepage
- Quick links: Facebook, Instagram, YouTube, Google, Wikipedia, Gmail
- URL navigation and selectable Google, Bing, DuckDuckGo, Yahoo, and Ecosia search engines
- Multiple WebView tabs with tab switcher and close-current-tab action
- Bookmarks saved locally on the device
- Browsing history saved locally (up to 100 recent distinct URLs)
- DownloadManager integration with Android download notifications
- Private tabs are excluded from this app's saved history and use no-cache mode
- No premium, subscription, payment, account activation, or payment-verification code
- minSdk 23; Android 11 is supported in principle

## Important privacy and security notes
- Private tabs are not equivalent to a hardened private profile. Android WebView's cookie store may be shared with regular tabs, and websites/network providers can still observe activity. Do not describe this mode as anonymous.
- This build does not yet include an AdBlock engine, per-site permissions UI, advanced tracking protection, or full browser-grade multi-profile isolation.
- JavaScript is enabled for site compatibility. Only browse trusted websites.

## Build
### Android Studio
Open this folder in Android Studio, allow Gradle sync, install Android SDK Platform 35 and Build Tools, then Build > Build APK(s).

### Build APK using GitHub Actions (phone-friendly)
This project includes `.github/workflows/build-apk.yml`. Upload the project folder to a GitHub repository, open its **Actions** tab, run **Build New Browser APK** (or push to `main`), wait for the workflow to finish, then download the `NewBrowser-debug-apk` artifact from the successful run. This produces a debug APK, not a Play Store release. APK compilation and Vivo Y21 device testing have not yet been verified in this environment.

## License
Starter source is offered under Apache-2.0. See LICENSE. Third-party dependencies retain their own licenses. This does not grant rights to the original ANP Browser code or assets.


## Version 0.3.0 — Optional account direction

- Browser use remains available without signing in (guest-first).
- Added an Account & Sync information screen to the app menu.
- Bookmarks, history and settings remain local on this build.
- Google Sign-in and cross-device cloud sync are intentionally not activated yet. They require a Firebase project owned/authorized for New Browser, its Android app registration, SHA fingerprints, OAuth client configuration, and security rules. Do not reuse private credentials from the original ANP Browser project without explicit authorization.
- No Premium, subscription, payment, trial, or paid-plan UI is included in this starter.

This is a source-code starter update, not a compiled APK. Build and device testing are still required.


## Version 0.4.0 — Local privacy controls

- Settings provides actions to clear local browsing history and bookmarks.
- Added a clear-cookies action with a warning that this may sign the user out of websites.
- Account & Sync remains guest-first information only; Google OAuth and cloud sync are not active.
- This is an early WebView starter. Private tabs are not fully isolated from regular WebView cookies/cache. No advanced AdBlock/VPN implementation is claimed.
- Build and test with GitHub Actions or Android Studio before installing.


## Version 0.5.0 — VPN integration foundation

- Updated app version to 0.5.0 (versionCode 5).
- Added New Browser VPN & IP Tunnel entry in the app menu.
- Added a protocol/provider catalogue for staged integration: WireGuard, SOCKS5, VLESS, VMess, Trojan, Shadowsocks, and optional user-provided Proton/Mullvad configurations where supported.
- The VPN screen explicitly states that no tunnel is active yet. This avoids presenting non-functional controls as working VPN features.
- Real WireGuard engine, Android VPN permission flow, secure configuration storage, and device testing remain the next implementation tasks.
