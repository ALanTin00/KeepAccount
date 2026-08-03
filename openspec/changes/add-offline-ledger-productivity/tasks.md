## 1. Offline Foundation

- [x] 1.1 Add bundled PP-OCRv5 mobile models, ncnn native runtime, ML Kit Chinese bundled artifact, and required AndroidX dependencies while preserving the no-INTERNET manifest contract and excluding the Play Services ML Kit artifact.
- [x] 1.2 Add Room entities and DAOs for persistent categories and bill templates.
- [x] 1.3 Implement database version 3-to-4 migration that seeds all 19 built-in categories without changing existing bill records.
- [x] 1.4 Add category and template repositories with active/all queries, safe deletion rules, ordering, and reference checks.
- [x] 1.5 Upgrade local JSON backup/restore to include custom categories and templates while accepting legacy backups.

## 2. Custom Categories

- [x] 2.1 Replace fixed category list reads in add-bill and filters with persistent active categories while preserving localized built-in names.
- [x] 2.2 Implement category management state and validation for create, rename, reorder, activate, deactivate, and delete.
- [x] 2.3 Build the Compose category management page with type selection, icon selection, editing, ordering, and safe error states.
- [x] 2.4 Verify historical bills continue showing inactive category names/icons and active category invariants hold.

## 3. Offline Bill Search

- [x] 3.1 Add Room search query support for keyword, type, category, amount range, and date range.
- [x] 3.2 Implement search ViewModel state, validation, result loading, and record-detail routing.
- [x] 3.3 Build the search page and add a clear ledger entry point with empty, loading, and populated states.

## 4. Generic CSV/XLSX Transfer

- [x] 4.1 Implement RFC-style CSV encoding/decoding with UTF-8, BOM, quotes, multiline values, and GB18030 fallback.
- [x] 4.2 Implement controlled single-sheet XLSX writer and reader for the KeepAccount bill schema.
- [x] 4.3 Implement generic table candidate mapping, validation, duplicate detection, and import summaries.
- [x] 4.4 Build SAF-based local import/export UI with format selection, date range, preview, row selection, and error reporting.
- [x] 4.5 Add localized column labels and user-facing import/export status messages.

## 5. Alipay and WeChat Import

- [x] 5.1 Implement source detection and Alipay header/row adapter for CSV/XLSX exports.
- [x] 5.2 Implement WeChat header/row adapter for CSV/XLSX exports.
- [x] 5.3 Add local keyword category matching, unknown-category fallback warnings, and transaction-status filtering.
- [x] 5.4 Add payment import preview controls for row selection and category correction before confirmation.

## 6. Bill Templates

- [x] 6.1 Implement template create, edit, delete, reorder, and inactive-category validation state.
- [x] 6.2 Build the template management and selection page.
- [x] 6.3 Extend AddBillActivity/ViewModel to accept template and quick-entry draft inputs without auto-saving.
- [x] 6.4 Add template entry points from add-bill and settings/tools UI.
- [x] 6.5 完善新增账单页的模板选择闭环，使用 Activity Result 回填当前表单，重排明显入口，并验证选择过程不创建账单。

## 7. Local Smart Entry and Offline OCR

- [x] 7.1 Implement deterministic local Chinese text parsing for amount, relative/common dates, bill type, active category, note, and warnings.
- [x] 7.2 Keep local text parsing as a reusable internal capability without exposing a standalone smart-entry page.
- [x] 7.3 Define a common OCR engine contract and implement bundled PP-OCRv5 mobile inference with ncnn, including model loading, preprocessing, postprocessing, ABI packaging, and native resource release.
- [x] 7.4 Implement ML Kit Chinese bundled OCR without the Play Services artifact, dynamic model downloads, or runtime Google service dependency.
- [x] 7.5 Persist the user-selected OCR engine locally, default first use to PP-OCRv5, and dispatch recognition through the selected engine.
- [x] 7.6 Build OCR UI for model selection, image selection, current-model display, local recognition, editable recognized text, copying, and retry with the other model.
- [x] 7.7 Verify both OCR engines and the retained parser capability never require network or vendor services, and release image and engine resources when the OCR session ends.

## 8. Transaction Calendar

- [x] 8.1 Add local month/day aggregation state for calendar totals and selected-day records.
- [x] 8.2 Build month navigation, day grid, monthly summary, selected-day list, and empty-day add action.
- [x] 8.3 Add ledger/settings navigation to the calendar and route record clicks to existing detail behavior.

## 9. Widget and App Shortcuts

- [x] 9.1 Add quick-entry Intent contracts for expense, income, and template routes.
- [x] 9.2 Implement an offline AppWidget with expense, income, and template actions plus widget metadata/resources.
- [x] 9.3 Publish expense, income, and template launcher shortcuts using local resources only.
- [x] 9.4 Verify cancellation from every quick surface creates no bill.

## 10. Navigation, Localization, and Polish

- [x] 10.1 Add Activities, Manifest declarations, and settings/ledger tool entry points for all new pages.
- [x] 10.2 Add Simplified Chinese, Traditional Chinese, English, Japanese, and Korean strings for all new UI and errors.
- [x] 10.3 Reuse current category icon theme, random session assignment, empty-state artwork, and visual design across new pages.
- [x] 10.4 Add bounded loading/progress states and prevent duplicate actions during OCR and large file processing.

## 11. Verification

- [x] 11.1 Add unit tests for smart text parsing, CSV, XLSX, payment adapters, category mapping, and validation.
- [x] 11.2 Add Room migration and repository tests for categories, templates, search, safe deletion, and deduplicated imports.
- [x] 11.3 Add UI/instrumentation coverage for search, category management, templates, calendar, and confirmation-only quick entry.
- [x] 11.4 Verify merged Manifest does not contain `android.permission.INTERNET` or all-files access permissions.
- [x] 11.5 Test both OCR engines offline on representative Simplified Chinese, Traditional Chinese, mixed-script payment screenshots, and photographed receipts, covering amount, date, merchant extraction, engine switching, no-Google-Services operation, and native resource cleanup.
- [x] 11.6 Run unit tests, Android instrumentation tests when a device is available, lint, and debug/release builds for every supported ABI.
- [x] 11.7 Run `openspec.cmd validate add-offline-ledger-productivity --strict` and resolve all validation issues.
