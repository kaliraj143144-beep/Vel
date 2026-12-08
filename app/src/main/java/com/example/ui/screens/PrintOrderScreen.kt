package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BindingOption
import com.example.data.DocumentInspector
import com.example.data.PageRangeResult
import com.example.data.PaperSize
import com.example.data.PaymentMethod
import com.example.data.PriceBreakdown
import com.example.data.PrintColorMode
import com.example.data.PrintPriceCalculator
import com.example.data.PrintSide
import com.example.data.ShopConfig
import com.example.data.TAMIL_NADU_DISTRICTS
import com.example.ui.theme.VelAmberPending
import com.example.ui.theme.VelDeepNavy
import com.example.ui.theme.VelEmeraldTrust
import com.example.ui.theme.VelRoyalBlue
import com.example.ui.theme.VelWhatsAppGreen
import com.example.viewmodel.OrderDraftState
import com.example.viewmodel.VelXeroxViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintOrderScreen(
    viewModel: VelXeroxViewModel,
    shopConfig: ShopConfig,
    draft: OrderDraftState,
    pageRangeResult: PageRangeResult,
    priceBreakdown: PriceBreakdown,
    onOrderPlaced: () -> Unit
) {
    val context = LocalContext.current
    var districtExpanded by remember { mutableStateOf(false) }
    var previewPageIndex by remember(draft.document?.uriString) { mutableIntStateOf(0) }
    var pdfPreviewBitmap by remember(draft.document?.uriString) { mutableStateOf<Bitmap?>(null) }
    var isRenderingPreview by remember(draft.document?.uriString) { mutableStateOf(false) }

    // Dedicated PDF Upload Launcher (filters directly to PDF documents)
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.inspectSelectedDocument(context, uri)
        }
    }

    // Secondary Launcher for JPG / PNG / Word files
    val otherDocPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.inspectSelectedDocument(context, uri)
        }
    }

    LaunchedEffect(draft.document?.uriString, draft.document?.localCachedPath, previewPageIndex) {
        val doc = draft.document
        if (doc != null && doc.mimeType == "application/pdf") {
            isRenderingPreview = true
            pdfPreviewBitmap = DocumentInspector.renderPdfPage(
                context = context,
                localCachedPath = doc.localCachedPath,
                uriString = doc.uriString,
                pageIndex = previewPageIndex
            )
            isRenderingPreview = false
        } else {
            pdfPreviewBitmap = null
            isRenderingPreview = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Scrollable Single-Page Order Content
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Compact Shop Strip Banner
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VelRoyalBlue,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(VelRoyalBlue, VelDeepNavy)))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${shopConfig.shopName} • Online Order",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Owner: ${shopConfig.ownerName} • ${shopConfig.contactPhone} • All 38 TN Districts",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VelWhatsAppGreen,
                            modifier = Modifier
                                .clickable {
                                    val msg = "Vanakkam ${shopConfig.ownerName} (${shopConfig.shopName})! I want to place a print order."
                                    runCatching {
                                        context.startActivity(
                                            DocumentInspector.buildWhatsAppChatIntent(shopConfig.whatsappNumber, msg)
                                        )
                                    }
                                }
                                .testTag("order_whatsapp_help_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "WhatsApp Order Support",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Help",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // STEP 1: Dedicated PDF & Document Upload Section
            item {
                SectionCard(
                    stepNumber = "1",
                    title = "Upload PDF / Document",
                    subtitle = "Upload PDF for automatic page count & live page preview"
                ) {
                    val doc = draft.document
                    if (doc == null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pdfPickerLauncher.launch(DocumentInspector.PDF_MIME_TYPES)
                                }
                                .testTag("upload_pdf_dropzone"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (draft.isInspectingFile) {
                                    CircularProgressIndicator(modifier = Modifier.size(34.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Reading PDF & counting pages...",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(56.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.PictureAsPdf,
                                                contentDescription = "Upload PDF",
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Upload PDF Document",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Auto-detects total pages & renders preview (up to 50 MB)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                pdfPickerLauncher.launch(DocumentInspector.PDF_MIME_TYPES)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("upload_pdf_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.UploadFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Select PDF")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                otherDocPickerLauncher.launch(DocumentInspector.IMAGE_AND_WORD_MIME_TYPES)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("upload_image_word_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Image,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("JPG / Word")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Uploaded File Card + Live Interactive PDF Page Viewer
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when {
                                                    doc.mimeType == "application/pdf" -> Icons.Filled.PictureAsPdf
                                                    doc.mimeType.startsWith("image/") -> Icons.Filled.Image
                                                    else -> Icons.Filled.Description
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = "${PrintPriceCalculator.formatFileSize(doc.sizeBytes)} • ${
                                                if (doc.pagesAutoDetected) "${doc.detectedPages} page(s) detected"
                                                else "Enter page count below"
                                            }",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.Verified,
                                                contentDescription = null,
                                                tint = VelEmeraldTrust,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Verified SHA-256: ${doc.sha256.take(12)}…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VelEmeraldTrust
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.clearSelectedDocument() },
                                        modifier = Modifier.testTag("remove_document_button")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove uploaded file")
                                    }
                                }

                                // Live PDF Page Previewer or Image Preview
                                if (doc.mimeType == "application/pdf") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            when {
                                                isRenderingPreview -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                                pdfPreviewBitmap != null -> {
                                                    Image(
                                                        bitmap = pdfPreviewBitmap!!.asImageBitmap(),
                                                        contentDescription = "PDF Page ${previewPageIndex + 1} preview",
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(6.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "PDF ready for printing (${doc.detectedPages} page(s))",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (doc.detectedPages > 1) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { if (previewPageIndex > 0) previewPageIndex-- },
                                                enabled = previewPageIndex > 0,
                                                modifier = Modifier.testTag("pdf_prev_page_button")
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                    contentDescription = "Previous PDF page"
                                                )
                                            }
                                            Text(
                                                text = "Preview Page ${previewPageIndex + 1} of ${doc.detectedPages}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (previewPageIndex < doc.detectedPages - 1) previewPageIndex++
                                                },
                                                enabled = previewPageIndex < doc.detectedPages - 1,
                                                modifier = Modifier.testTag("pdf_next_page_button")
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = "Next PDF page"
                                                )
                                            }
                                        }
                                    }
                                } else if (doc.mimeType.startsWith("image/")) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    AsyncImage(
                                        model = Uri.parse(doc.uriString),
                                        contentDescription = "Selected image preview",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Fit
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { pdfPickerLauncher.launch(DocumentInspector.PDF_MIME_TYPES) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("change_pdf_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Change PDF")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            otherDocPickerLauncher.launch(DocumentInspector.IMAGE_AND_WORD_MIME_TYPES)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("change_other_doc_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("JPG / Word")
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = draft.fileError != null) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = draft.fileError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // STEP 2: Quick Order Presets + Printing Preferences
            item {
                SectionCard(
                    stepNumber = "2",
                    title = "Tell Your Print Order",
                    subtitle = "Tap a quick preset or customize every setting"
                ) {
                    // 1-Tap Quick Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                viewModel.applyQuickPreset(
                                    PrintColorMode.BW, PrintSide.DOUBLE, PaperSize.A4, BindingOption.SPIRAL, false
                                )
                            },
                            label = { Text("College Notes (B&W + Spiral)") },
                            modifier = Modifier.testTag("preset_college_notes")
                        )
                        AssistChip(
                            onClick = {
                                viewModel.applyQuickPreset(
                                    PrintColorMode.BW, PrintSide.SINGLE, PaperSize.A4, BindingOption.STAPLE, false
                                )
                            },
                            label = { Text("Quick Xerox (B&W + Staple)") },
                            modifier = Modifier.testTag("preset_quick_xerox")
                        )
                        AssistChip(
                            onClick = {
                                viewModel.applyQuickPreset(
                                    PrintColorMode.COLOR, PrintSide.SINGLE, PaperSize.BOND, BindingOption.NONE, true
                                )
                            },
                            label = { Text("Certificate (Colour + Laminated)") },
                            modifier = Modifier.testTag("preset_certificate")
                        )
                        AssistChip(
                            onClick = {
                                viewModel.applyQuickPreset(
                                    PrintColorMode.COLOR, PrintSide.SINGLE, PaperSize.A4, BindingOption.HARD_BIND, false
                                )
                            },
                            label = { Text("Project Thesis (Hard Bind)") },
                            modifier = Modifier.testTag("preset_thesis")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Color Mode
                    Text("Print Colour", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableOptionTile(
                            title = "Black & White",
                            subtitle = "From ${PrintPriceCalculator.formatInr(shopConfig.bwDoubleA4Paise)}/pg",
                            selected = draft.colorMode == PrintColorMode.BW,
                            onClick = { viewModel.updateColorMode(PrintColorMode.BW) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_color_bw")
                        )
                        SelectableOptionTile(
                            title = "Full Colour",
                            subtitle = "From ${PrintPriceCalculator.formatInr(shopConfig.colorDoubleA4Paise)}/pg",
                            selected = draft.colorMode == PrintColorMode.COLOR,
                            onClick = { viewModel.updateColorMode(PrintColorMode.COLOR) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_color_full")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Single vs Double-Sided
                    Text("Print Sides", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableOptionTile(
                            title = "Single-Sided",
                            subtitle = "Front side only",
                            selected = draft.printSide == PrintSide.SINGLE,
                            onClick = { viewModel.updatePrintSide(PrintSide.SINGLE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_side_single")
                        )
                        SelectableOptionTile(
                            title = "Double-Sided",
                            subtitle = "Front & back",
                            selected = draft.printSide == PrintSide.DOUBLE,
                            onClick = { viewModel.updatePrintSide(PrintSide.DOUBLE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("option_side_double")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Paper Size
                    Text("Paper Size", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperSize.entries.forEach { size ->
                            FilterChip(
                                selected = draft.paperSize == size,
                                onClick = { viewModel.updatePaperSize(size) },
                                label = { Text(size.label) },
                                modifier = Modifier.testTag("paper_size_${size.wireValue.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Pages & Page Range
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.totalPagesInput,
                            onValueChange = viewModel::updateTotalPages,
                            label = { Text("Total Pages") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("total_pages_input")
                        )
                        OutlinedTextField(
                            value = draft.pageRangeInput,
                            onValueChange = viewModel::updatePageRange,
                            label = { Text("Page Range") },
                            placeholder = { Text("ALL or 1-5, 8") },
                            isError = !pageRangeResult.valid,
                            supportingText = {
                                if (!pageRangeResult.valid) {
                                    Text(pageRangeResult.errorMessage ?: "Invalid range")
                                } else {
                                    Text("${pageRangeResult.pageCount} page(s) to print")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.58f)
                                .testTag("page_range_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Copies Stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Number of Copies", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${priceBreakdown.sheetsPerCopy * draft.copies} sheet(s) total",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.updateCopies(draft.copies - 1) },
                                enabled = draft.copies > 1,
                                modifier = Modifier.testTag("copies_decrease_button")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease copies")
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.widthIn(min = 52.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = draft.copies.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.updateCopies(draft.copies + 1) },
                                enabled = draft.copies < 500,
                                modifier = Modifier.testTag("copies_increase_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase copies")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Binding & Finishing
                    Text("Binding & Finishing", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BindingOption.entries.forEach { binding ->
                            val fee = when (binding) {
                                BindingOption.NONE -> 0L
                                BindingOption.STAPLE -> shopConfig.stapleFeePaise
                                BindingOption.SPIRAL -> shopConfig.spiralFeePaise
                                BindingOption.SOFT_BIND -> shopConfig.softBindFeePaise
                                BindingOption.HARD_BIND -> shopConfig.hardBindFeePaise
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.updateBinding(binding) }
                                    .testTag("binding_${binding.wireValue.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (draft.bindingOption == binding) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (draft.bindingOption == binding) 1.5.dp else 1.dp,
                                    color = if (draft.bindingOption == binding) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = draft.bindingOption == binding,
                                        onClick = { viewModel.updateBinding(binding) }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(binding.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = binding.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (fee == 0L) "Free" else "+${PrintPriceCalculator.formatInr(fee)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Protective Lamination", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "+${PrintPriceCalculator.formatInr(shopConfig.laminationPerPagePaise)} / sheet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.laminated,
                                onCheckedChange = viewModel::updateLaminated,
                                modifier = Modifier.testTag("lamination_switch")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = draft.specialNotes,
                        onValueChange = viewModel::updateSpecialNotes,
                        label = { Text("Order Notes / Instructions (Optional)") },
                        placeholder = { Text("e.g., Blue front cover, urgent delivery") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_notes_input")
                    )
                }
            }

            // STEP 3: Tamil Nadu Delivery Details
            item {
                SectionCard(
                    stepNumber = "3",
                    title = "Delivery Address (Tamil Nadu)",
                    subtitle = "Saved automatically for faster future orders"
                ) {
                    OutlinedTextField(
                        value = draft.customerName,
                        onValueChange = viewModel::updateCustomerName,
                        label = { Text("Your Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.customerPhone,
                        onValueChange = viewModel::updateCustomerPhone,
                        label = { Text("10-Digit Mobile Number *") },
                        prefix = { Text("+91 ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_phone_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.deliveryAddress,
                        onValueChange = viewModel::updateDeliveryAddress,
                        label = { Text("Door No, Street, Area / College / Office *") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delivery_address_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ExposedDropdownMenuBox(
                        expanded = districtExpanded,
                        onExpandedChange = { districtExpanded = !districtExpanded }
                    ) {
                        OutlinedTextField(
                            value = draft.district,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tamil Nadu District *") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("district_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = districtExpanded,
                            onDismissRequest = { districtExpanded = false }
                        ) {
                            TAMIL_NADU_DISTRICTS.forEach { district ->
                                DropdownMenuItem(
                                    text = { Text(district) },
                                    onClick = {
                                        viewModel.updateDistrict(district)
                                        districtExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.pinCode,
                        onValueChange = viewModel::updatePinCode,
                        label = { Text("Tamil Nadu PIN Code (600001–649999) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = draft.pinCode.isNotEmpty() && !PrintPriceCalculator.isValidTamilNaduPin(draft.pinCode),
                        supportingText = {
                            if (draft.pinCode.isNotEmpty() && !PrintPriceCalculator.isValidTamilNaduPin(draft.pinCode)) {
                                Text("Enter a valid 6-digit Tamil Nadu PIN starting with 60–64")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pincode_input")
                    )
                }
            }

            // STEP 4: Payment & Detailed Bill Breakdown
            item {
                SectionCard(
                    stepNumber = "4",
                    title = "Payment & Bill Summary",
                    subtitle = "Automatic INR calculation"
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            PriceLineItem(
                                label = "Printing (${priceBreakdown.effectivePagesPerCopy} pg × ${draft.copies} @ ${PrintPriceCalculator.formatInr(priceBreakdown.ratePerPagePaise)}/pg)",
                                amount = PrintPriceCalculator.formatInr(priceBreakdown.printCostPaise)
                            )
                            if (priceBreakdown.bindingCostPaise > 0L) {
                                PriceLineItem(
                                    label = "${draft.bindingOption.label} (× ${draft.copies})",
                                    amount = PrintPriceCalculator.formatInr(priceBreakdown.bindingCostPaise)
                                )
                            }
                            if (priceBreakdown.laminationCostPaise > 0L) {
                                PriceLineItem(
                                    label = "Lamination (${priceBreakdown.sheetsPerCopy * draft.copies} sh)",
                                    amount = PrintPriceCalculator.formatInr(priceBreakdown.laminationCostPaise)
                                )
                            }
                            PriceLineItem(
                                label = if (priceBreakdown.freeDeliveryUnlocked) "TN Delivery (FREE)" else "TN Delivery",
                                amount = if (priceBreakdown.freeDeliveryUnlocked) "₹0" else PrintPriceCalculator.formatInr(priceBreakdown.deliveryCostPaise),
                                highlightGreen = priceBreakdown.freeDeliveryUnlocked
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = PrintPriceCalculator.formatInr(priceBreakdown.totalAmountPaise),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("calculated_total_amount")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    PaymentMethod.entries.forEach { method ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clickable { viewModel.updatePaymentMethod(method) }
                                .testTag("payment_method_${method.wireValue.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (draft.paymentMethod == method) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (draft.paymentMethod == method) 1.5.dp else 1.dp,
                                color = if (draft.paymentMethod == method) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = draft.paymentMethod == method,
                                    onClick = { viewModel.updatePaymentMethod(method) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (method == PaymentMethod.UPI) Icons.Filled.QrCode2 else Icons.Filled.Payments,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(method.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (method == PaymentMethod.UPI) {
                                            "Pay in GPay / PhonePe / Paytm & enter UTR"
                                        } else {
                                            "Pay exact total when delivered"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = draft.paymentMethod == PaymentMethod.UPI) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (shopConfig.upiId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                DocumentInspector.buildUpiPaymentIntent(
                                                    upiId = shopConfig.upiId,
                                                    payeeName = shopConfig.shopName,
                                                    amountPaise = priceBreakdown.totalAmountPaise,
                                                    orderCode = "VELXEROX"
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("launch_upi_app_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.QrCode2, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Pay ${PrintPriceCalculator.formatInr(priceBreakdown.totalAmountPaise)} via UPI (${shopConfig.upiId})")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = VelAmberPending.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "UPI ID can be configured by Owner in Owner → Rate Card & UPI, or select Pay on Delivery.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = draft.upiTransactionRef,
                                onValueChange = viewModel::updateUpiRef,
                                label = { Text("UPI UTR Reference (Optional now)") },
                                placeholder = { Text("12-digit UTR number if already paid") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upi_utr_input")
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        // Sticky Bottom Checkout Bar (Always visible on the One-Page Order Screen)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AnimatedVisibility(visible = draft.formError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = draft.formError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(0.42f)) {
                        Text(
                            text = PrintPriceCalculator.formatInr(priceBreakdown.totalAmountPaise),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${priceBreakdown.effectivePagesPerCopy} pg × ${draft.copies} • ${draft.colorMode.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = { viewModel.submitOrder { onOrderPlaced() } },
                        enabled = !draft.isSubmitting,
                        modifier = Modifier
                            .weight(0.58f)
                            .height(52.dp)
                            .testTag("place_order_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (draft.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Placing...")
                        } else {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Place Order",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SelectableOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PriceLineItem(
    label: String,
    amount: String,
    highlightGreen: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = amount,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlightGreen) VelEmeraldTrust else MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold
        )
    }
}
