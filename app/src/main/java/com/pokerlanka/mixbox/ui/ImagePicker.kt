package com.pokerlanka.mixbox.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.pokerlanka.mixbox.image.decodeSampled
import java.io.File

data class PickedImage(val uri: Uri, val name: String)

private val readPermission =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

/** A D-pad friendly image browser. Android TV 9 often has no system file picker. */
@Composable
fun ImagePicker(title: String, onBack: () -> Unit, onPicked: suspend (Uri) -> Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)
    var granted by remember { mutableStateOf(ctx.checkSelfPermission(readPermission) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    // Ask by itself only the first time. After that the user asks with the "Allow access" row.
    LaunchedEffect(Unit) {
        val prefs = ctx.getSharedPreferences("picker", Context.MODE_PRIVATE)
        if (!granted && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            launcher.launch(readPermission)
        } else if (!granted) {
            asked = true
        }
    }

    val images by produceState<List<PickedImage>?>(null, granted) { value = withContext(Dispatchers.IO) { listImages(ctx) } }
    val thumbs = remember { LruCache<Uri, ImageBitmap>(60) }
    val first = remember { FocusRequester() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Pal.bg.copy(alpha = 0.9f)).padding(horizontal = 48.dp, vertical = 27.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
        val hint = when {
            busy -> "Saving…"
            error != null -> error!!
            !granted && asked -> "Storage permission is off. Only images in the app's own folder are shown."
            else -> "Pictures and Download folders. Copy images there with a USB drive or an app like Send Files to TV."
        }
        Text(hint, fontSize = 15.sp, color = Pal.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        if (!granted && asked) {
            MenuRow(Modifier.width(520.dp).padding(bottom = 16.dp), onClick = { launcher.launch(readPermission) }, compact = true) {
                RowText("Allow access to Pictures and Download")
            }
        }
        val list = images
        when {
            list == null -> Text("Looking for images…", fontSize = 18.sp, color = Pal.textDim)
            list.isEmpty() -> Text("No images found.", fontSize = 18.sp, color = Pal.textDim)
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(12.dp),
            ) {
                itemsIndexed(list, key = { _, it -> it.uri.toString() }) { i, img ->
                    Thumb(
                        img = img,
                        cache = thumbs,
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                        onClick = {
                            if (!busy) scope.launch {
                                busy = true
                                val ok = onPicked(img.uri)
                                busy = false
                                if (ok) onBack() else error = "Could not read that image. Try another one."
                            }
                        },
                    )
                }
            }
        }
    }
    LaunchedEffect(images) { if (!images.isNullOrEmpty()) runCatching { first.requestFocus() } }
}

@Composable
private fun Thumb(img: PickedImage, cache: LruCache<Uri, ImageBitmap>, modifier: Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState(cache.get(img.uri), img.uri) {
        if (value == null) value = withContext(Dispatchers.IO) {
            decodeSampled(ctx, img.uri, 320, 180)?.asImageBitmap()?.also { cache.put(img.uri, it) }
        }
    }
    Column(Modifier.width(200.dp)) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().aspectRatio(16f / 9f),
            shape = ClickableSurfaceDefaults.shape(CardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, LocalAccent.current), shape = CardShape)),
            colors = ClickableSurfaceDefaults.colors(containerColor = Pal.surfaceHi, focusedContainerColor = Pal.surfaceHi),
        ) {
            bmp?.let { Image(it, contentDescription = img.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                ?: Box(Modifier.fillMaxSize())
        }
        Text(img.name, fontSize = 13.sp, color = Pal.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    }
}

private val imageExt = setOf("jpg", "jpeg", "png", "webp")

private fun listImages(ctx: Context): List<PickedImage> {
    val out = LinkedHashMap<String, PickedImage>()
    if (ctx.checkSelfPermission(readPermission) == PackageManager.PERMISSION_GRANTED) {
        runCatching {
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATA)
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { c ->
                while (c.moveToNext() && out.size < 400) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val name = c.getString(1) ?: "image"
                    val path = c.getString(2) ?: uri.toString()
                    out[path] = PickedImage(uri, name)
                }
            }
        }
        // Files the media scanner has not indexed yet.
        @Suppress("DEPRECATION")
        listOf(Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_DOWNLOADS)
            .map { Environment.getExternalStoragePublicDirectory(it) }
            .forEach { scan(it, out) }
    }
    ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES)?.let { scan(it, out) }
    return out.values.toList()
}

private fun scan(dir: File, out: MutableMap<String, PickedImage>) {
    runCatching {
        dir.walkTopDown().maxDepth(3)
            .filter { it.isFile && it.extension.lowercase() in imageExt }
            .take(400)
            .forEach { out.putIfAbsent(it.path, PickedImage(Uri.fromFile(it), it.name)) }
    }
}
