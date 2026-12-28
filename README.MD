# DotsProgressIndicator Widget

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/dotsprogressindicator?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/dotsprogressindicator)

An indeterminate progress indicator of bouncing dots, for Jetpack Compose and for XML layouts.

![Dots in different sizes and colors, hidden and shown again](docs/demo.gif)

- As many dots as you want, in your own colors, in a set size or as large as fits.
- Waits a moment before it shows or hides, so that it does not flicker when the work is done quickly.
- Draws nothing while it cannot be seen, and stops completely while it is hidden or the app is in the
  background.
- Works on Android 6.0 (API 23) and later.

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:dotsprogressindicator-compose:2.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:dotsprogressindicator:2.0.1")
}
```

You do not need to `exclude` anything. The library for XML layouts only needs the Kotlin standard
library, the one for Compose also needs Compose UI. Neither is part of these libraries, they are
only listed as dependencies. Gradle adds a single copy of each to your app, in the newest version
that anything in the app asks for.

## Compose

```kotlin
DotsProgressIndicator(
    isVisible = isLoading,
    dotCount = 4,
    dotSize = 20.dp,
    spacing = 2.dp,
    colors = listOf(Color.Red, Color.Blue, Color.Green, Color.Yellow),
)
```

| Parameter | | Default |
| --- | --- | --- |
| `isVisible` | whether to show the dots. Hidden dots take up no space | `true` |
| `visibilityChangeDelay` | how long to wait when `isVisible` changes, in milliseconds | `1000` |
| `dotCount` | the number of dots | `3` |
| `dotSize` | the diameter of a dot | as large as fits in the width |
| `spacing` | the space between two dots | `4.dp` |
| `colors` | repeated if there are more dots | red, blue, green |

The first value of `isVisible` takes effect at once. In UI tests the dots only move while
`mainClock.autoAdvance` is `false`, like any endless animation.

## XML

```xml
<com.alimuzaffar.lib.widgets.DotsProgressIndicator
    android:id="@+id/progress"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    app:dotColors="@array/dots"
    app:dotsDiameter="20dp"
    app:dotsMode="setSize"
    app:dotsSpacing="2dp"
    app:numberOfDots="4" />
```

| Attribute | | Default |
| --- | --- | --- |
| `dotsMode` | `bestFit` for dots as large as fits in the width, `setSize` for dots of `dotsDiameter` | `bestFit` |
| `dotsDiameter` | the diameter of a dot, needed for `setSize` | `0dp` |
| `dotsSpacing` | the space between two dots | `4dp` |
| `numberOfDots` | | `3` |
| `dotColors` | an array of colors, repeated if there are more dots | red, blue, green |
| `visibilityChangeDelay` | how long `setVisibility` waits, in milliseconds | `1000` |

The colors are an array resource:

```xml
<array name="dots">
    <item>#3F51B5</item>
    <item>@color/teal</item>
</array>
```

The dots bounce whenever the view is visible, there is nothing to start or stop:

```kotlin
progress.visibility = View.VISIBLE
load { progress.visibility = View.GONE }
```

## Good to know

- `setVisibility` waits for `visibilityChangeDelay`. If it is set back before that, nothing happens.
  Until then `getVisibility` returns the current visibility, not the one you asked for.
  `android:visibility` in the layout takes effect at once.
- With `wrap_content` and `bestFit` all dots together are 50dp wide. The height is that of two dots,
  because a dot jumps as high as it is large.
- When animations are turned off in the system settings, the dots are shown still.
- Screen readers announce a progress bar. Set a `contentDescription` to say what is loading.
- In right to left languages the first dot is on the right.

## Upgrading from 1.x

- The library is now `com.alimuzaffar.lib:dotsprogressindicator`. In layouts and imports, replace the
  old package name of `DotsProgressIndicator` with `com.alimuzaffar.lib.widgets`.
- The minimum is now API 23, it was 15. AppCompat is no longer needed.
- `dotsSpacing` is the size you ask for. With `setSize` it was multiplied by the density of the
  screen once more, so that `2dp` looked like `6dp` on many phones. Set a larger value to keep the
  old look. The default spacing with `setSize` had the same problem.
- `dotsSpacing` also works with `bestFit`, where it was ignored.
- Padding is added to the size of the view if that is `wrap_content`. It used to make the dots
  smaller, and vertical padding cut them off.
- A fixed width with `setSize` and a fixed height are respected, with the dots in the center. The
  view used to ignore them.
- Fewer colors than dots are repeated, as documented. The app used to crash or show other colors.
- Asking for the same visibility again does not start the delay again.
- A change that is still waiting is made when the view is detached, it used to be lost. A view that
  is not attached yet is hidden at once, and the delay for showing it starts when it is attached.
- `setVisibility` must be called on the main thread, as for any view.
- `setup` and `visibilityHandler` are no longer public.
- The library no longer adds `app_name`, the array `dotColors`, colors such as `red` and other
  resources to your app. If you used them, define them yourself.

## Building

`./gradlew :app:installDebug` installs the demo app, which shows the Compose and the XML version.

`./gradlew test` also saves pictures of the widgets to `build/frames` in each module.
`./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

## More widgets

These share a Maven group and can be used together in one app.

- [AnimatedEditText](https://github.com/alphamu/AnimatedEditText): text fields that animate the text as you type.
- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [TickTock](https://github.com/alphamu/android-widget-ticktock): a ring that counts down or up.
- [FanMenu](https://github.com/alphamu/android-widget-fanmenu): a menu that opens like a fan.
- [ConnectPattern](https://github.com/alphamu/android-widget-connectpattern): dots to connect, like a lock screen pattern.
- [FrostedBackgroundView](https://github.com/alphamu/android-frosted-background-view): views with a frosted background.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
