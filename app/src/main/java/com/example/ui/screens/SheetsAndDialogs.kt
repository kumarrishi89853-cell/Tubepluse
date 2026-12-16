package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelProfile
import com.example.data.model.GrowthCategory
import com.example.data.model.PipelineStage
import com.example.data.model.TaskImpact
import com.example.data.model.VideoFormat
import com.example.data.model.VideoPlan

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelProfileSheet(
    existingProfile: ChannelProfile?,
    onDismiss: () -> Unit,
    onSave: (
        channelName: String,
        niche: String,
        targetAudience: String,
        subscriberGoal: Long,
        currentSubscribers: Long,
        weeklyUploadTarget: Long,
        primaryChallenge: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var channelName by remember(existingProfile) {
        mutableStateOf(existingProfile?.channelName ?: "")
    }
    var niche by remember(existingProfile) {
        mutableStateOf(existingProfile?.niche ?: "")
    }
    var targetAudience by remember(existingProfile) {
        mutableStateOf(existingProfile?.targetAudience ?: "")
    }
    var currentSubsText by remember(existingProfile) {
        mutableStateOf((existingProfile?.currentSubscribers ?: 0L).toString())
    }
    var subGoalText by remember(existingProfile) {
        mutableStateOf((existingProfile?.subscriberGoal ?: 10000L).toString())
    }
    var weeklyUploadsText by remember(existingProfile) {
        mutableStateOf((existingProfile?.weeklyUploadTarget ?: 2L).toString())
    }
    var challenge by remember(existingProfile) {
        mutableStateOf(existingProfile?.primaryChallenge ?: "Click-Through Rate")
    }

    val challenges = listOf(
        "Click-Through Rate",
        "Audience Retention",
        "Shorts to Long-form",
        "Upload Consistency",
        "Search & SEO"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingProfile == null) "Set Up Channel Profile" else "Edit Channel Profile",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Gemini tailors every video blueprint, title score, and coaching tip to your channel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = channelName,
                onValueChange = { if (it.length <= 60) channelName = it },
                label = { Text("Channel Name *") },
                placeholder = { Text("e.g., PixelCraft Studio") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_name_input")
            )

            OutlinedTextField(
                value = niche,
                onValueChange = { if (it.length <= 80) niche = it },
                label = { Text("Primary Niche *") },
                placeholder = { Text("e.g., Tech Reviews & AI Workflows") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_niche_input")
            )

            OutlinedTextField(
                value = targetAudience,
                onValueChange = { if (it.length <= 120) targetAudience = it },
                label = { Text("Target Audience") },
                placeholder = { Text("e.g., Solo creators and beginner devs") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentSubsText,
                    onValueChange = { currentSubsText = it.filter(Char::isDigit).take(9) },
                    label = { Text("Current Subs") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = subGoalText,
                    onValueChange = { subGoalText = it.filter(Char::isDigit).take(9) },
                    label = { Text("Sub Goal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weeklyUploadsText,
                    onValueChange = { weeklyUploadsText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Uploads/wk") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Primary Growth Focus",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    challenges.forEach { option ->
                        FilterChip(
                            selected = challenge == option,
                            onClick = { challenge = option },
                            label = { Text(option) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val currentSubs = currentSubsText.toLongOrNull() ?: 0L
                    val goalSubs = (subGoalText.toLongOrNull() ?: 10000L).coerceAtLeast(1L)
                    val weekly = (weeklyUploadsText.toLongOrNull() ?: 2L).coerceIn(1L, 21L)
                    onSave(
                        channelName.trim(),
                        niche.trim(),
                        targetAudience.trim(),
                        goalSubs,
                        currentSubs,
                        weekly,
                        challenge
                    )
                    onDismiss()
                },
                enabled = channelName.isNotBlank() && niche.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_channel_profile_button")
            ) {
                Text("Save Channel Profile")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoPlanDetailSheet(
    plan: VideoPlan,
    onDismiss: () -> Unit,
    onUpdate: (VideoPlan) -> Unit,
    onDelete: (String) -> Unit,
    onCopiedNotice: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    var title by remember(plan) { mutableStateOf(plan.title) }
    var hook by remember(plan) { mutableStateOf(plan.hook) }
    var thumbnail by remember(plan) { mutableStateOf(plan.thumbnailConcept) }
    var seoDescription by remember(plan) { mutableStateOf(plan.seoDescription) }
    var notes by remember(plan) { mutableStateOf(plan.notes.orEmpty()) }
    var format by remember(plan) { mutableStateOf(VideoFormat.fromRaw(plan.format)) }
    var stage by remember(plan) { mutableStateOf(PipelineStage.fromRaw(plan.stage)) }
    var checklistDone by remember(plan) { mutableLongStateOf(plan.checklistDone.coerceIn(0L, 5L)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Video Blueprint Details",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                CtrScoreBadge(plan.estimatedCtrScore.toInt())
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("Video Title *") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_title_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Stage", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PipelineStage.entries.forEach { st ->
                        FilterChip(
                            selected = stage == st,
                            onClick = { stage = st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Format", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pre-Publish Steps Done: $checklistDone / 5",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { checklistDone = (checklistDone - 1L).coerceAtLeast(0L) },
                        enabled = checklistDone > 0L
                    ) { Text("-1") }
                    OutlinedButton(
                        onClick = { checklistDone = (checklistDone + 1L).coerceAtMost(5L) },
                        enabled = checklistDone < 5L
                    ) { Text("+1") }
                }
            }

            OutlinedTextField(
                value = hook,
                onValueChange = { if (it.length <= 600) hook = it },
                label = { Text("Opening Hook") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = thumbnail,
                onValueChange = { if (it.length <= 400) thumbnail = it },
                label = { Text("Thumbnail Concept") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = seoDescription,
                onValueChange = { if (it.length <= 2000) seoDescription = it },
                label = { Text("SEO Description") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            if (plan.seoTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    plan.seoTags.forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 2000) notes = it },
                label = { Text("Script Notes & Retention Beats") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val copyText = buildString {
                            appendLine("Title: $title")
                            if (hook.isNotBlank()) appendLine("Hook: $hook")
                            if (thumbnail.isNotBlank()) appendLine("Thumbnail: $thumbnail")
                            if (seoDescription.isNotBlank()) appendLine("Description:\n$seoDescription")
                            if (plan.seoTags.isNotEmpty()) appendLine("Tags: ${plan.seoTags.joinToString(", ")}")
                        }
                        clipboard.setText(AnnotatedString(copyText))
                        onCopiedNotice("Copied full video pack")
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                }

                OutlinedButton(
                    onClick = {
                        onDelete(plan.id)
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_plan_button")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete plan", modifier = Modifier.size(18.dp))
                }

                Button(
                    onClick = {
                        onUpdate(
                            plan.copy(
                                title = title.trim(),
                                format = format.name,
                                stage = stage.name,
                                hook = hook.trim(),
                                thumbnailConcept = thumbnail.trim(),
                                seoDescription = seoDescription.trim(),
                                checklistDone = checklistDone,
                                notes = notes.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                        onDismiss()
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_plan_changes_button")
                ) {
                    Text("Save Changes")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGrowthTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, GrowthCategory, TaskImpact) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GrowthCategory.CTR) }
    var impact by remember { mutableStateOf(TaskImpact.HIGH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Growth Action") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Action item *") },
                    placeholder = { Text("e.g., Redesign thumbnail for top video") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_task_title_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GrowthCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskImpact.entries.forEach { imp ->
                        FilterChip(
                            selected = impact == imp,
                            onClick = { impact = imp },
                            label = { Text(imp.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(title.trim(), category, impact)
                    onDismiss()
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_task_button")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddVideoPlanDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, VideoFormat, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(VideoFormat.LONG_FORM) }
    var hook by remember { mutableStateOf("") }
    var thumb by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Video Idea") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Working Title *") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_video_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = hook,
                    onValueChange = { if (it.length <= 600) hook = it },
                    label = { Text("Opening Hook (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = thumb,
                    onValueChange = { if (it.length <= 400) thumb = it },
                    label = { Text("Thumbnail Concept (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(title.trim(), format, hook.trim(), thumb.trim())
                    onDismiss()
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_video_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
