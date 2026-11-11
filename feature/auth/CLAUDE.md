# CLAUDE.md

This file provides guidance to Claude Code when working in the `:feature:auth` module.

> Module path: `:feature:auth` · Build file: `feature/auth/auth.gradle.kts` · Namespace: `mega.privacy.android.feature.auth`

## Overview
Authentication UI:
- Login views. The login screen in `:app` uses them.
- Multi-account switching: the UI that lets the user switch between the accounts registered on the device, add an account, and remove an account that is not signed in.

## Layout
Under `mega.privacy.android.feature.auth`, the same layout as the other feature modules:
`presentation/<sub-feature>/{view,model}`, and `navigation/` and `di/` next to `presentation/`.
- `presentation/login/view/` — stateless login views: `NewLoginView`, the login form `RequireLogin` and the 2FA step `NewTwoFactorAuthentication`.
- `presentation/login/model/` — UI models of the login views: `LoginViewState`, `LoginError` and `MultiFactorAuthState`.
- `presentation/login/extensions/` — the string resource of each `LoginError`.
- `presentation/accountswitch/view/` — `SwitchAccountBottomSheet`, a stateless sheet that receives the accounts, the current account handle and the callbacks as parameters, and `RemoveAccountDialog`, which asks the user to confirm the removal of an account.
- `presentation/accountswitch/model/` — `RegisteredAccountItem`, the UI model of one account row.
- `presentation/freeaccountlimit/view/` — `FreeAccountLimitOverlay`, a stateless overlay that blocks the app while more than one free account is in the account switcher. It shows the dialog of a `FreeAccountLimitDialogState` from `presentation/freeaccountlimit/model/`, and a `FreeAccountLimitReason` selects the texts of the free account limit dialog.
- `presentation/addaccount/` — the add account login screen: `AddAccountLoginViewModel` and the `addAccountLoginScreen` entry, which shows `NewLoginView`.
- `navigation/` — `AuthFeatureGraph`, which registers the entries of this module. `di/` — `AuthModule`, which provides it as a `FeatureDestination`.

## Rules
- Views receive the state and the callbacks as parameters. The `LoginViewModel` of `:app` stays in `:app`, because the whole login graph (tour, create account, confirm email) shares it.
- The account switch UI models and callbacks use the account handle only. The session of an account must not go into UI state, logs or crash reports.
- Show the switch account sheet by calling the composable, not as a Navigation3 bottom sheet destination, because `BottomSheetScene` does not pass the `topBar` of `MegaModalBottomSheet`.
- Strings are in `strings_shared.xml`. Strings of the multi-account switching UI have the `switch_account_` prefix: `switch_account_sheet_` for the switch account sheet and `switch_account_free_limit_` for the free account limit dialogs.
- No design tokens: use core-ui components and the `theme/values` enums (`TextColor`, `IconColor`, `SupportColor`, `SurfaceColor`).
- Must not depend on another `:feature:*` module.

## Testing
Compose UI tests with Robolectric in `src/test`. Run: `./gradlew feature:auth:testDebugUnitTest`.
Screenshot tests in `src/screenshotTest`. Run: `./gradlew feature:auth:validateDebugScreenshotTest`.
