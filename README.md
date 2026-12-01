# Running on Pepper

The app opens the main menu and requests Pepper's robot focus through QiSDK
1.7.5 (`com.aldebaran:qisdk`, downloaded from the Aldebaran Maven repository
configured in `settings.gradle.kts`). Five large German buttons open the registered
stories, quiz, jokes, movement and event-information destinations. Only the
Christmas quiz and the moves video are implemented; the other destinations
remain placeholders.

The menu displays `R.drawable.m_background` in a viewport-filling `centerCrop`
ImageView: aspect ratio is preserved and excess edges may be cropped. Readable,
high-contrast buttons sit over the image in a scrollable, tablet-adaptive grid.

### Menu speech and greetings

The first active menu with foreground robot focus introduces all five choices.
The introduction is marked when accepted, not on completion, so an interrupted
introduction is not replayed on configuration changes or returning from a feature.
An Activity-scoped `MainMenuViewModel` retains this state and saves the introduction
flag using `SavedStateHandle`.

While the menu is resumed and focused, `HumanPresenceObserver` uses QiSDK 1.7.5's
`HumanAwareness` humans-around listener and initial snapshot. Registration, reads
and removal run off the UI thread. One greeting is allowed per occupied session,
regardless of changing human IDs or group size. Only a continuously observed empty
area for at least 10 seconds permits another greeting. Time spent in a feature,
without focus or during recreation is not assumed to be empty.

`PepperSession.sayIfIdle` atomically reserves the shared action lane without
interrupting speech, animation or movement. Pending greetings wait until idle and
are discarded when the area becomes empty or the menu loses visibility/focus.
Menu exit removes awareness listeners, delayed callbacks and active menu speech.
Detection/speech failures are logged and shown in German without disabling buttons.

### Christmas quiz

The quiz draws five different questions from `cquiz/christmas_quiz_pool.json`.
Invalid entries and later duplicate IDs are logged and skipped. If fewer than
five valid questions remain, the quiz shows an error instead of repeating one.
Only displayed IDs enter the five-entry cooldown stored in `SharedPreferences`;
recent questions are eligible only when needed to fill the round.

Each answer locks the buttons. Pepper speaks the feedback before the next
question appears; if speech is unavailable, the feedback stays on screen
briefly instead. Correct answers use visual and spoken feedback; a cheering
animation is deferred until a tested one is available. The score stays on
screen for five seconds after result speech ends. **Abbrechen** exits immediately.
Interrupted feedback can be advanced with **Weiter** without scoring again.

### Moves

Each visit plays the next move in a fixed order: decorating a Christmas tree
(`R.raw.moves_pepper_decorating`), rocking a child to sleep
(`R.raw.moves_pepper_rocking_into_sleep`), calculating last year's revenue
(`R.raw.moves_pepper_calculating`), then decorating again. The index of the
next move is stored in `SharedPreferences` when a move starts, so the rotation
continues after an app restart. A missing or invalid stored index restarts at
decorating. A missing video resource shows an error instead of crashing.

The video fills the screen on an opaque black background, without
`R.drawable.m_background`. `VideoView` keeps the aspect ratio, so the
differently proportioned clips are letterboxed, never stretched. The system
bars are hidden and the screen stays awake during playback; both are restored
and the player is released when playback ends, fails or is cancelled.
**Zurück zum Hauptmenü** stays visible and cancels everything immediately.
A recreated view (for example after rotation) does not restart the clip or
advance the rotation; it shows **Erneut abspielen** to replay the same move.

Pepper's movement goes through `moves.MovementController`: `start` returns
`false` when nothing can run and otherwise reports completion once on the main
thread; `cancel` stops it. The feature returns to the main menu when both video
and movement have finished. No Pepper animation resources exist in this project,
so `DisabledMovementController` is used: the video plays alone and Pepper does
not move.

Required assets before movement can be enabled: three Pepper animations
(QiSDK `AnimationBuilder`/`AnimateBuilder`, for example `.qra` files in
`res/raw`), one per move and each matching its roughly five-second video
(decorating a tree, rocking a child, calculating annual revenue), created and
tested on the robot. Then implement a `MovementController` with
`PepperSession.runAction` and use it in `MoveFragment`.

## Architecture

`mainmenu.MainMenuActivity` is the only Activity. It holds the robot focus for
the whole app session and shows either the main menu or exactly one feature
fragment (`mainmenu.FeatureFragment`). All robot actions run through
`mainmenu.PepperSession`, which executes them one at a time off the main
thread and cancels them when a feature is closed or the robot focus is lost.
All five feature destinations are registered in `mainmenu.Feature` as
Fragments in their respective packages.

### Cancellation contract

Use `FeatureHost.openFeature` to navigate and `FeatureHost.returnToMainMenu`
for both cancellation and returning home. Android Back uses the same path.
Only one feature can be open; repeated taps cannot add duplicate destinations.
The existing root `MainMenuFragment` is the main-menu destination.

Each feature view owns a `FeatureWork`. Register timers, executor operations,
`VideoView` or `MediaPlayer` instances with `track` **before** starting them.
Use `onCancel` for other pending operations and state cleanup. Deliver worker
results and delayed UI work through `postDelayed`; cancelled scopes reject
late callbacks and immediately clean up late resource registrations.
Cleanup errors are logged without skipping other resources.

Returning home first cancels Pepper work, then cancels `FeatureWork`, then
removes the feature (including its fragment-scoped ViewModels). Focus loss
also cancels feature work; stopping or destroying its view releases resources.
Recreated feature views have an empty work scope rather than replaying
speech, media or timers. Focus regain never automatically restarts feature work.
Placeholders display no media, so they use the standard background; future
fullscreen video/PDF layouts must cover it with an opaque background.

`PepperSession.runAction` is the shared lane for speech, animation and movement;
`say` uses the same lane. Supply **nonblocking QiSDK async factories** for
preparation and execution. Both futures are tracked and receive
`requestCancellation()` on cancellation. Focus checks, action starts and
cancellation share a lock so a stale action cannot start after cancellation.
Only foreground robot focus permits actions. A serial worker waits for the
previous future to finish before starting another action; invalidated results
never reach the UI. No animation data or movement behavior is included.

Unit coverage is in `app\src\test`; device navigation/cancellation checks are
in `app\src\androidTest`. Physical Pepper checks are still needed for focus
loss/regain, cancelling real speech/movement, and rapid cancellation while
an action is being prepared.

## Connect Pepper

1. Enable Developer options and ADB on Pepper's tablet.
2. Connect the tablet and development computer to the same network. Find the
   tablet address in its **For Run/Debug Config** notification.
3. In Android Studio's terminal, replace `TABLET_ADDRESS` with that address
   and run:

   ```powershell
   adb connect TABLET_ADDRESS
   adb devices
   ```

4. Approve the **Allow ADB** prompt on Pepper's tablet. The device should
   appear as `device` in the output.

If `adb` is not on your PATH, use the `platform-tools\adb.exe` executable in
the Android SDK location shown in Android Studio's SDK Manager.

## Run from Android Studio

Open this project, select the `app` run configuration and Pepper's tablet,
then select **Run**. Pepper's tablet is commonly listed as
`ARTNCORE LPT_200AR`.

Alternatively, build and launch from a PowerShell terminal in the project
root. Replace `TABLET_SERIAL` with the device identifier shown by
`adb devices`:

```powershell
.\gradlew.bat :app:assembleDebug
adb -s TABLET_SERIAL install -r -t app\build\outputs\apk\debug\app-debug.apk
adb -s TABLET_SERIAL shell am start -n com.example.vwg_christmas_special/.mainmenu.MainMenuActivity
```

The Gradle daemon is configured for JDK 25 in
`gradle\gradle-daemon-jvm.properties`. Use a compatible JDK if the build
cannot find Java.

For more connection details, see the
[United Robotics Group Pepper guide](https://github.com/unitedroboticsgroup-france/MyPepperApplication#connecting-to-pepper).
