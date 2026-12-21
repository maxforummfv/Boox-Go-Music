# Boox Go Music

*A Music Player by Dương Bùi*

A lightweight, offline Android music player designed especially for BOOX and other E-Ink devices. This is an independent community project, not an official BOOX application.

[Download APK from Releases](https://github.com/maxforummfv/Boox-Go-Music/releases) · [Report an issue](https://github.com/maxforummfv/Boox-Go-Music/issues)

> **Alpha:** work in progress. Tested initially on BOOX Go 7 by the author; the newest changes and other devices still need real-device feedback.

## Design concept

The original monochrome design concept below established the visual direction. It is an early mock-up, not a screenshot of the current alpha build.

<img src="app/src/main/assets/header_reference.png" alt="Early Boox Go Music E-Ink design concept" width="480" />

## Features

- Local MP3, M4A and other Android-supported formats; multiple music folders, including subfolders. Successful folder scans open the Library automatically.
- Play music in the background with MediaSession and headphone controls.
- Playlist, favorites with a one-tap heart, search and metadata editing.
- Embedded album art with a light engraved-record fallback.
- E-Ink-friendly grayscale interface, Bokerlam font, adjustable text size, optional one-second playing indicators and page-transition effects and custom image theme.
- Playback progress updates approximately once a second only while the player is visible and playing.
- Accessible Bass, Vocal and Treble controls, four genre presets plus Flat, advanced per-band EQ, automatic gain headroom, volume and sleep timer (hardware support varies).
- Responsive portrait and landscape layout.
- Built-in test track: *Chronicle of Signers*. No ads or internet permission.

## Install

1. Open **Releases**, choose a published version and download its APK.
2. Open the APK on the Android device and allow installation from that source when Android prompts.
3. Open Boox Go Music. Play the sample, or use Settings → Music folders to add your local music.
4. Updates signed with the same certificate can be installed over the old version.

## Build and contribute

- Android Studio, JDK 17, Android SDK Platform 35.
- Open the repo as a Gradle project and sync.
- Build a debug app and run unit tests:
  - Windows: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`
  - macOS/Linux: `./gradlew :app:assembleDebug :app:testDebugUnitTest`
- Debug builds use Android's local development certificate. They will not update an official APK signed by a different key. Use a separate test device or uninstall the differently signed app only after backing up data.
- The source provides release signing through environment variables; the official private signing key is never committed. See [BUILDING.md](BUILDING.md).
- The release APK is a separate build artifact, not stored in Git.
- Please include the Android version, device model, display mode, and steps to reproduce when reporting bugs. Avoid attaching personal music, account data or private screenshots.

### Project status

Version 0.1.2-alpha. The public source is available for review and community feedback. No general source-code license has been chosen yet. Third-party components retain their own licenses; bundled assets are included with the author's confirmation of distribution permission, not transferred or relicensed by this repository.

---

## Tiếng Việt

**Boox Go Music** là trình phát nhạc offline dành cho máy đọc sách E-Ink, ưu tiên BOOX Go 7. App do Dương Bùi phát triển, không phải ứng dụng chính thức của BOOX.

- Thư viện nhiều thư mục, MP3/M4A, tìm kiếm, playlist và yêu thích; tự mở Thư viện sau khi thêm thư mục thành công.
- Phát nền; điều khiển nhạc từ hệ thống và tai nghe.
- Giao diện trắng đen nhẹ nhàng, font Bokerlam, hình đĩa khắc sáng.
- Chọn ảnh nền, cỡ chữ, hiệu ứng phát nhạc nhẹ theo giây, EQ cơ bản/chuyên sâu, preset Pop/Rock/Acoustic/Vocal và hẹn giờ.
- Bố cục phù hợp màn hình dọc và ngang; không quảng cáo, không quyền INTERNET.

**Cài đặt:** tải APK từ [Releases](https://github.com/maxforummfv/Boox-Go-Music/releases). Đây là bản alpha, mọi góp ý về giao diện, độ mượt E-Ink, pin và lỗi phát nhạc đều được hoan nghênh ở [Issues](https://github.com/maxforummfv/Boox-Go-Music/issues).

Muốn build mã nguồn: cài Android Studio, JDK 17, SDK 35; mở repo và chạy Gradle. Không cần khóa ký riêng để build debug. Giữ tuyệt đối khóa ký chính thức ngoài Git.

*Hiệu quả pin, EQ, refresh E-Ink và khả năng chạy nền phụ thuộc từng thiết bị/cấu hình. Các thiết bị khác ngoài Go 7 cần kiểm thử thực tế.*
