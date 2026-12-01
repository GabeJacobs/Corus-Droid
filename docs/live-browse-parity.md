# Live discovery parity

Android now has a dedicated Live browse tab and a Live unified-search filter.
The Users browse header no longer duplicates Live discovery. Existing numeric
search-vertical IDs (Users=0, Music=1, Film=2, Hashtags=3) remain unchanged;
Live uses 4, independently of its first position in the browse pager.

Active rooms are compact vertical rows with square, uncropped artwork, a current-DJ-first
avatar lineup, a LIVE badge and a trailing people count beside the title. Empty,
single-cover, two/three-cover and four-cover states keep a stable square. Counts
reuse the existing host/listener/DJ semantics and reserve an unknown-count slot.
Past rooms use an equal-height, two-column archive grid, single-line titles and tight
metadata spacing. Large fonts and searches use one column. Initial loads and the
viewport-gated paging footer use the shared shimmer treatment; Reduce Motion is respected.

Past-room metadata comes directly from the selected room snapshot. Only confirmed
full history renders as songs, with a retry path on failure. The regression test
failed before the fix because a recent-window song appeared during the pending
full-history request. Song and DJ-profile navigation retain the originating setlist.
Description expansion uses measured inline truncation and top-anchored height animation.
Creator-only deletion uses a red menu action/icon and the standard Live bottom sheet;
no test deletes a production room.

New deletion and DJ-role copy is provided in all nine Android languages. The resource
audit checks every key referenced by browse and the setlist header against every locale.

Analytics use the existing live_ event prefix and exclude search/description content:
- browse_viewed, browse_searched, browse_loaded (success/failed)
- browse_scope_changed, browse_refreshed, browse_pagination_requested
- browse_room_impression, browse_past_room_impression (visible rows, once per browse context)
- browse_room_opened, browse_go_live, past_room_opened
- setlist_viewed, setlist_song_opened, setlist_description_toggled
- setlist_djs_opened, setlist_dj_opened
- past_room_delete_prompted, past_room_delete_cancelled, past_room_deleted (success/failed)
- setlist_export_result (success/failed) retains the existing export path

LiveBrowsePreviewActivity is debug-only and renders production cards from local fixtures
without authentication, room commands or analytics. The normal app on the QA emulator
is signed out; this preview and native Compose tests provide visual/layout verification,
not authenticated production-flow or physical-device proof.

## Setlist export service parity

The ended-show and saved-setlist screens load full chronological history before
export is enabled. Export follows the selected music service: Spotify uses the
existing server export; Apple Music resolves the complete history in the user's
storefront and creates a playlist in their authorized library. Unsupported services
have no export button. Source-only tracks remain visible but are not exported.

Apple Music resolves at most four songs concurrently, removes duplicate catalog
IDs (matching iOS/web), and appends all matched songs in batches of 100. A batch
failure is reported as an export failure. Fully written exports are cached per
account, room, playlist metadata, and resolved song sequence; unchanged exports
reopen that playlist. Authorization is checked throughout the operation. The
catalog share link is preferred, with a library playlist link while Apple prepares
it. Real-account authorization and playlist opening still need device verification.

Tests cover 245-song writes, failed batches, account changes, and routing all 145
songs to Apple Music rather than Spotify. These changes are local until released.
