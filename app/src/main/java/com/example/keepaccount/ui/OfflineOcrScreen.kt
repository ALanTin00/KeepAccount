package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keepaccount.R
import com.example.keepaccount.ocr.OcrEngineId

@Composable
fun OfflineOcrActivityContent(
    onFinish: () -> Unit,
    viewModel: OfflineOcrViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), viewModel::selectImage)
    BackHandler(onBack = onFinish)

    SetStatusBarColor(Color.White)
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding(),
    ) {
        OcrTopBar(onFinish)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PageBg)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.ocr_model), fontWeight = FontWeight.SemiBold)
            OcrEngineSelector(state.selectedEngine, state.isProcessing, viewModel::selectEngine)

            OutlinedButton(
                onClick = { imagePicker.launch("image/*") },
                enabled = !state.isProcessing,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
            ) {
                Icon(Icons.Outlined.ImageSearch, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.imageUri == null) stringResource(R.string.ocr_choose_image) else stringResource(R.string.ocr_change_image))
            }
            state.imageUri?.let { uri ->
                Text(
                    text = uri.lastPathSegment.orEmpty(),
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = viewModel::recognize,
                enabled = state.imageUri != null && !state.isProcessing,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(6.dp),
            ) {
                if (state.isProcessing) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ocr_recognizing))
                } else {
                    Text(stringResource(R.string.ocr_start))
                }
            }

            state.error?.let { error ->
                Text(
                    text = stringResource(
                        when (error) {
                            OcrUiError.NO_TEXT -> R.string.ocr_error_no_text
                            OcrUiError.RECOGNITION_FAILED -> R.string.ocr_error_failed
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.recognitionEngine != null || state.error != null) {
                Text(
                    stringResource(R.string.ocr_current_result_model, ocrEngineLabel(state.recognitionEngine ?: state.selectedEngine)),
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(
                    onClick = viewModel::retryWithOtherEngine,
                    enabled = state.imageUri != null && !state.isProcessing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(stringResource(R.string.ocr_retry_other_model))
                }
            }

            if (state.recognizedText.isNotBlank()) {
                var copied by remember(state.recognizedText) { mutableStateOf(false) }
                OutlinedTextField(
                    value = state.recognizedText,
                    onValueChange = viewModel::updateRecognizedText,
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    label = { Text(stringResource(R.string.ocr_recognized_text)) },
                    enabled = !state.isProcessing,
                    maxLines = 10,
                    shape = RoundedCornerShape(8.dp),
                    colors = toolOutlinedTextFieldColors(),
                )
                Button(
                    onClick = { copied = copyOcrTextToClipboard(context, state.recognizedText) },
                    enabled = !state.isProcessing,
                    modifier = Modifier.fillMaxWidth().testTag("ocr_copy_text"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ocr_copy_text))
                }
                if (copied) {
                    Text(
                        text = stringResource(R.string.ocr_copy_success),
                        color = DarkGreen,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OcrTopBar(onFinish: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp).background(Color.White)) {
        IconButton(onClick = onFinish, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Text(
            stringResource(R.string.ocr_title),
            modifier = Modifier.align(Alignment.Center),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun OcrEngineSelector(
    selected: OcrEngineId,
    disabled: Boolean,
    onSelected: (OcrEngineId) -> Unit,
) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(6.dp)).padding(3.dp)) {
        OcrEngineId.entries.forEach { engine ->
            val active = selected == engine
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .background(if (active) SoftGreen else Color.Transparent, RoundedCornerShape(4.dp))
                    .clickable(enabled = !disabled) { onSelected(engine) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    ocrEngineLabel(engine),
                    color = if (active) DarkGreen else MutedText,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ocrEngineLabel(engine: OcrEngineId): String = stringResource(
    when (engine) {
        OcrEngineId.PP_OCR_V5 -> R.string.ocr_model_ppocr
        OcrEngineId.ML_KIT_CHINESE -> R.string.ocr_model_mlkit
    },
)
