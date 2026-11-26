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
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.vyverka.AppNavBar
import com.vyverka.data.DmpItem
import com.vyverka.data.dmpPhotoFile
import com.vyverka.ui.scanner.BarcodeScannerScreen
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DmpScreen(
    items: SnapshotStateList<DmpItem>,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var captureTarget by remember { mutableStateOf<DmpItem?>(null) }

    if (scanning) {
        BarcodeScannerScreen(
            onCode = { code ->
                scanning = false
                val found = items.firstOrNull { it.address.equals(code, ignoreCase = true) || it.address.endsWith(code) }
                if (found != null) {
                    captureTarget = found
                } else {
                    Toast.makeText(context, "Адрес не найден: $code", Toast.LENGTH_SHORT).show()
                }
            },
            onBack = { scanning = false },
        )
        return
    }

    captureTarget?.let { item ->
        CaptureScreen(
            item = item,
            onClose = { captureTarget = null },
        ) { path ->
            if (path != null) {
                val index = items.indexOfFirst { it.id == item.id }
                if (index >= 0) items[index] = items[index].copy(photoPath = path)
            }
            captureTarget = null
        }
        return
    }

    val visible = items.filter { query.isBlank() || it.address.contains(query.trim(), ignoreCase = true) }
    val withPhoto = items.count { it.photoPath != null }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("ДМП", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    Text("$withPhoto / ${items.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { scanning = true }) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Сканировать адрес")
                    }
                },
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
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visible, key = { it.id }) { item ->
                    Surface(
                        onClick = { captureTarget = item },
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
                                    if (item.photoPath != null) "фото привязано" else "нет фото — нажми, чтобы снять",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(path: String?) {
    val bitmap = remember(path) {
        path?.let { p ->
            val file = File(p)
            if (file.exists()) BitmapFactory.decodeFile(p) else null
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
private fun CaptureScreen(item: DmpItem, onClose: () -> Unit, onSaved: (String?) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember { LifecycleCameraController(context) }
    var busy by remember { mutableStateOf(false) }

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
            Text(
                item.address,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
            )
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
                    if (busy) return@Surface
                    busy = true
                    val file = dmpPhotoFile(context, item.id)
                    val options = ImageCapture.OutputFileOptions.Builder(file).build()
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
                },
                color = Color.White,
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
