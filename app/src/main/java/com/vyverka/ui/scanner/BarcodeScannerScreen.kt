package com.vyverka.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerScreen(
    onCode: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }
    LaunchedEffect(Unit) { if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA) }

    var torch by remember { mutableStateOf(false) }
    val controller = remember { LifecycleCameraController(context) }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        TopAppBar(
            title = { Text("Сканер адреса", fontWeight = FontWeight.SemiBold) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Black,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                }
            },
            actions = {
                IconButton(onClick = { torch = !torch }) {
                    Icon(if (torch) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, contentDescription = "Фонарик")
                }
            },
        )

        if (!granted) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Нужен доступ к камере", color = Color.White, modifier = Modifier.padding(horizontal = 32.dp))
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Разрешить") }
                }
            }
            return@Column
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        this.controller = controller
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                },
            )

            LaunchedEffect(controller) {
                controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                // Одинаковое соотношение сторон у превью и анализа — иначе рамки
                // считаются по другому кадру и «уезжают».
                val selector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .build()
                controller.setPreviewResolutionSelector(selector)
                controller.setImageAnalysisResolutionSelector(selector)
                controller.bindToLifecycle(lifecycleOwner)
            }
            LaunchedEffect(torch) { controller.enableTorch(torch) }

            val scanner = remember {
                BarcodeScanning.getClient(
                    BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(
                            Barcode.FORMAT_CODE_128,
                            Barcode.FORMAT_CODE_39,
                            Barcode.FORMAT_EAN_13,
                            Barcode.FORMAT_EAN_8,
                            Barcode.FORMAT_QR_CODE,
                            Barcode.FORMAT_ITF,
                        )
                        .build()
                )
            }

            var detections by remember { mutableStateOf<List<Detection>>(emptyList()) }
            var emptyStreak by remember { mutableStateOf(0) }

            DisposableEffect(controller) {
                val executor = Executors.newSingleThreadExecutor()
                val main = Handler(Looper.getMainLooper())
                controller.setImageAnalysisAnalyzer(executor) { imageProxy: ImageProxy ->
                    val media = imageProxy.image
                    if (media == null) {
                        imageProxy.close()
                        return@setImageAnalysisAnalyzer
                    }
                    val rotation = imageProxy.imageInfo.rotationDegrees
                    val image = InputImage.fromMediaImage(media, rotation)
                    // Координаты рамок ML Kit отдаёт уже в повёрнутом изображении.
                    val rotated = rotation % 180 != 0
                    val frameWidth = (if (rotated) image.height else image.width).coerceAtLeast(1).toFloat()
                    val frameHeight = (if (rotated) image.width else image.height).coerceAtLeast(1).toFloat()
                    scanner.process(image)
                        .addOnSuccessListener { codes ->
                            val found = codes.mapNotNull { barcode ->
                                val value = barcode.rawValue?.trim()
                                val box = barcode.boundingBox
                                if (value.isNullOrEmpty() || box == null) null else Detection(
                                    value = value,
                                    left = box.left / frameWidth,
                                    top = box.top / frameHeight,
                                    right = box.right / frameWidth,
                                    bottom = box.bottom / frameHeight,
                                    imageWidth = frameWidth.toInt(),
                                    imageHeight = frameHeight.toInt(),
                                )
                            }
                            main.post {
                                if (found.isEmpty()) {
                                    emptyStreak += 1
                                    // рамки держим ещё несколько кадров, чтобы не мигали
                                    if (emptyStreak > 6) detections = emptyList()
                                } else {
                                    emptyStreak = 0
                                    detections = found
                                }
                            }
                        }
                        .addOnFailureListener {
                            main.post {
                                emptyStreak += 1
                                if (emptyStreak > 6) detections = emptyList()
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                }
                onDispose {
                    controller.clearImageAnalysisAnalyzer()
                    executor.shutdown()
                    scanner.close()
                }
            }

            // Из всех найденных кодов берём тот, что ближе к центру экрана.
            val candidate = remember(detections) {
                detections.minByOrNull { detection ->
                    val cx = (detection.left + detection.right) / 2f
                    val cy = (detection.top + detection.bottom) / 2f
                    (cx - 0.5f) * (cx - 0.5f) + (cy - 0.5f) * (cy - 0.5f)
                }
            }

            val imageWidth = candidate?.imageWidth ?: 1
            val imageHeight = candidate?.imageHeight ?: 1

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (candidate != null) {
                    val scale = maxOf(size.width / imageWidth, size.height / imageHeight)
                    val offsetX = (size.width - imageWidth * scale) / 2f
                    val offsetY = (size.height - imageHeight * scale) / 2f
                    val left = candidate.left * imageWidth * scale + offsetX
                    val top = candidate.top * imageHeight * scale + offsetY
                    val right = candidate.right * imageWidth * scale + offsetX
                    val bottom = candidate.bottom * imageHeight * scale + offsetY
                    drawRoundRect(
                        color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    drawRoundRect(
                        color = Color(0xFF38BDF8),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 8f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(candidate?.value) {
                        detectTapGestures {
                            candidate?.let { onCode(it.value) }
                        }
                    },
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(300.dp)
                    .border(2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp)),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (candidate != null) {
                    Text(
                        "Код: ${candidate.value}",
                        color = Color(0xFF38BDF8),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "Нажми в любом месте — откроется адрес",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                } else {
                    Text(
                        "Наведи камеру так, чтобы штрихкод попал в рамку",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

data class Detection(
    val value: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val imageWidth: Int,
    val imageHeight: Int,
)
