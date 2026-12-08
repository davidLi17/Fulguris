# Personal release 26.12.8-lhg.3: fullscreen crash

The previous controller called `removeView` and immediately added the toolbar to
another container. Android's `LayoutTransition` can keep the child's `parent`
reference while its disappearing animation runs. `addView` then throws
`IllegalStateException: The specified child already has a parent`. The inline
`ui_layout` enables `animateLayoutChanges`, and the configuration refresh also
reordered that same toolbar using remove/add, exposing the same failure mode.

`ImmediateViewTransfer.kt` ends the old transition and temporarily disables the
source container's layout transition during transfer, restoring the original
transition afterwards. Same-parent reorder skips unnecessary removal. The
controller preserves the original parent, index and layout parameters. Its
active state is cleared before restoration, so an inset callback cannot treat
inline layout parameters as overlay parameters. Menus are dismissed before
configuration rearranges their anchors; preference listeners are unregistered
when the configuration changes or the Activity is destroyed.

## Targeted reproduction

```sh
export ANDROID_HOME=/home/builder/Android/Sdk
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
python3 scripts/tests/fullscreen_repro.py --out /home/builder/builds/fulguris-fullscreen-test
```

This runs only nine JVM tests with Robolectric 4.17 / Android 15 (SDK 35), using
the actual controller and transfer helper. It creates no APK and runs no app
variant, device tests, lint or browser UI. Its only resource substitution maps
the button-margin dimension to an Android system dimension. It explicitly starts
a view transition to reproduce the retained-parent state without relying on
animation timing. On the old controller, enter/exit/video-host transfer fail at
`activate:66`, `restoreInline:55`, `moveHostTo:99`; with the fix all nine pass.

Coverage: enter, exit, repeated toggles, configuration/rotation-style restoration
and reactivation, new Activity/controller hierarchy with fullscreen enabled,
controls open then exit/reenter, video host transfer, same-parent reordering.
The rotation/restart/menu tests exercise the controller sequence, not the full
browser Activity or an actual PopupWindow. No Xiaomi device stack is available;
this confirms a reproducible crash path, not identity with the user's incident.

The user subsequently confirmed the incident occurred on a portrait phone; the
tablet has not been installed. Two additional tests construct the parent/child
structure from `toolbar.xml`: a phone with the horizontal tab container hidden,
and a tablet with a visible 42dp horizontal tab strip. Both keep the 40dp address
row and 2dp progress line. They exercise animated transfer, overlay expansion
without page resizing, configuration-style rotation, and inline restoration.
Both pass with the released controller. The tablet's actual RecyclerView tab
adapter is not instantiated; this verifies toolbar container geometry/ownership,
not the full phone/tablet Activity. No application code or APK changed in this
follow-up; release tag `26.12.8-lhg.3` still identifies its original app commit.

Android sources explain the retained-parent behavior:
- https://developer.android.com/reference/android/view/ViewGroup#startViewTransition(android.view.View)
- https://developer.android.com/reference/android/animation/LayoutTransition#removeChild(android.view.ViewGroup,android.view.View)

## Local crash reports

`LocalCrashReporter` installs during Application attachment, before preferences
and Activity creation. Uncaught Java/Kotlin exceptions write a UTF-8 report to
`filesDir/crash-reports/pending-<timestamp>-<pid>.txt`, then delegate to the
previous Android handler. Recording is independent of the old logging toggle;
no storage permission or network upload is needed. Reports include version,
device model, Android version, thread and exception stack (limited to 256 KiB).
At process start only the latest five reports are retained.

The next browser Activity shows the latest unacknowledged report. Copy puts the
complete report on the clipboard; Share sends the text and a `.txt` attachment
through the existing non-exported FileProvider with a temporary read grant.
Both buttons leave the dialog open. OK or Back acknowledges it with a sidecar
file; the report is not renamed or deleted, so existing share URIs keep working.

Native process aborts, OS process kills and crashes in a separate WebView renderer
do not go through Java's uncaught-exception handler. The new report dialog and
system share chooser were compiled and reviewed; they were not exercised on a
device in this task. Keep the release's R8 mapping file with the delivery files
to decode obfuscated stack traces.
