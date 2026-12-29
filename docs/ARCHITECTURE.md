# Android package boundaries

The app module uses com.slabs.cardcircle. Create feature packages when their phase starts.

- core.error defines shared error categories. Map provider exceptions at the data boundary and propagate coroutine cancellation.
- core.ui contains typed presentation states. Use feature-specific states for more complex screens.
- feature.<name>.presentation owns Compose screens, ViewModels and observable state.
- feature.<name>.domain owns business rules, use cases and repository interfaces. Keep Android and Firebase dependencies outside this layer.
- feature.<name>.data implements repositories and translates storage models.
- di contains Hilt bindings when implementations exist.

Presentation and data depend on domain. Composables render state and send actions to ViewModels. Add shared abstractions only when a concrete use needs them.

## Shared component checks
- Open Settings in both themes. Check the sheet title, selected radio row, readable status icons, and clearance above gesture navigation.
- Tap the row label and verify exactly one choice is selected. Confirm that Done, the close icon and Android Back preserve the applied choice.
- Exercise InputField in an isolated test host. Set an error when empty, type a value and clear it. Check the error message and disabled action state.
- Switch between EmptyState and LoadingState in the test host. Verify the label and spinner appear only while loading.
- Keep test controls out of the production landing screen.
