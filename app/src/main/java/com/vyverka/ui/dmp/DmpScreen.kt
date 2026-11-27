package com.vyverka.ui.dmp

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.vyverka.AppNavBar
import com.vyverka.data.DmpItem
import com.vyverka.data.DmpStore
import com.vyverka.data.dmpPhotoFile
import com.vyverka.ui.scanner.BarcodeScannerScreen
import kotlinx.coroutines.delay
import java.io.File
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.MoreVert

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DmpScreen(
    store: DmpStore,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    val context = LocalContext.current
    val items = store.items
    var query by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var captureAddress by remember { mutableStateOf<String?>(null) }
    var manualOpen by remember { mutableStateOf(false) }
    var photoItem by remember { mutableStateOf<DmpItem?>(null) }
    var clearOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    if (scanning) {
        BarcodeScannerScreen(
            onCode = { code ->
                scanning = false
                captureAddress = code.trim()
            },
            onBack = { scanning = false },
        )
        return
    }

    captureAddress?.let { address ->
        CaptureScreen(
            address = address,
            onClose = { captureAddress = null },
        ) { path ->
            if (path != null) {
                store.upsert(address, path)
            } else {
                Toast.makeText(context, "Фото не сохранено", Toast.LENGTH_SHORT).show()
            }
            captureAddress = null
        }
        return
    }

    val visible = items.filter {
        query.isBlank() ||
            it.address.contains(query.trim(), ignoreCase = true) ||
            it.code.contains(query.trim(), ignoreCase = true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("ДМП", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    Text("${items.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Ещё")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Сканировать адрес") },
                                leadingIcon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    scanning = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Ввести адрес вручную") },
                                leadingIcon = { Icon(Icons.Outlined.Keyboard, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    manualOpen = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Очистить данные") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    clearOpen = true
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { scanning = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null) },
                text = { Text("Сканировать и снять") },
            )
        },
        bottomBar = { AppNavBar(selected = tab, onSelect = onTab) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("Поиск по адресу") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            )
            Spacer(Modifier.height(8.dp))

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(
                            Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("ДМП пока нет", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Подойди к ДМП, сканируй адрес — откроется камера. Фото привяжется к адресу.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visible, key = { it.id }) { item ->
                        Surface(
                            onClick = { photoItem = item },
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Thumbnail(item.photoPath)
                                Spacer(Modifier.size(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.address,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        buildString {
                                            if (item.code.isNotBlank() && !item.code.equals(item.address, true)) {
                                                append("ШК ${item.code} · ")
                                            }
                                            append(if (item.photoPath != null) "фото привязано" else "фото нет")
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = {
                                    captureAddress = item.code.ifBlank { item.address }
                                }) {
                                    Icon(
                                        Icons.Outlined.PhotoCamera,
                                        contentDescription = "Переснять",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    Icons.Outlined.Photo,
                                    contentDescription = "Открыть фото",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    photoItem?.let { item ->
        Dialog(
            onDismissRequest = { photoItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { photoItem = null },
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = remember(item.photoPath) {
                    item.photoPath?.let { path ->
                        val file = File(path)
                        if (file.exists()) loadPhoto(path, 2048) else null
                    }
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = item.address,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                    )
                } else {
                    Text("Фото не найдено", color = Color.White)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        item.address,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                    )
                    if (item.code.isNotBlank() && !item.code.equals(item.address, true)) {
                        Text(
                            "ШК ${item.code}",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить ДМП?") },
            text = { Text("Удалятся все записи и фотографии — ${items.size} шт.") },
            confirmButton = {
                TextButton(onClick = {
                    val dir = File(context.filesDir, "dmp")
                    dir.listFiles()?.forEach { it.delete() }
                    store.clear()
                    clearOpen = false
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { clearOpen = false }) { Text("Отмена") }
            },
        )
    }

    if (manualOpen) {
        var manual by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manualOpen = false },
            title = { Text("Адрес ДМП") },
            text = {
                OutlinedTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    label = { Text("Адрес") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = manual.trim()
                    if (value.isNotEmpty()) {
                        manualOpen = false
                        captureAddress = value
                    }
                }) { Text("Снять фото") }
            },
            dismissButton = { TextButton(onClick = { manualOpen = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun Thumbnail(path: String?) {
    val bitmap = remember(path) {
        path?.let { p ->
            val file = File(p)
            if (file.exists()) loadPhoto(p, 256) else null
        }
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CaptureScreen(address: String, onClose: () -> Unit, onSaved: (String?) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember { LifecycleCameraController(context) }
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }

    BackHandler { onClose() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    this.controller = controller
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
        )

        LaunchedEffect(Unit) {
            controller.setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            controller.bindToLifecycle(lifecycleOwner)
            delay(900)
            ready = true
        }

        DisposableEffect(Unit) {
            onDispose { controller.unbind() }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад", tint = Color.White)
            }
            Text(address, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Сними ДМП так, чтобы было понятно, где оно", color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = {
                    if (busy || !ready) return@Surface
                    busy = true
                    val file = dmpPhotoFile(context, address)
                    val options = ImageCapture.OutputFileOptions.Builder(file).build()
                    runCatching {
                        controller.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    busy = false
                                    onSaved(file.absolutePath)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    busy = false
                                    Toast.makeText(context, "Не удалось снять фото", Toast.LENGTH_SHORT).show()
                                    onSaved(null)
                                }
                            },
                        )
                    }.onFailure {
                        busy = false
                        Toast.makeText(context, "Камера ещё запускается, попробуй секунду", Toast.LENGTH_SHORT).show()
                    }
                },
                color = if (ready) Color.White else Color.White.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = "Снять", tint = Color.Black, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}

/** Декодирование фото с ограничением размера — чтобы не съесть память. */
private fun decodeSampled(path: String, maxSize: Int): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxSize || bounds.outHeight / (sample * 2) >= maxSize) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, options)
}

/** Фото с учётом EXIF-поворота: иначе снимок открывается боком. */
private fun loadPhoto(path: String, maxSize: Int): android.graphics.Bitmap? {
    val bitmap = decodeSampled(path, maxSize) ?: return null
    val orientation = runCatching {
        android.media.ExifInterface(path).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION,
            android.media.ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(android.media.ExifInterface.ORIENTATION_NORMAL)

    val degrees = when (orientation) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return bitmap

    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return runCatching {
        android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
}