package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SeoPackResult
import com.example.data.model.TitlePackResult
import com.example.data.model.TitleVariation
import com.example.data.model.VideoBlueprintResult
import com.example.data.model.VideoFormat
import com.example.ui.viewmodel.AiResultState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaLabScreen(
    selectedTabIndex: Int,
    onSelectTab: (Int) -> Unit,
    blueprintState: AiResultState<VideoBlueprintResult>,
    titlePackState: AiResultState<TitlePackResult>,
    seoPackState: AiResultState<SeoPackResult>,
    onGenerateBlueprint: (String, VideoFormat) -> Unit,
    onGenerateTitlePack: (String, VideoFormat) -> Unit,
    onGenerateSeoPack: (String, String) -> Unit,
    onSaveBlueprint: (VideoBlueprintResult) -> Unit,
    onSaveTitleVariation: (TitleVariation, VideoFormat) -> Unit,
    onSaveSeoPack: (String, SeoPackResult) -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val tabs = listOf("Blueprint", "CTR Titles", "SEO Pack")
    var topicInput by rememberSaveable { mutableStateOf("") }
    var selectedFormat by rememberSaveable { mutableStateOf(VideoFormat.LONG_FORM) }

    var draftTitleInput by rememberSaveable { mutableStateOf("") }
    var titleFormat by rememberSaveable { mutableStateOf(VideoFormat.LONG_FORM) }

    var seoTitleInput by rememberSaveable { mutableStateOf("") }
    var seoSummaryInput by rememberSaveable { mutableStateOf("") }

    val clipboard = LocalClipboardManager.current

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AI Creator Lab",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Powered by Gemini — engineer clickable titles, retention hooks, and search-ready SEO.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTabIndex == index,
                        onClick = { onSelectTab(index) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier.testTag("lab_mode_${index}")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            when (selectedTabIndex) {
                0 -> {
                    BlueprintGeneratorSection(
                        topic = topicInput,
                        onTopicChange = { topicInput = it },
                        format = selectedFormat,
                        onFormatChange = { selectedFormat = it },
                        state = blueprintState,
                        onGenerate = { onGenerateBlueprint(topicInput, selectedFormat) },
                        onSave = onSaveBlueprint,
                        onCopy = { text ->
                            clipboard.setText(AnnotatedString(text))
                            onCopiedNotice("Blueprint copied to clipboard")
                        }
                    )
                }

                1 -> {
                    TitleOptimizerSection(
                        draftTitle = draftTitleInput,
                        onDraftChange = { draftTitleInput = it },
                        format = titleFormat,
                        onFormatChange = { titleFormat = it },
                        state = titlePackState,
                        onGenerate = { onGenerateTitlePack(draftTitleInput, titleFormat) },
                        onSaveVariation = { onSaveTitleVariation(it, titleFormat) },
                        onCopy = { text ->
                            clipboard.setText(AnnotatedString(text))
                            onCopiedNotice("Title copied to clipboard")
                        }
                    )
                }

                else -> {
                    SeoStudioSection(
                        videoTitle = seoTitleInput,
                        onTitleChange = { seoTitleInput = it },
                        summary = seoSummaryInput,
                        onSummaryChange = { seoSummaryInput = it },
                        state = seoPackState,
                        onGenerate = { onGenerateSeoPack(seoTitleInput, seoSummaryInput) },
                        onSave = { pack ->
                            onSaveSeoPack(seoTitleInput.ifBlank { "SEO Video Plan" }, pack)
                        },
                        onCopy = { text ->
                            clipboard.setText(AnnotatedString(text))
                            onCopiedNotice("SEO pack copied to clipboard")
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlueprintGeneratorSection(
    topic: String,
    onTopicChange: (String) -> Unit,
    format: VideoFormat,
    onFormatChange: (VideoFormat) -> Unit,
    state: AiResultState<VideoBlueprintResult>,
    onGenerate: () -> Unit,
    onSave: (VideoBlueprintResult) -> Unit,
    onCopy: (String) -> Unit
) {
    val quickTopics = listOf(
        "My 30-day workflow transformation",
        "5 mistakes beginners make",
        "Budget vs Pro gear test",
        "Step-by-step tutorial in 10 mins"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = topic,
                onValueChange = onTopicChange,
                label = { Text("Video topic or rough idea") },
                placeholder = { Text("e.g., How I doubled my retention in 14 days") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blueprint_topic_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickTopics.forEach { preset ->
                    FilterChip(
                        selected = topic == preset,
                        onClick = { onTopicChange(preset) },
                        label = { Text(preset, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoFormat.entries.forEach { item ->
                    FilterChip(
                        selected = format == item,
                        onClick = { onFormatChange(item) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("blueprint_format_${item.name.lowercase()}")
                    )
                }
            }

            Button(
                onClick = onGenerate,
                enabled = topic.isNotBlank() && state !is AiResultState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_blueprint_button")
            ) {
                if (state is AiResultState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Crafting Blueprint…")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Video Blueprint")
                }
            }
        }
    }

    when (state) {
        is AiResultState.Error -> ErrorCallout(state.message)
        is AiResultState.Success -> {
            val bp = state.data
            var saved by remember(bp) { mutableStateOf(false) }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), MaterialTheme.shapes.large)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CtrScoreBadge(bp.estimatedCtrScore)
                        Text(
                            text = bp.format.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Text(
                        text = bp.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    BlueprintBlock("OPENING HOOK (FIRST 15S)", bp.hookScript)
                    BlueprintBlock(
                        "THUMBNAIL CONCEPT",
                        "${bp.thumbnailConcept}\nOverlay Text: \"${bp.thumbnailOverlayText}\""
                    )

                    if (bp.retentionBeats.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "RETENTION PACING BEATS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            bp.retentionBeats.forEachIndexed { idx, beat ->
                                Text(
                                    text = "${idx + 1}. $beat",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (bp.seoTags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "SEO TAGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                bp.seoTags.forEach { tag ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!saved) {
                                    onSave(bp)
                                    saved = true
                                }
                            },
                            enabled = !saved,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_blueprint_button")
                        ) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (saved) stringResource(R.string.saved_to_pipeline) else stringResource(R.string.save_to_pipeline))
                        }

                        OutlinedButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("Title: ${bp.title}")
                                    appendLine("Hook: ${bp.hookScript}")
                                    appendLine("Thumbnail: ${bp.thumbnailConcept} (${bp.thumbnailOverlayText})")
                                    appendLine("Beats:\n" + bp.retentionBeats.joinToString("\n"))
                                    appendLine("Tags: " + bp.seoTags.joinToString(", "))
                                }
                                onCopy(text)
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_to_clipboard), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun TitleOptimizerSection(
    draftTitle: String,
    onDraftChange: (String) -> Unit,
    format: VideoFormat,
    onFormatChange: (VideoFormat) -> Unit,
    state: AiResultState<TitlePackResult>,
    onGenerate: () -> Unit,
    onSaveVariation: (TitleVariation) -> Unit,
    onCopy: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = draftTitle,
                onValueChange = onDraftChange,
                label = { Text("Draft title or topic") },
                placeholder = { Text("e.g., How to edit faster in Premiere") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("title_draft_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoFormat.entries.forEach { item ->
                    FilterChip(
                        selected = format == item,
                        onClick = { onFormatChange(item) },
                        label = { Text(item.label) }
                    )
                }
            }

            Button(
                onClick = onGenerate,
                enabled = draftTitle.isNotBlank() && state !is AiResultState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_titles_button")
            ) {
                if (state is AiResultState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Scoring 5 CTR Angles…")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Optimize 5 High-CTR Titles")
                }
            }
        }
    }

    when (state) {
        is AiResultState.Error -> ErrorCallout(state.message)
        is AiResultState.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.data.variations.forEachIndexed { idx, variation ->
                    var saved by remember(variation) { mutableStateOf(false) }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "#${idx + 1} · ${variation.angle.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                CtrScoreBadge(variation.ctrScore)
                            }
                            Text(
                                text = variation.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Thumbnail Text: \"${variation.thumbnailText}\"",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = variation.whyItWorks,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (!saved) {
                                            onSaveVariation(variation)
                                            saved = true
                                        }
                                    },
                                    enabled = !saved,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (saved) "Saved" else "Save Idea")
                                }
                                OutlinedButton(
                                    onClick = { onCopy(variation.title) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                            }
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeoStudioSection(
    videoTitle: String,
    onTitleChange: (String) -> Unit,
    summary: String,
    onSummaryChange: (String) -> Unit,
    state: AiResultState<SeoPackResult>,
    onGenerate: () -> Unit,
    onSave: (SeoPackResult) -> Unit,
    onCopy: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = videoTitle,
                onValueChange = onTitleChange,
                label = { Text("Final video title") },
                placeholder = { Text("e.g., 7 Jetpack Compose Tricks Nobody Tells You") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seo_title_input")
            )
            OutlinedTextField(
                value = summary,
                onValueChange = onSummaryChange,
                label = { Text("Key takeaways / chapters (optional)") },
                placeholder = { Text("Main points covered in the video") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seo_summary_input")
            )
            Button(
                onClick = onGenerate,
                enabled = videoTitle.isNotBlank() && state !is AiResultState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_seo_button")
            ) {
                if (state is AiResultState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onTertiary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Writing SEO Pack…")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate SEO & Tags")
                }
            }
        }
    }

    when (state) {
        is AiResultState.Error -> ErrorCallout(state.message)
        is AiResultState.Success -> {
            val pack = state.data
            var saved by remember(pack) { mutableStateOf(false) }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f), MaterialTheme.shapes.large)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BlueprintBlock("SEARCH-OPTIMIZED DESCRIPTION", pack.seoDescription)
                    BlueprintBlock("PINNED COMMENT CTA", pack.pinnedCommentCta)

                    if (pack.hashtags.isNotEmpty()) {
                        Text(
                            text = pack.hashtags.joinToString(" "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (pack.tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pack.tags.forEach { tag ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (!saved) {
                                    onSave(pack)
                                    saved = true
                                }
                            },
                            enabled = !saved,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(if (saved) stringResource(R.string.saved_to_pipeline) else stringResource(R.string.save_to_pipeline))
                        }
                        OutlinedButton(
                            onClick = {
                                val text = buildString {
                                    appendLine(pack.seoDescription)
                                    appendLine()
                                    appendLine(pack.hashtags.joinToString(" "))
                                    appendLine()
                                    appendLine("Tags: ${pack.tags.joinToString(", ")}")
                                    appendLine("Pinned Comment: ${pack.pinnedCommentCta}")
                                }
                                onCopy(text)
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_to_clipboard), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun BlueprintBlock(label: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
fun CtrScoreBadge(score: Int) {
    val color = when {
        score >= 85 -> MaterialTheme.colorScheme.tertiary
        score >= 70 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = CircleShape
    ) {
        Text(
            text = "CTR $score/100",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ErrorCallout(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp)
        )
    }
}
