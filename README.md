# Running on Pepper

The app opens the main menu and requests Pepper's robot focus through QiSDK
1.7.5 (`com.aldebaran:qisdk`, downloaded from the Aldebaran Maven repository
configured in `settings.gradle.kts`). Five large German buttons open the registered
stories, quiz, jokes, movement and event-information destinations. Christmas stories
are implemented; the other destinations remain placeholders.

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

## Architecture

`mainmenu.MainMenuActivity` is the only Activity. It holds the robot focus for
the whole app session and shows either the main menu or exactly one feature
fragment (`mainmenu.FeatureFragment`). All robot actions run through
`mainmenu.PepperSession`, which executes them one at a time off the main
thread and cancels them when a feature is closed or the robot focus is lost.
All five feature destinations are registered in `mainmenu.Feature` as
Fragments in their respective packages.

### Christmas stories

`cstories.ChristmasStoriesFragment` loads the three JSON files under
`app\src\main\assets\cstories` with `AssetManager` on a cancellable worker.
Each file requires its matching nonempty `id`, a nonempty `title`,
`paragraphs` (or `lines`) containing nonempty strings, and the verified
`iconDrawable` name. Invalid/missing assets are logged and reported in German;
valid stories remain available, with a reload button for failures.
The three existing icons live in `drawable-nodpi` to avoid density enlargement.

A tap starts German speech only with foreground robot focus. Paragraphs are
spoken exactly in JSON order, one at a time through `PepperSession.runAction`.
QiSDK's speech-start event updates the displayed paragraph. After completion,
the story menu returns and Pepper asks about another story and mentions the
main menu. The main-menu button and Android Back use shared cancellation.
Focus loss or backgrounding cancels narration; recreation reloads selection
data but does not restart speech. No tested animation assets are packaged,
so narration disables automatic body language and adds no joint trajectories.

The existing story text is preserved, including line-like paragraph breaks
and the unfinished sentence in `der_besondere_besuch.json`; editorial corrections
are not inferred. Device tests are in
`app\src\androidTest\java\com\example\vwg_christmas_special\cstories`.
On physical Pepper, verify paragraph/speech synchronization, rapid taps,
cancellation during preparation and narration, focus loss/regain, recreation,
and the closing question.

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
