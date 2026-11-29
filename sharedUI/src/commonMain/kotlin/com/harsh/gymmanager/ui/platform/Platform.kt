package com.harsh.gymmanager.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/** Runs [onBack] instead of leaving the screen when the system back gesture fires and [enabled] is true. */
@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * Returns a function that opens the system file picker for a CSV or text file and calls
 * [onPicked] with its name and text, or null text if it couldn't be read.
 */
@Composable
expect fun rememberTextFilePicker(onPicked: (name: String, text: String?) -> Unit): () -> Unit

/**
 * Returns a function that asks where to save a file called fileName holding bytes, then writes
 * it; [mimeType] is its type, e.g. application/json; [onDone] says whether it was saved (false
 * if the person backed out).
 */
@Composable
expect fun rememberFileSaver(mimeType: String, onDone: (saved: Boolean) -> Unit): (fileName: String, bytes: ByteArray) -> Unit

/**
 * Returns a function that opens the photo picker and saves the chosen image as a square logo
 * in app storage, calling [onPicked] with its path, or null if it couldn't be used.
 */
@Composable
expect fun rememberLogoPicker(onPicked: (path: String?) -> Unit): () -> Unit

/** Overrides the language used for string resources; a null tag follows the phone. */
expect object LocalAppLocale {
    @Composable
    infix fun provides(tag: String?): ProvidedValue<*>
}

/**
 * True where string resources only pick up a new language when the UI is rebuilt (iOS).
 * Android re-reads them in place, so it keeps the current screen when the language changes.
 */
expect val rebuildUiOnLanguageChange: Boolean

/** The version people see, e.g. "1.0.0": versionName on Android, CFBundleShortVersionString on iOS. */
@Composable
expect fun appVersion(): String

/** Whether this is a debug build (run from Android Studio or Xcode), not one people install from a store. */
@Composable
expect fun isDebugBuild(): Boolean

/** Whether the daily WhatsApp reminders can go out at their time with the app closed (Android), or only once it's opened (iOS). */
expect val sendsRemindersInBackground: Boolean

/**
 * Makes the status and navigation bar icons readable on the app's own light or dark background.
 * [darkStatusBar] is for a screen whose top is dark even in the light theme, like sign-in's clay hero.
 */
@Composable
expect fun SystemBarsFor(darkTheme: Boolean, darkStatusBar: Boolean = darkTheme)

/**
 * Returns a function that asks to show notifications, then calls [onResult] with whether they are
 * allowed. Where they're already allowed it reports true without asking.
 */
@Composable
expect fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): () -> Unit
