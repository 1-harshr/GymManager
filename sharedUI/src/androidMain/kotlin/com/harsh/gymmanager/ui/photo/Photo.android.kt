package com.harsh.gymmanager.ui.photo

import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymIconButton
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

@Composable
actual fun MemberPhoto(path: String, contentDescription: String?, modifier: Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
    }
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MyGymTheme.colors.surfaceSunken))
    }
}

@Composable
actual fun PhotoCapture(source: PhotoSource, onPhotoTaken: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val close by rememberUpdatedState(onClose)
    // The photo waiting for "Use this photo?", and whether it came from the phone's photos.
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var fromGallery by rememberSaveable { mutableStateOf(false) }
    var pickFailed by remember { mutableStateOf(false) }
    var pickerOpened by rememberSaveable { mutableStateOf(false) }
    // The system Photo Picker needs no storage permission.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) {
            // Cancelling the first pick leaves; cancelling "Choose another" keeps the current photo.
            if (source == PhotoSource.Gallery && photo == null && !pickFailed) close()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { saveGalleryPhoto(context, uri) }.getOrNull() }
            pickFailed = path == null
            if (path != null) {
                photo?.let { File(it).delete() }
                photo = path
                fromGallery = true
            }
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(Unit) {
        if (source == PhotoSource.Gallery && !pickerOpened) {
            pickerOpened = true
            pick()
        }
    }
    BackHandler(onBack = onClose)

    val current = photo
    when {
        current != null -> PhotoReview(
            path = current,
            againLabel = stringResource(if (fromGallery) Res.string.choose_another else Res.string.retake),
            onUse = { onPhotoTaken(current) },
            onAgain = {
                if (fromGallery) {
                    pick()
                } else {
                    File(current).delete()
                    photo = null
                }
            },
            onClose = onClose,
            message = if (pickFailed) stringResource(Res.string.photo_pick_failed) else null,
        )
        source == PhotoSource.Gallery -> PhotoPickWaiting(pickFailed, onPick = pick, onClose = onClose)
        else -> CameraWithPermission(
            onPhotoTaken = {
                photo = it
                fromGallery = false
                pickFailed = false
            },
            onPickFromGallery = pick,
            pickFailed = pickFailed,
            onClose = onClose,
        )
    }
}

@Composable
private fun CameraWithPermission(onPhotoTaken: (String) -> Unit, onPickFromGallery: () -> Unit, pickFailed: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            granted -> CameraScreen(onPhotoTaken, onPickFromGallery, pickFailed, onClose)
            asked -> PermissionNeeded(onRetry = { launcher.launch(Manifest.permission.CAMERA) }, onPickFromGallery = onPickFromGallery, onClose = onClose)
        }
    }
}

private fun hasCameraPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
private fun PermissionNeeded(onRetry: () -> Unit, onPickFromGallery: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(MyGymSpace.xl),
        verticalArrangement = Arrangement.spacedBy(MyGymSpace.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.camera_off_title), style = MyGymTheme.typography.title, color = Color.White)
        Text(
            stringResource(Res.string.camera_off_body),
            style = MyGymTheme.typography.body,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
        MyGymButton(stringResource(Res.string.allow_camera), onRetry, Modifier.fillMaxWidth())
        // Picking from the phone's photos needs no camera permission.
        MyGymButton(stringResource(Res.string.choose_from_photos), onPickFromGallery, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, icon = MyGymIcons.Image)
        MyGymButton(stringResource(Res.string.not_now), onClose, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
    }
}

@Composable
private fun CameraScreen(onPhotoTaken: (String) -> Unit, onPickFromGallery: () -> Unit, pickFailed: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var lens by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val shutterLabel = stringResource(Res.string.take_picture)
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    LaunchedEffect(lens) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surfaceRequest = it } }
        val selector = CameraSelector.Builder().requireLensFacing(lens).build()
        provider.unbindAll()
        try {
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            // This phone has no camera facing that way; fall back to the other one.
            lens = if (lens == CameraSelector.LENS_FACING_FRONT) CameraSelector.LENS_FACING_BACK else CameraSelector.LENS_FACING_FRONT
        } finally {
            provider.unbindAll()
        }
    }

    PhotoScreen(
        title = stringResource(Res.string.member_photo),
        onClose = onClose,
        message = when {
            failed -> stringResource(Res.string.photo_failed)
            pickFailed -> stringResource(Res.string.photo_pick_failed)
            else -> null
        },
        frame = { surfaceRequest?.let { CameraXViewfinder(surfaceRequest = it, modifier = Modifier.fillMaxSize()) } },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = MyGymSpace.xl, vertical = MyGymSpace.xl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MyGymIconButton(
                MyGymIcons.Image, stringResource(Res.string.choose_from_photos),
                onClick = onPickFromGallery,
                size = 48.dp, container = Color.White.copy(alpha = 0.16f), content = Color.White,
            )
            Surface(
                onClick = {
                    if (busy) return@Surface
                    busy = true
                    failed = false
                    takePhoto(context, imageCapture, mirror = lens == CameraSelector.LENS_FACING_FRONT) { result ->
                        scope.launch {
                            busy = false
                            result.onSuccess(onPhotoTaken).onFailure { failed = true }
                        }
                    }
                },
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier
                    .size(76.dp)
                    .border(4.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .padding(6.dp)
                    .semantics { contentDescription = shutterLabel },
            ) {}
            MyGymIconButton(
                MyGymIcons.SwitchCamera, stringResource(Res.string.switch_camera),
                onClick = { lens = if (lens == CameraSelector.LENS_FACING_FRONT) CameraSelector.LENS_FACING_BACK else CameraSelector.LENS_FACING_FRONT },
                size = 48.dp, container = Color.White.copy(alpha = 0.16f), content = Color.White,
            )
        }
    }
}

/** Captures a frame, then rotates, mirrors and shrinks it before saving, so files stay small and upright. */
private fun takePhoto(context: Context, imageCapture: ImageCapture, mirror: Boolean, done: (Result<String>) -> Unit) {
    imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rotation = image.imageInfo.rotationDegrees
                val bitmap = image.toBitmap()
                image.close()
                Thread {
                    done(runCatching { savePhoto(context, bitmap, rotation, mirror) })
                }.start()
            }

            override fun onError(exception: ImageCaptureException) = done(Result.failure(exception))
        },
    )
}

private const val MAX_PHOTO_SIDE = 720

private fun savePhoto(context: Context, source: Bitmap, rotation: Int, mirror: Boolean): String {
    val side = minOf(source.width, source.height)
    val scale = MAX_PHOTO_SIDE.toFloat() / max(side, 1)
    val matrix = Matrix().apply {
        postRotate(rotation.toFloat())
        if (mirror) postScale(-1f, 1f)
        if (scale < 1f) postScale(scale, scale)
    }
    // Crop the centre square first: the app only ever shows photos as circles.
    val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side, matrix, true)
    val dir = File(context.filesDir, "photos").apply { mkdirs() }
    val file = File(dir, "member-${System.currentTimeMillis()}.jpg")
    file.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    return file.absolutePath
}

/**
 * Saves a photo picked from the phone's photos the same way as a camera photo: upright, centre
 * square, at most [MAX_PHOTO_SIDE] px, JPEG, in the same folder. Big photos are decoded at about
 * twice that size first so memory stays small.
 */
private fun saveGalleryPhoto(context: Context, uri: Uri): String {
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder applies the EXIF rotation itself.
        val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val shortest = minOf(info.size.width, info.size.height)
            if (shortest > MAX_PHOTO_SIDE * 2) {
                val scale = MAX_PHOTO_SIDE * 2f / shortest
                decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            }
        }
        return savePhoto(context, decoded, rotation = 0, mirror = false)
    }
    val rotation = resolver.openInputStream(uri)!!.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PHOTO_SIDE * 2) sample *= 2
    val decoded = resolver.openInputStream(uri)!!.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Not an image")
    return savePhoto(context, decoded, rotation, mirror = false)
}
