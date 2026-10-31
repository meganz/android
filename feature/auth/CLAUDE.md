# CLAUDE.md

This file provides guidance to Claude Code when working in the `:feature:auth` module.

> Module path: `:feature:auth` · Build file: `feature/auth/auth.gradle.kts` · Namespace: `mega.privacy.android.feature.auth`

## Overview
Authentication UI. The login screen in `:app` uses the views of this module.

## Layout
Under `mega.privacy.android.feature.auth`, the same layout as the other feature modules:
`presentation/<sub-feature>/{view,model}`, and `navigation/` and `di/` next to `presentation/`.
- `presentation/login/view/` — stateless login views, for example `NewTwoFactorAuthentication`, the 2FA step of the login.
- `presentation/login/model/` — UI models of the login views, for example `MultiFactorAuthState`.

## Rules
- Views receive the state and the callbacks as parameters. The `LoginViewModel` of `:app` stays in `:app`, because the whole login graph (tour, create account, confirm email) shares it.
- No design tokens: use core-ui components and the `theme/values` enums (`TextColor`, `IconColor`, `SupportColor`, `SurfaceColor`).
- Must not depend on another `:feature:*` module.

## Testing
Compose UI tests with Robolectric in `src/test`. Run: `./gradlew feature:auth:testDebugUnitTest`.
Screenshot tests in `src/screenshotTest`. Run: `./gradlew feature:auth:validateDebugScreenshotTest`.
