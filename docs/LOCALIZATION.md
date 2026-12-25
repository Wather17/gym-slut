# Localization Guide (PT-BR & EN)

Gym Slut supports Brazilian Portuguese (`pt-BR`, default) and English (`en`) across the entire production interface, notifications, Health Connect rationale, default catalogs, and Gym Academy content.

## Language Selection & Persistence

- By default, the app follows the Android system language (`AppLanguage.SYSTEM`).
- Users can override the language inside **Settings → Language** (`Follow Android language`, `Portuguese`, `English`).
- On **Android 13+ (API 33+)**, the setting synchronizes with the system per-app language picker via `res/xml/locales_config.xml` and `AppCompatDelegate.setApplicationLocales(...)`.
- On **API 26–32**, `AppLocalesMetadataHolderService` (`autoStoreLocales="true"`) persists the selection across restarts, and background callers (Services, BroadcastReceivers, Workers, and Notifications) MUST obtain resources through `AppLocaleHelper.localizedContext(context)` instead of raw `context`.

## Resource Organization

String resources live under `app/src/main/res/values/` (default PT-BR) and `app/src/main/res/values-en/` (English):

- `strings.xml` — app name, navigation destinations, notification channels, settings language options, Academy reminder preferences, asset feedback, and Health Connect privacy rationale.
- `strings_common.xml` — reusable actions and labels (`action_*`, `label_*`).
- `strings_notifications.xml` — workout ongoing notification, rest timer notification, quick replies, and default reminder texts.
- `strings_training.xml` — `feature/{catalog,plans,workout,training}`.
- `strings_meals.xml` — `feature/meals`.
- `strings_academy_today.xml` — `feature/{academy,gamification,today,progress}`.
- `strings_progress_settings.xml` — `feature/{health,bodyweight,history,settings}`.

### Rules for New Strings

1. **Always use Android resources** (`stringResource(R.string.*)` / `pluralStringResource(R.plurals.*)` in Compose, or `AppLocaleHelper.localizedContext(context).getString(...)` outside Activities).
2. **Use positional placeholders** (`%1$s`, `%2$d`) identically in both `values/` and `values-en/`. Never concatenate translated fragments.
3. **Use `<plurals>`** for quantity-dependent messages (`one` and `other` required in `values-en/`).
4. **Never translate** the `Gym Slut` / `Gym Academy` brand names, technical identifiers, database keys, routes, JSON keys, or user-generated content.
5. **Exceptions**: if a literal string in a UI file is genuinely non-translatable (for example a technical token), mark that single line with `// i18n-ignore: <short reason>`. Do not disable lint rules globally or introduce a baseline file.

## Catalog Localization & Bilingual Search

Persisted Room records stay in PT-BR with **no Room schema migration** and **no `BackupPayload` change**:

- `CatalogLocalization` maps built-in equipment and exercises (keyed by `defaultImageKey` + canonical PT-BR name, only when `isCustom == false` and the user has not renamed the item).
- `FoodLocalization` maps built-in foods by `stableKey` (only when stored `name`/`variant`/`notes` still match the seed's canonical values).
- `AcademyLocalization` maps built-in accessory guides, anatomy entries, and terminology cards by `stableKey`.
- `EnumLocalization` provides `localizedLabel(locale)` / `localizedSymbol(locale)` for all domain enums.
- **Bilingual search**: searching in either Portuguese or English (ignoring case and diacritics, without duplicates) finds matching catalog items regardless of the selected app language. Custom or manually renamed items match only their persisted text.

## Automated Enforcement

Two checks run automatically in CI (`lint-and-debug-apk` job):

1. **Android Lint** (`lintDebug`): fails on `MissingTranslation`, `ExtraTranslation`, `StringFormatInvalid`, `StringFormatMatches`, `ImpliedQuantity`, and `HardcodedText`.
2. **Static localization verifier** (`./gradlew verifyLocalization` or `python3 -B scripts/verify_localization.py`): verifies PT/EN resource parity, placeholder consistency, plural completeness, and blocks hardcoded user-facing strings in Compose UI and notification code.
