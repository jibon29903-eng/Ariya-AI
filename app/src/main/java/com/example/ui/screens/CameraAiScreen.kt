package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.CrimsonError
import com.example.ui.viewmodel.CameraAiUiState
import com.example.ui.viewmodel.CameraAiViewModel
import java.io.File

@Composable
fun CameraAiScreen(
    preferences: UserPreferences,
    viewModel: CameraAiViewModel,
    onBack: () -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var questionText by remember { mutableStateOf("") }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }

    var isLiveCameraActive by remember { mutableStateOf(false) }
    var pendingLiveStartAfterGrant by remember { mutableStateOf(false) }
    var liveCaptureInstance by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    fun loadBitmapFromUri(uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = loadBitmapFromUri(uri)
            viewModel.reset()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            selectedBitmap = loadBitmapFromUri(uri)
            viewModel.reset()
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "camera_images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val wantLive = pendingLiveStartAfterGrant
        pendingLiveStartAfterGrant = false
        if (granted) {
            if (wantLive) isLiveCameraActive = true else launchCameraCapture()
        } else {
            showCameraDeniedDialog = true
        }
    }

    DisposableEffect(isLiveCameraActive) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
            liveCaptureInstance = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.cameraAiTitle,
            subtitle = ext.cameraSubtitle,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!preferences.cameraFeatureEnabled) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Text(
                            text = ext.cameraDisabledTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Live CameraX Vision Card
            item {
                FuturisticCard(accentBorder = isLiveCameraActive) {
                    Text(
                        text = ext.cameraLiveToggleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                if (!preferences.cameraFeatureEnabled) return@Button
                                if (isLiveCameraActive) {
                                    isLiveCameraActive = false
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        isLiveCameraActive = true
                                    } else {
                                        pendingLiveStartAfterGrant = true
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            },
                            enabled = preferences.cameraFeatureEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLiveCameraActive) CrimsonError else MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("camera_live_toggle_button")
                        ) {
                            Icon(
                                if (isLiveCameraActive) Icons.Filled.StopCircle else Icons.Filled.Videocam,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isLiveCameraActive) ext.cameraLiveStopBtn else ext.cameraLiveStartBtn)
                        }
                    }

                    if (isLiveCameraActive) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }.also { previewView ->
                                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                    providerFuture.addListener({
                                        runCatching {
                                            val provider = providerFuture.get()
                                            cameraProviderRef = provider
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val capture = ImageCapture.Builder()
                                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                                .build()
                                            provider.unbindAll()
                                            provider.bindToLifecycle(
                                                lifecycleOwner,
                                                CameraSelector.DEFAULT_BACK_CAMERA,
                                                preview,
                                                capture
                                            )
                                            liveCaptureInstance = capture
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .testTag("camera_live_preview")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val capture = liveCaptureInstance ?: return@Button
                                capture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bitmap = runCatching { image.toBitmap() }.getOrNull()
                                            image.close()
                                            if (bitmap != null) {
                                                selectedBitmap = bitmap
                                                viewModel.analyzeImage(bitmap, questionText)
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            Toast.makeText(
                                                context,
                                                loc("ফ্রেম ক্যাপচার করা যায়নি।", "Could not capture live frame.", "تعذر التقاط الإطار المباشر."),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            },
                            enabled = uiState !is CameraAiUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("camera_live_capture_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(ext.cameraLiveCaptureExplainBtn)
                        }
                    }
                }
            }

            // Still Photo / Gallery Picker Card
            item {
                FuturisticCard(accentBorder = true) {
                    Text(
                        text = loc(
                            "যেকোনো সাইনবোর্ড, কাগজপত্র, ওষুধ বা জিনিসের ছবি দিন — আরিয়া সহজ ভাষায় বুঝিয়ে দেবে।",
                            "Capture or pick any sign, document, medicine, or object — ARIYA will explain it clearly.",
                            "التقط أو اختر صورة لأي لافتة أو مستند أو منتج وسأشرحه لك بوضوح."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                if (!preferences.cameraFeatureEnabled) return@Button
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture()
                                else {
                                    pendingLiveStartAfterGrant = false
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = preferences.cameraFeatureEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_capture_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(ext.cameraTakePhotoBtn, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(ext.cameraPickGalleryBtn, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text(ext.cameraPromptLabel) },
                        placeholder = { Text(ext.cameraPromptPlaceholder) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camera_question_input")
                    )

                    val bmp = selectedBitmap
                    if (bmp != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = ext.cameraResultTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.analyzeImage(bmp, questionText) },
                            enabled = uiState !is CameraAiUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("camera_analyze_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(ext.cameraAnalyzeBtn)
                        }
                    }
                }
            }

            when (val state = uiState) {
                is CameraAiUiState.Loading -> {
                    item {
                        FuturisticCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                Text(strings.thinkingNow)
                            }
                        }
                    }
                }

                is CameraAiUiState.Streaming -> {
                    item {
                        FuturisticCard(accentBorder = true) {
                            Text(
                                text = "${ext.cameraResultTitle} (Live)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                is CameraAiUiState.Success -> {
                    item {
                        FuturisticCard(accentBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ext.cameraResultTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row {
                                    IconButton(onClick = { onSpeakText(state.text) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = ext.studioSpeakBtn)
                                    }
                                    IconButton(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Camera AI", state.text))
                                        Toast.makeText(context, strings.copiedMsg, Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = strings.copy)
                                    }
                                }
                            }
                            Text(state.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                is CameraAiUiState.Error -> {
                    item {
                        FuturisticCard {
                            Text(state.message, color = MaterialTheme.colorScheme.error)
                            val bmp = selectedBitmap
                            if (bmp != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { viewModel.analyzeImage(bmp, questionText) }) {
                                    Text(strings.retry)
                                }
                            }
                        }
                    }
                }

                CameraAiUiState.Idle -> Unit
            }
        }
    }

    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text(strings.cameraAiTitle) },
            text = {
                Text(
                    loc(
                        "ক্যামেরা ব্যবহার করার জন্য অনুমতি প্রয়োজন। আপনার গোপনীয়তা রক্ষায় অনুমতি ছাড়া ক্যামেরা কখনোই ব্যবহার করা হয় না। আপনি চাইলে গ্যালারি থেকে ছবি বাছাই করতে পারেন।",
                        "Camera permission is required to capture photos or use Live CameraX Vision. You can also pick an image from your gallery without Camera permission.",
                        "يلزم منح إذن الكاميرا للتصوير أو استخدام الرؤية المباشرة. يمكنك أيضًا اختيار صورة من المعرض."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { showCameraDeniedDialog = false }) { Text(strings.confirm) }
            }
        )
    }
}
