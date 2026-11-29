package com.example.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.domain.model.ForgeProject
import com.example.domain.model.RenderMode
import com.example.domain.model.WebLayoutTemplate
import com.example.domain.model.WebPrototypeConfig
import com.example.domain.model.WebSurfaceStyle
import com.example.ui.MeshForgeUiState
import com.example.ui.components.AiNoticeBanner
import com.example.ui.components.HtmlPrototypeGenerator
import com.example.ui.components.Interactive3DViewport

private enum class PreviewTab(val label: String) {
    INTERACTIVE("Design Stage"),
    LIVE_WEB("Live HTML5"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebBuilderScreen(
    uiState: MeshForgeUiState,
    onUpdateWebConfig: ((WebPrototypeConfig) -> WebPrototypeConfig) -> Unit,
    onRegenerateCopy: (String) -> Unit,
    onSaveProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = uiState.activeProject
    if (project == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Forge a 3D model in Studio first to design its website prototype.")
        }
        return
    }

    val cfg = project.webConfig
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var previewTab by remember { mutableStateOf(PreviewTab.INTERACTIVE) }
    var isMobileFrame by remember { mutableStateOf(true) }
    var previewWireframe by remember { mutableStateOf(false) }
    var previewSpin by remember(cfg.autoRotate3D) { mutableStateOf(cfg.autoRotate3D) }
    var showHtmlSheet by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    val accentColor = runCatching {
        Color(AndroidColor.parseColor(cfg.accentHex))
    }.getOrDefault(MaterialTheme.colorScheme.primary)

    val generatedHtml = remember(project) {
        HtmlPrototypeGenerator.generateHtml(project)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Code Export & Save Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.web_builder_title),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = stringResource(R.string.web_builder_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showHtmlSheet = true },
                            modifier = Modifier.testTag("view_html_code_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("HTML")
                        }
                        Button(
                            onClick = onSaveProject,
                            modifier = Modifier.testTag("save_web_prototype_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }
            }

            // Preview Toolbar (Design Stage vs Live WebView + Mobile/Desktop Frame)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = previewTab == PreviewTab.INTERACTIVE,
                            onClick = { previewTab = PreviewTab.INTERACTIVE },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(PreviewTab.INTERACTIVE.label) },
                            modifier = Modifier.testTag("tab_design_stage")
                        )
                        FilterChip(
                            selected = previewTab == PreviewTab.LIVE_WEB,
                            onClick = { previewTab = PreviewTab.LIVE_WEB },
                            leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(PreviewTab.LIVE_WEB.label) },
                            modifier = Modifier.testTag("tab_live_html5")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { isMobileFrame = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = "Mobile viewport frame",
                                tint = if (isMobileFrame) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { isMobileFrame = false },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DesktopWindows,
                                contentDescription = "Desktop viewport frame",
                                tint = if (!isMobileFrame) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Prototype Preview Stage
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val frameModifier = if (isMobileFrame) {
                        Modifier.widthIn(max = 360.dp).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    }

                    if (previewTab == PreviewTab.LIVE_WEB) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                            modifier = frameModifier.height(430.dp)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                    }
                                },
                                update = { webView ->
                                    webView.loadDataWithBaseURL(
                                        null,
                                        generatedHtml,
                                        "text/html",
                                        "UTF-8",
                                        null
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("live_html_webview")
                            )
                        }
                    } else {
                        PrototypeFramePreview(
                            project = project,
                            cfg = cfg,
                            accentColor = accentColor,
                            isMobileFrame = isMobileFrame,
                            previewSpin = previewSpin,
                            previewWireframe = previewWireframe,
                            onToggleSpin = { previewSpin = !previewSpin },
                            onToggleWireframe = { previewWireframe = !previewWireframe },
                            modifier = frameModifier
                        )
                    }
                }
            }

            // Integrated Design Tools: 1. Layout & Theme Studio
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("1. Layout & Surface System", style = MaterialTheme.typography.titleLarge)

                        Text("Layout Blueprint", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            WebLayoutTemplate.entries.forEach { tmpl ->
                                FilterChip(
                                    selected = cfg.layoutTemplate == tmpl,
                                    onClick = { onUpdateWebConfig { it.copy(layoutTemplate = tmpl) } },
                                    label = { Text(tmpl.label) },
                                    modifier = Modifier.testTag("layout_${tmpl.name.lowercase()}")
                                )
                            }
                        }

                        Text("Surface Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            WebSurfaceStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = cfg.surfaceStyle == style,
                                    onClick = { onUpdateWebConfig { it.copy(surfaceStyle = style) } },
                                    label = { Text(style.label) },
                                    modifier = Modifier.testTag("surface_${style.name.lowercase()}")
                                )
                            }
                        }

                        Text("Accent Swatch (Photo-Extracted & Studio)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        val swatches = listOf(
                            project.cvAnalysis.palette.accentHex,
                            "#3CE8FF",
                            "#FF7A59",
                            "#A78BFA",
                            "#34D399",
                            "#FACC15"
                        ).distinct()

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            swatches.forEach { hex ->
                                val swatchColor = runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(Color.Cyan)
                                val selected = cfg.accentHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateWebConfig { it.copy(accentHex = hex) } }
                                )
                            }
                        }

                        // Corner Radius Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Radius (${cfg.cornerRadiusDp}dp)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(104.dp))
                            Slider(
                                value = cfg.cornerRadiusDp.toFloat(),
                                onValueChange = { r -> onUpdateWebConfig { it.copy(cornerRadiusDp = r.toInt()) } },
                                valueRange = 4f..28f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Embedded 3D Widget Toggles
                        ToggleRow("Show 3D Turntable Controls", cfg.showTurntableControls) { v ->
                            onUpdateWebConfig { it.copy(showTurntableControls = v) }
                        }
                        ToggleRow("Show Wireframe Switch", cfg.showWireframeToggle) { v ->
                            onUpdateWebConfig { it.copy(showWireframeToggle = v) }
                        }
                        ToggleRow("Show Mesh Specs Grid", cfg.showSpecsTable) { v ->
                            onUpdateWebConfig { it.copy(showSpecsTable = v) }
                        }
                        ToggleRow("Auto-Spin 3D Embed", cfg.autoRotate3D) { v ->
                            onUpdateWebConfig { it.copy(autoRotate3D = v) }
                        }
                    }
                }
            }

            // Integrated Design Tools: 2. Copy & AI Content Studio
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("2. Copy & Content Editor", style = MaterialTheme.typography.titleLarge)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("Bold", "Minimalist", "Technical").forEach { tone ->
                                OutlinedButton(
                                    onClick = { onRegenerateCopy(tone) },
                                    enabled = !uiState.isRegeneratingCopy,
                                    modifier = Modifier.testTag("tone_${tone.lowercase()}")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("$tone Copy")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = cfg.headline,
                            onValueChange = { text -> onUpdateWebConfig { it.copy(headline = text) } },
                            label = { Text("Hero Headline") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_headline")
                        )
                        OutlinedTextField(
                            value = cfg.subheadline,
                            onValueChange = { text -> onUpdateWebConfig { it.copy(subheadline = text) } },
                            label = { Text("Subheadline") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_subheadline")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = cfg.ctaText,
                                onValueChange = { text -> onUpdateWebConfig { it.copy(ctaText = text) } },
                                label = { Text("Primary CTA") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_cta")
                            )
                            OutlinedTextField(
                                value = cfg.badgeText,
                                onValueChange = { text -> onUpdateWebConfig { it.copy(badgeText = text) } },
                                label = { Text("Badge Label") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (project.isSampleAiResponse) {
                            AiNoticeBanner()
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showHtmlSheet) {
        ModalBottomSheet(onDismissRequest = { showHtmlSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Exported HTML5 + Canvas 3D Prototype", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(generatedHtml))
                                copiedNotice = true
                            },
                            modifier = Modifier.testTag("copy_html_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (copiedNotice) "Copied" else stringResource(R.string.action_copy_html))
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "${project.name} - 3D Web Prototype")
                                    putExtra(Intent.EXTRA_TEXT, generatedHtml)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Website Prototype HTML"))
                            },
                            modifier = Modifier.testTag("share_html_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }

                Surface(
                    color = Color(0xFF080C17),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    Text(
                        text = generatedHtml,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBAE6FD),
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PrototypeFramePreview(
    project: ForgeProject,
    cfg: WebPrototypeConfig,
    accentColor: Color,
    isMobileFrame: Boolean,
    previewSpin: Boolean,
    previewWireframe: Boolean,
    onToggleSpin: () -> Unit,
    onToggleWireframe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = runCatching { Color(AndroidColor.parseColor(cfg.surfaceStyle.bgHex)) }.getOrDefault(Color(0xFF0A0F1D))
    val cardColor = runCatching { Color(AndroidColor.parseColor(cfg.surfaceStyle.cardHex)) }.getOrDefault(Color(0xFF151F38))
    val textColor = runCatching { Color(AndroidColor.parseColor(cfg.surfaceStyle.textHex)) }.getOrDefault(Color.White)
    val radius = cfg.cornerRadiusDp.dp

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Mock Browser Chrome Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                }
                Surface(
                    color = cardColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "preview.meshforge.studio/${project.name.lowercase().replace(" ", "-")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val heroCopyBlock: @Composable (Modifier) -> Unit = { m ->
                val centered = cfg.layoutTemplate == WebLayoutTemplate.HERO_SHOWCASE
                Column(
                    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = m
                ) {
                    Surface(
                        color = accentColor.copy(alpha = 0.18f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = cfg.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = cfg.headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = textColor,
                        textAlign = if (centered) TextAlign.Center else TextAlign.Start
                    )
                    Text(
                        text = cfg.subheadline,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.78f),
                        textAlign = if (centered) TextAlign.Center else TextAlign.Start
                    )
                    Button(
                        onClick = onToggleSpin,
                        shape = RoundedCornerShape(radius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF08101E)
                        )
                    ) {
                        Text(cfg.ctaText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            val stage3DBlock: @Composable (Modifier) -> Unit = { m ->
                Surface(
                    color = cardColor,
                    shape = RoundedCornerShape(radius),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.32f)),
                    modifier = m
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Interactive3DViewport(
                            mesh = project.meshData,
                            renderMode = if (previewWireframe) RenderMode.WIREFRAME else RenderMode.SHADED_PBR,
                            autoRotate = previewSpin,
                            onToggleAutoRotate = onToggleSpin,
                            accentColor = accentColor,
                            showHud = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        )
                        if (cfg.showTurntableControls) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = previewSpin,
                                    onClick = onToggleSpin,
                                    label = { Text("Spin", style = MaterialTheme.typography.labelSmall) }
                                )
                                if (cfg.showWireframeToggle) {
                                    Spacer(Modifier.width(8.dp))
                                    FilterChip(
                                        selected = previewWireframe,
                                        onClick = onToggleWireframe,
                                        label = { Text("Wireframe", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when {
                cfg.layoutTemplate == WebLayoutTemplate.EDITORIAL_SPLIT && !isMobileFrame -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        heroCopyBlock(Modifier.weight(1f))
                        stage3DBlock(Modifier.weight(1.1f))
                    }
                }
                cfg.layoutTemplate == WebLayoutTemplate.PRODUCT_LOOKBOOK -> {
                    stage3DBlock(Modifier.fillMaxWidth())
                    heroCopyBlock(Modifier.fillMaxWidth())
                }
                else -> {
                    heroCopyBlock(Modifier.fillMaxWidth())
                    stage3DBlock(Modifier.fillMaxWidth())
                }
            }

            if (cfg.showSpecsTable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Verts" to "${project.meshData.vertexCount}",
                        "Tris" to "${project.meshData.triangleCount}",
                        "UV" to "${project.meshData.uvCoveragePercent}%",
                        "Size" to "${project.meshData.gltfEstimateKb}KB"
                    ).forEach { (k, v) ->
                        Surface(
                            color = cardColor,
                            shape = RoundedCornerShape((cfg.cornerRadiusDp - 4).coerceAtLeast(4).dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Text(k, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.6f))
                                Text(v, style = MaterialTheme.typography.titleSmall, color = accentColor)
                            }
                        }
                    }
                }
            }

            // Feature Cards Preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    cfg.feature1Title to cfg.feature1Desc,
                    cfg.feature2Title to cfg.feature2Desc,
                    cfg.feature3Title to cfg.feature3Desc
                ).forEach { (title, desc) ->
                    Surface(
                        color = cardColor,
                        shape = RoundedCornerShape(radius),
                        border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = accentColor)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.78f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
