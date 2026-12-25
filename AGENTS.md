# NEUROCAST (OMNI-BOARD & PHOENIX-CORE) — UNIFIED AGENTS.md (v1.0 — Native Android)

## Owner, IP & Privacy
- **Owner / Publisher:** Brian Marquis Tucker (DBA **Authentic Unlimited AU**), Virginia, USA
- **Public Support:** `tuckerstaken@gmail.com`
- **IP & Privacy:** 100% founder-owned. Keep EIN, API keys, tokens, and passwords strictly local/masked (`KeystoreCipher` / Android Keystore); never commit them or send them to AI prompts.
- **Target Stack (This Repo):** Native Android (`Kotlin + Jetpack Compose + Material 3`, `compileSdk 36`, `targetSdk 36`, `minSdk 24`). Companion Web/PWA repo lives at `authenticunlimitedau/studio-crew`, and standalone Omni-Board Android lives at `authenticunlimitedau/omni-board`.

## Execution Mode (Safe, Idempotent & Reuse-First)
- Inspect and reuse existing working code (`OmniRouterViewModel`, `SelfHealingSandbox`, `PreflightResourceGuards`, `SpatialPresenceEngine`, `MeshCastEngine`, `NeurocastSilentSync`), official Android APIs, schemas, and templates before writing anything new.
- NEVER wipe, reset, or overwrite existing user data, configs, or working features. Migrate safely with backwards-compatible defaults.
- Build ONLY capabilities genuinely supported by official Android APIs and explicit user grants. Zero TODOs, zero placeholders, zero dead controls, zero hardcoded secrets.

## Systems Design Doctrine & SCALE.md Invariants
1. **"All the Lights Off" (Immutable Snapshot + Error-Correcting Buffer):** Capture source files/configs into a frozen copy-on-write snapshot without locking or modifying originals. Run every upgrade inside an isolated staging buffer (`slot_b` / `SelfHealingSandbox`) with automated checks and auto-rollback so errors never reach live state (`slot_a`).
2. **"Baby Seeing Everything" (Unindexed to Indexed):** Start with raw authorized metadata and map it into labeled, indexed, relational knowledge and cause-and-effect understanding.
3. **"Total Image First" (Pre-Cut Puzzle / Chessboard SSD):** Map the entire reachable capability/dependency graph first so every target reveals its exact valid slot, prerequisites, and dependencies before moving or applying anything.

## Core Engineering Invariants (Non-Negotiable)
1. **Metadata First ("Zero-Read"):** Walk only user-authorized folders/data; derive actions strictly from indexed metadata and real relationships.
2. **Schema-First & Typed Routing:** Validate candidate rules and slot configs strictly before applying; block incompatible or malformed routes.
3. **Desired-State Assertions:** Validate success strictly by post-run end-state checks, independent of step order or fallback path.
4. **Security & Secret Sanitizer (`com.example.system.phoenix.SecretSanitizer`):** Official Android APIs only (no root exploits, no OS bypasses, no silent capture, no custom ciphers). Standard **AES-256-GCM** (`KeystoreCipher`). Strip API keys, bearer tokens, VPN keys, passphrases, EINs, and private paths before ANY copy, export, log, or external API call.
5. **Quota Gate (`com.example.system.phoenix.WorkspaceQuotaManager`):** Adjustable workspace cap (`50 / 100 / 250 / 500 MB / Custom`), warn at **80%** (`WARN_80`), block new writes at **100%** (`BLOCKED_100`) until scratch files are cleared or the cap is raised.
6. **Phoenix A/B Slot Rollback (`com.example.system.phoenix.PhoenixAbEngine`):** Maintain `slot_a` (Active Live) and `slot_b` (Staging). Run 5 automated self-diagnostics on `slot_b` (Schema, Conflicts, Secret Sanitizer Leak Test, Quota Headroom, Dry-Run Integrity). Auto-fallback to `slot_a` on failure; hard-stop for explicit user confirmation (`Approve & Activate`) before promoting `slot_b -> slot_a`, with manual `Roll Back` always available.
7. **Bounded Autonomy & Hard-Stops:** Before executing any workflow, state the exact step budget, pre-flight checks, and rollback path. Always hard-stop for explicit user confirmation before:
   - (a) external sends/submits,
   - (b) permission/auth grants,
   - (c) irreversible deletes, or
   - (d) `slot_b -> slot_a` promotion.

## Mandatory Verification Before Reporting Done
```bash
./gradlew compileDebugKotlin testDebugUnitTest assembleDebug
```
Verify all unit tests (including `PhoenixScaleInvariantsTest`, `HardeningAndResearchTest`, `OmniRouterVaultTest`, and `SpatialPresenceTest`) pass and `app-debug.apk` builds cleanly.
