package com.harsh.gymmanager.ui.photo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymIconButton
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Shows a member photo stored in app storage at [path]. */
@Composable
expect fun MemberPhoto(path: String, contentDescription: String?, modifier: Modifier = Modifier)

/** Where a new member photo comes from. */
enum class PhotoSource { Camera, Gallery }

/**
 * Full-screen flow that gets a member photo from the camera or the phone's photos, shows it for
 * a "Use this photo?" check, and hands back the saved file's path. Both sources save the same
 * small square JPEG.
 */
@Composable
expect fun PhotoCapture(source: PhotoSource, onPhotoTaken: (String) -> Unit, onClose: () -> Unit)

/**
 * The black full-screen layout shared by the camera and the photo check: a close button and
 * title, a square [frame] (photos show as circles everywhere in the app), an optional [message],
 * and [actions] at the bottom.
 */
@Composable
internal fun PhotoScreen(
    title: String,
    onClose: () -> Unit,
    message: String? = null,
    frame: @Composable BoxScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(MyGymSpace.gutter), verticalAlignment = Alignment.CenterVertically) {
            MyGymIconButton(MyGymIcons.X, stringResource(Res.string.close_camera), onClose, container = Color.White.copy(alpha = 0.16f), content = Color.White)
            Spacer(Modifier.weight(1f))
            Text(title, style = MyGymTheme.typography.title, color = Color.White)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(44.dp))
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = MyGymSpace.gutter).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(Color(0xFF1A1A1A)),
            contentAlignment = Alignment.Center,
            content = frame,
        )
        if (message != null) {
            Text(message, Modifier.fillMaxWidth().padding(MyGymSpace.lg), style = MyGymTheme.typography.body, color = Color.White, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        Column(content = actions)
    }
}

/**
 * The "Use this photo?" check for a saved photo at [path]. [againLabel] is "Retake" for a camera
 * photo and "Choose another" for one from the phone's photos.
 */
@Composable
internal fun PhotoReview(
    path: String,
    againLabel: String,
    onUse: () -> Unit,
    onAgain: () -> Unit,
    onClose: () -> Unit,
    message: String? = null,
) {
    PhotoScreen(
        title = stringResource(Res.string.use_this_photo),
        onClose = onClose,
        message = message,
        frame = { MemberPhoto(path, stringResource(Res.string.captured_photo), Modifier.fillMaxSize()) },
    ) {
        Column(Modifier.fillMaxWidth().padding(MyGymSpace.gutter), verticalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
            MyGymButton(stringResource(Res.string.use_photo), onUse, Modifier.fillMaxWidth())
            MyGymButton(againLabel, onAgain, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
    }
}

/**
 * Shown behind the system photo picker, and again if a picked photo couldn't be opened, so there
 * is always a way to pick again or leave.
 */
@Composable
internal fun PhotoPickWaiting(failed: Boolean, onPick: () -> Unit, onClose: () -> Unit) {
    PhotoScreen(
        title = stringResource(Res.string.member_photo),
        onClose = onClose,
        message = if (failed) stringResource(Res.string.photo_pick_failed) else null,
        frame = {},
    ) {
        Column(Modifier.fillMaxWidth().padding(MyGymSpace.gutter)) {
            MyGymButton(stringResource(Res.string.choose_from_photos), onPick, Modifier.fillMaxWidth(), icon = MyGymIcons.Image)
        }
    }
}
