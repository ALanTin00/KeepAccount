## 1. Streaming Backup Format

- [x] 1.1 Define version 3 metadata, canonical SHA-256 digest encoding, count limits, and localized validation errors.
- [x] 1.2 Add stable paged Room queries for exporting all bills without loading the complete table.
- [x] 1.3 Implement streaming version 3 JSON writing for categories, templates, and paged bill records.
- [x] 1.4 Implement streaming version 3 validation for structure, fields, counts, and SHA-256 while preserving version 1/2 compatibility.

## 2. Atomic File Safety

- [x] 2.1 Write exports to a sibling temporary file, flush and sync the file, then validate it before publication.
- [x] 2.2 Preserve the last valid backup and atomically replace the formal backup without truncating it on failure.
- [x] 2.3 Copy imports to an immutable private snapshot and clean temporary files after success or failure.

## 3. Transactional Restore

- [x] 3.1 Implement one Room transaction covering category merge, built-in repair, template fallback, bill deduplication, and bill insertion.
- [x] 3.2 Stream verified version 3 records into fixed-size database batches and enforce `imported + skipped = validated total`.
- [x] 3.3 Route legacy version 1/2 restores through the same single-transaction coordinator.
- [x] 3.4 Move file and database work to the I/O dispatcher and keep duplicate backup actions disabled.

## 4. User Feedback

- [x] 4.1 Add five-language messages for integrity verification, count summaries, atomic-write failures, and rollback failures.
- [x] 4.2 Update the change-phone result UI to show backup total, imported count, duplicate count, and verification status.

## 5. Verification

- [x] 5.1 Add tests for empty and normal version 3 round trips, checksum/count mismatch, truncation, and version 1/2 compatibility.
- [x] 5.2 Add a 20,000-record device test covering paged export, batched restore, exact field preservation, and duplicate re-import.
- [x] 5.3 Verify failed validation and injected mid-restore failure leave the previous backup and database unchanged.
- [x] 5.4 Run unit tests, device tests, lint, debug/release builds, permission checks, and OpenSpec strict validation.
