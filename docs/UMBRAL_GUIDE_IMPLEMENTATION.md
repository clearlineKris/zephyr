# Umbral Android guide implementation

The Android shell now provides Launch, House, ON90 Switch Board, Inbox, Calendar, Chats, Agents, and Settings through one primary drawer. Quick Entry is inline below the week calendar and starts in Inbox. Realm ownership, Xanadu subject category, ON90 lens, and agenda date are independent fields on a stable local record.

| Area | Implementation | Verification |
| --- | --- | --- |
| Launch and calendar | `StarsteelShell.kt`, independent dot/square marks, overflow counts, full date/category/realm accessibility labels | Android device smoke; store independence test |
| House and subject tree | `HouseRegistry.kt`, registry-backed realm capsules and nested sections | Device capsule dismissal and navigation; registry owners retain existing source meanings |
| ON90 | `UmbralSymbols.kt`, native detached carets and shared-record filtering | Device five-lens navigation; stable record identity test |
| Capture, routing, pins | SQLite v2 in `StarsteelStore.kt`, transaction-backed migration/reordering, durable text draft | v1 migration, process restart, Inbox, pin and ordering tests |
| Chats | Native Hermes host, recipient hub, recent chats, per-recipient draft, original streaming/cancel/retry and attachments | Existing shared chat tests; real gateway end-to-end still requires reachable network |
| Facet identity | Six vector cuts, one profile preference/metadata source in strip, picker, header, composer and recents; separate thread color key | Store recreation and isolation tests; live two-bot create/edit/remove remains a device check |
| Agent Oracle | Explicit catalog enablement, declared access review, stable source IDs, editable endpoint draft, actual Hermes checks and sign-in | Catalog/URL/access tests; unsupported adapters are rejected |
| Models | Encrypted gateway/profile catalog cache, update time/stale label, manual configured-model entry for unsupported discovery, explicit replacement for unavailable selected models | Cache isolation/recreation test; existing model API tests |
| History | Encrypted original chat store and read positions; preserve downloaded rows and chats across partial refreshes and disconnection | History regression tests beyond former rolling limits |
| Branding and About | Broken orbit/dot launcher and app mark; separate verified Zephyr, Kyllene and Herald contribution cards and license | Android About screen check |

## Package and signing

The guide preview uses `dev.herald.android.guide`, version `0.2.0-umbral-guide` (code 200). It installs alongside the previous runner-signed rebuild preview. No uninstall is required. The earlier ephemeral debug signing key is unavailable, so this APK cannot claim an in-place upgrade of that installed binary.

The release workflow builds the previous source (`d0b379e7b9869014ab3ea9d74d5d8878a32f763e`) with the guide package and the same runner signing key, creates a real v1 capture in its UI, then installs the guide APK with `adb install -r`. It also runs a clean-data first-launch and process-restart pass. This tests data migration without bypassing Android signature checks.

## Evidence and remaining device checks

The artifact includes the exact checked-out source commit, APK SHA-256, Android API 35 emulator results, screenshots, and unit-test report. Do not equate a successful offline build with a verified live gateway connection.

The user-provided gateway was not reachable from the development environment (HTTP 502). Its private address is excluded from source and APK defaults. Live Hermes authentication, streamed reply, cancellation, reconnection, attachments, changing permissions on a live catalog, retired-model recovery, two same-color bots with different cuts, and spoken TalkBack focus order must be checked on a device with access to that server. The UI and adapter use the inherited Hermes protocol and platform credential store; no gateway password or API key is required in source.
