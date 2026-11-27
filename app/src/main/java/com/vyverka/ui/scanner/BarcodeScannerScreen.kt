package com.vyverka.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageProxy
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
            var singleStreak by remember { mutableStateOf(0) }
            var emptyStreak by remember { mutableStateOf(0) }
            var lastMultiAt by remember { mutableStateOf(0L) }
            var lastSingleValue by remember { mutableStateOf("") }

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
                    scanner.process(image)
                        .addOnSuccessListener { codes ->
                            val rawWidth = image.width.coerceAtLeast(1).toFloat()
                            val rawHeight = image.height.coerceAtLeast(1).toFloat()
                            val found = codes.mapNotNull { barcode ->
                                val value = barcode.rawValue?.trim()
                                val box = barcode.boundingBox
                                if (value.isNullOrEmpty() || box == null) null else Detection(
                                    value = value,
                                    left = box.left / rawWidth,
                                    top = box.top / rawHeight,
                                    right = box.right / rawWidth,
                                    bottom = box.bottom / rawHeight,
                                    imageWidth = rawWidth.toInt(),
                                    imageHeight = rawHeight.toInt(),
                                )
                            }
                            main.post {
                                when {
                                    found.isEmpty() -> {
                                        emptyStreak += 1
                                        singleStreak = 0
                                        // рамки держим ещё несколько кадров, чтобы не мигали
                                        if (emptyStreak > 6) detections = emptyList()
                                    }
                                    found.size == 1 -> {
                                        emptyStreak = 0
                                        val value = found.first().value
                                        if (value == lastSingleValue) {
                                            singleStreak += 1
                                        } else {
                                            lastSingleValue = value
                                            singleStreak = 1
                                        }
                                        detections = found
                                    }
                                    else -> {
                                        emptyStreak = 0
                                        singleStreak = 0
                                        lastMultiAt = System.currentTimeMillis()
                                        detections = found
                                    }
                                }
                            }
                        }
                        .addOnFailureListener {
                            main.post {
                                emptyStreak += 1
                                singleStreak = 0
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

            // Автовыбор только если единственный код держится стабильно
            // и рядом давно не было других кодов.
            val single = detections.singleOrNull()
            LaunchedEffect(single?.value, singleStreak, lastMultiAt) {
                val quietFor = System.currentTimeMillis() - lastMultiAt
                if (single != null && singleStreak >= 8 && quietFor > 1500) {
                    onCode(single.value)
                }
            }

            val imageWidth = detections.firstOrNull()?.imageWidth ?: 1
            val imageHeight = detections.firstOrNull()?.imageHeight ?: 1

            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = maxOf(size.width / imageWidth, size.height / imageHeight)
                val offsetX = (size.width - imageWidth * scale) / 2f
                val offsetY = (size.height - imageHeight * scale) / 2f

                detections.forEach { detection ->
                    val left = detection.left * imageWidth * scale + offsetX
                    val top = detection.top * imageHeight * scale + offsetY
                    val right = detection.right * imageWidth * scale + offsetX
                    val bottom = detection.bottom * imageHeight * scale + offsetY
                    drawRoundRect(
                        color = Color(0xFF38BDF8),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = Stroke(width = 6f),
                    )
                    drawRoundRect(
                        color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(detections, imageWidth, imageHeight) {
                        detectTapGestures { tap ->
                            val scale = maxOf(size.width / imageWidth.toFloat(), size.height / imageHeight.toFloat())
                            val offsetX = (size.width - imageWidth * scale) / 2f
                            val offsetY = (size.height - imageHeight * scale) / 2f
                            val hit = detections.firstOrNull { detection ->
                                val left = detection.left * imageWidth * scale + offsetX
                                val top = detection.top * imageHeight * scale + offsetY
                                val right = detection.right * imageWidth * scale + offsetX
                                val bottom = detection.bottom * imageHeight * scale + offsetY
                                val pad = 48f
                                tap.x in (left - pad)..(right + pad) && tap.y in (top - pad)..(bottom + pad)
                            }
                            if (hit != null) onCode(hit.value)
                        }
                    },
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(300.dp)
                    .border(3.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    if (detections.size > 1) {
                        "Видно ${detections.size} кода — нажми на нужный"
                    } else {
                        "Наведите камеру на штрихкод адреса"
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                )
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
