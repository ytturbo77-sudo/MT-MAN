# Contributing to MT MAN

Thank you for contributing to MT MAN.

## Guidelines

1. **Honesty First**: Never introduce fake metrics, simulated FPS numbers, or claims that software can boost cellular signal strength or create a hardware gyroscope.
2. **Respect Android Security**: Do not add arbitrary shell execution, root escalation, game memory access, or input injection.
3. **Code Style**: Follow idiomatic Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, and keep UI decoupled from diagnostic engines.
4. **Testing**: Add JVM unit tests or Robolectric tests (pinned to `@Config(sdk = [36])`) for new logic.
5. **Localization**: Add user-facing strings to both `res/values/strings.xml` and `res/values-ar/strings.xml`.
