# Changelog

## 0.1.3-alpha
- Compact portrait layout for narrow, tall phones; preserve the wider E-Ink and landscape layouts.
- Cap the combined header and Now Playing player at 40% of the measured app viewport; keep the queue independently scrollable.
- Smaller cover, capped two-line title, single-line artist/album info, compact header and navigation. Keep playback controls accessible even on very short screens.
- Denser Now Playing queue rows on portrait phones. Device verification remains necessary.

## 0.1.2-alpha
- Open the Library after a newly added folder is successfully scanned; show new-track count and report inaccessible sources without interrupting playback.
- Split audio tuning into Basic (Bass, Vocal, Treble, Flat/Pop/Rock/Acoustic/Vocal presets) and Advanced (device EQ bands and Preamp). Existing EQ settings are migrated; gain headroom is applied automatically.
- Make slider tracks visible in grayscale.
- Add one-second playing marks on the record/album art and active list row; no continuous bitmap rotation or full-list redraw. Off disables these marks; refresh stops while paused or out of focus.
- Keep the same package ID and upgrade signing certificate. Physical-device verification remains necessary.

## 0.1.1-alpha
- Update progress from actual playback near each one-second boundary; suspend UI refresh when not needed.
- Increase default text size and settings readability.
- Fix effects option feedback and provide clear Off / E-Ink / Standard modes.
- Reorder navigation: Now playing, Playlist, Favorites, Library.
- Engraved light-gray record fallback instead of a solid black record.
- Responsive portrait and two-column landscape layout.
- Bundle the sample track Chronicle of Signers with an option to hide it.
- Five logic unit tests passed in the initial local compilation; physical-device verification remains ongoing.

## 0.1.0-alpha
- Initial native Android participant test.
- Offline playback and background audio, SAF folders, playlists and favorites, album covers, customizable theme, EQ and sleep timer.
