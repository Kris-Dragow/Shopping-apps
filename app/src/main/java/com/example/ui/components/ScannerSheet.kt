package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ComparisonEngine
import com.example.model.CatalogProduct
import com.example.model.ReceiptScanResult
import com.example.ui.theme.LocalNeoColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

enum class ScannerMode(val label: String) {
    BARCODE("Código de barras"),
    RECEIPT("Ticket con Gemini IA")
}

@Composable
fun ScannerSheetContent(
    isScanningReceipt: Boolean,
    lastReceiptScan: ReceiptScanResult?,
    onBarcodeScannedAdd: (String) -> CatalogProduct,
    onAnalyzeReceiptBitmap: (Bitmap) -> Unit,
    onAddProduct: (CatalogProduct) -> Unit,
    onAddAllReceiptProducts: (List<CatalogProduct>) -> Unit,
    onClearReceiptResult: () -> Unit
) {
    val context = LocalContext.current
    val neo = LocalNeoColors.current
    var mode by remember { mutableStateOf(ScannerMode.BARCODE) }
    var manualBarcode by remember { mutableStateOf("") }
    var lastMatchedProduct by remember { mutableStateOf<CatalogProduct?>(null) }
    var lastDetectedCode by remember { mutableStateOf<String?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val takeReceiptPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onAnalyzeReceiptBitmap(bitmap)
        }
    }

    val cameraForReceiptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            takeReceiptPhotoLauncher.launch(null)
        }
    }

    // Zero-permission Android Photo Picker for selecting receipt photos
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                onAnalyzeReceiptBitmap(bmp)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "ESCÁNER NEOCART",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScannerMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    leadingIcon = {
                        Icon(
                            imageVector = if (m == ScannerMode.BARCODE) Icons.Filled.QrCodeScanner else Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(m.label) },
                    modifier = Modifier.testTag("scanner_mode_${m.name.lowercase()}")
                )
            }
        }

        if (mode == ScannerMode.BARCODE) {
            if (hasCameraPermission) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, neo.neonBlue.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Box {
                        BarcodeCameraPreview(
                            onCodeDetected = { code ->
                                if (code != lastDetectedCode) {
                                    lastDetectedCode = code
                                    manualBarcode = code
                                    lastMatchedProduct = onBarcodeScannedAdd(code)
                                }
                            },
                            modifier = Modifier.matchParentSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "Apunta al código de barras EAN / UPC",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                NeonHudCard(glowColor = neo.neonBlue, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Activa la cámara para escanear códigos de barras en vivo",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "También puedes escribir el código o elegir un ejemplo rápido debajo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = neo.hudMutedText
                        )
                        Button(
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.testTag("request_camera_permission_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Permitir cámara")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = manualBarcode,
                    onValueChange = { manualBarcode = it.filter { ch -> ch.isDigit() }.take(20) },
                    label = { Text("Código EAN-13 / UPC") },
                    placeholder = { Text("Ej. 7501055300075") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (manualBarcode.isNotBlank()) {
                                lastMatchedProduct = onBarcodeScannedAdd(manualBarcode)
                            }
                        }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_barcode_input")
                )
                Button(
                    onClick = {
                        if (manualBarcode.isNotBlank()) {
                            lastMatchedProduct = onBarcodeScannedAdd(manualBarcode)
                        }
                    },
                    enabled = manualBarcode.isNotBlank(),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("lookup_barcode_button")
                ) {
                    Text("Buscar")
                }
            }

            // Quick test barcodes for convenience
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "7501055300075" to "Coca-Cola 3L",
                    "7501039120214" to "Nutrioli (Bug)",
                    "7500435108416" to "Ariel (Bug)",
                    "8076800195057" to "Barilla (HEB Bug)"
                ).forEach { (code, label) ->
                    AssistChip(
                        onClick = {
                            manualBarcode = code
                            lastMatchedProduct = onBarcodeScannedAdd(code)
                        },
                        label = { Text(label) }
                    )
                }
            }

            lastMatchedProduct?.let { matched ->
                val minPair = matched.minPricePair()
                NeonHudCard(glowColor = neo.neonGreen, isHighlighted = true, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "DETECTADO Y AGREGADO AL CARRITO",
                            style = MaterialTheme.typography.labelSmall,
                            color = neo.neonGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(matched.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Mejor precio: ${minPair.first.displayName} ${ComparisonEngine.formatMxn(minPair.second)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = neo.neonGreen
                        )
                    }
                }
            }
        } else {
            // Receipt scanning mode via Photo Picker (zero storage permission) or Camera + Gemini Vision
            NeonHudCard(glowColor = neo.neonBlue, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Sube o toma foto a tu ticket de súper",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Gemini IA extraerá los productos y comparará si pudiste ahorrar en Alsuper, Walmart, Chedraui, Soriana, HEB, Costco o Bodega Aurrera.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neo.hudMutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isScanningReceipt,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_receipt_photo_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galería")
                        }
                        OutlinedButton(
                            onClick = {
                                if (hasCameraPermission) {
                                    takeReceiptPhotoLauncher.launch(null)
                                } else {
                                    cameraForReceiptLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !isScanningReceipt,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_receipt_photo_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cámara")
                        }
                    }
                }
            }

            if (isScanningReceipt) {
                NeonHudCard(glowColor = neo.neonBlue, pulseGlow = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = neo.neonBlue)
                        Text("Analizando ticket con Gemini Vision...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            lastReceiptScan?.let { result ->
                NeonHudCard(glowColor = neo.neonGreen, isHighlighted = true, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ticket: ${result.storeDetected}",
                                style = MaterialTheme.typography.titleMedium,
                                color = neo.neonGreen
                            )
                            if (result.totalTicketAmount > 0.0) {
                                Text(
                                    text = ComparisonEngine.formatMxn(result.totalTicketAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(result.summaryNote, style = MaterialTheme.typography.bodyMedium, color = neo.hudMutedText)

                        result.products.forEach { prod ->
                            val bestPair = prod.minPricePair()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = neo.hudCard,
                                border = BorderStroke(1.dp, neo.hudBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Mejor hoy: ${bestPair.first.displayName} ${ComparisonEngine.formatMxn(bestPair.second)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = neo.neonGreen
                                        )
                                    }
                                    Button(
                                        onClick = { onAddProduct(prod) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Agregar", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        if (result.products.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onAddAllReceiptProducts(result.products) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = neo.neonGreen,
                                        contentColor = if (neo.isDark) Color(0xFF070B14) else Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Agregar todos (${result.products.size})", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onClearReceiptResult) {
                                    Text("Limpiar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun BarcodeCameraPreview(
    onCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null) {
                                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                scanner.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val code = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                        if (!code.isNullOrBlank()) {
                                            onCodeDetected(code)
                                        }
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        }
                    }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Suppress("DEPRECATION")
private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = false
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}
