# Tiffin · Android demo

## What I cut and why

The slice is browse → kitchen menu → simulated trial → relaunch without another paywall. I cut real billing, location, accounts, delivery-slot booking, images, and push notifications. None is required to prove that the three screens and the persistent trial work. The weekly menu is a read-only preview; the demo does not take orders or make any charge.

## Build and run

Use Android Studio, JDK 17 (or a compatible JDK 21), Android SDK 35, and an Android 7.0+ device or emulator. From the repo root:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest
```

On Windows, use `gradlew.bat` instead of `./gradlew`. There is no backend, API key, real billing, or account setup. Android Studio opens this folder directly.

### Quick reviewer walkthrough

1. Launch Tiffin. Open a kitchen and see its seven-day menu.
2. Tap **Subscribe** or open the app for the third time from a fresh install. Rotate or background/return without counting an extra launch. The automatic prompt is a one-time nudge; manual Subscribe remains available until the demo trial is accepted.
3. Check the ₹1-now and ₹249-next-day copy, including the local date. Tap **Start ₹1 demo trial**. There is no payment SDK or actual charge.
4. Force-stop and reopen. The demo plan badge persists; neither the automatic prompt nor the Subscribe button returns. To start the demo from scratch, clear only Tiffin’s app storage.

### State and instrumentation

The catalog loads a fictional JSON asset off the main thread and publishes loading, empty, error/retry, or ready state. Lifecycle-aware Compose collectors render immutable UI state. SavedStateHandle retains the selected kitchen and checkout route across recreation, while launch count, automatic-prompt marker and the simulated trial are written to local preferences. Rotation does not count as a launch. The paywall’s date is a checkout quote shown in the device time zone. The demo has no background billing.

`Analytics.kt` has one interface and a Logcat adapter, with four events: catalog loaded (can they browse?), kitchen viewed (interest), paywall shown (manual vs. automatic), and trial started (only after the local write succeeds).

## Task 2 · Agent code review

- **Unobserved mutable state:** In-place mutations do not notify Compose, so a successful load can leave the screen empty.
- **Unstable effect key:** A mutable list created during composition doubles as the effect key; recomposition can restart the fetch against a new list and discard the previous result.
- **Blocking I/O in the UI coroutine:** A synchronous read can freeze the UI; an uncaught failure also means there is no error/retry state.
- **Bundled credential in a query string:** It can be extracted from the APK or exposed in request logs, leading to unauthorized requests and charges. The demo does not need credentials. A production client should call a backend, which keeps privileged credentials off the device and out of URLs.

Corrected screen and load pattern (the running app also preserves empty/error UI):

```kotlin
class KitchenViewModel(private val repo: KitchenRepository) : ViewModel() {
    private val _state = MutableStateFlow<Catalog>(Catalog.Loading)
    val state = _state.asStateFlow()
    private var job: Job? = null

    init { load() }

    fun load() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.value = Catalog.Loading
            try {
                val kitchens = withContext(Dispatchers.IO) { repo.readBundledKitchens().toList() }
                _state.value = if (kitchens.isEmpty()) Catalog.Empty else Catalog.Ready(kitchens)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = Catalog.Error
            }
        }
    }
}

@Composable
fun KitchenList(vm: KitchenViewModel) {
    when (val state = vm.state.collectAsStateWithLifecycle().value) {
        Catalog.Loading -> CircularProgressIndicator()
        Catalog.Empty -> Text("No kitchens to show.")
        Catalog.Error -> Button(onClick = vm::load) { Text("Retry") }
        is Catalog.Ready -> LazyColumn {
            items(state.kitchens, key = { it.id }) { KitchenRow(it) }
        }
    }
}
```

## Task 3 · Release note

Before release, I’d test a clean install on an API 24 emulator, an API 30 low-memory device, and a current physical Android phone. I’d browse offline, inject empty and malformed catalogs in a QA build, and verify error recovery. I’d reproduce the third-launch prompt, dismiss it, open it from Subscribe, and confirm the exact date near midnight. I’d then accept the trial, rotate, recreate the process, force-stop and reopen. I’d also check that the price and consent remain legible with large text and TalkBack.

The failure I’d watch for first is an upgrade that loses the paid marker and shows the paywall again. Before a public rollout I’d add privacy-safe entitlement diagnostics, with an alert if a paid install sees a paywall. Local Logcat by itself cannot tell the team this happened in production.

At 11 p.m. I’d stop the staged Play rollout, reproduce the issue on the released build, and ship the last good code with a higher version code. I’d verify the replacement reads existing paid state; users should never have to clear their data. A real billing launch also needs a safe feature flag for disabling new checkout without revoking existing access.

Next: (1) extend device coverage for launch/resume and entitlement persistence; (2) add privacy-safe crash and entitlement monitoring; (3) implement Play Billing, verified entitlements, restore and cancellation before accepting real payments.

## AI workflow

The candidate’s AI-use notes accompany the submission separately.
