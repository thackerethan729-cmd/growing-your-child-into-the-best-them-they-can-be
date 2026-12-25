package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertCategory
import com.example.data.CareContact
import com.example.data.ContactRelation
import com.example.data.NotificationHelper
import com.example.data.ParentTeacherAlert
import com.example.data.UserProfile
import com.example.data.formatAlertTime
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.InitialsBadge
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralContainer
import com.example.ui.theme.PillarChurchColor
import com.example.ui.theme.PillarChurchTint
import com.example.ui.theme.PillarHomeworkColor
import com.example.ui.theme.PillarHomeworkTint
import com.example.ui.theme.PillarSchoolColor
import com.example.ui.theme.PillarSchoolTint
import com.example.ui.theme.SuccessLeaf
import com.example.ui.theme.SuccessLeafTint

@Composable
fun CircleAlertsScreen(
    profile: UserProfile?,
    contacts: List<CareContact>,
    alerts: List<ParentTeacherAlert>,
    onAddContact: () -> Unit,
    onDeleteContact: (CareContact) -> Unit,
    onToggleContactPref: (CareContact, Boolean, Boolean) -> Unit,
    onToggleAlertAck: (ParentTeacherAlert) -> Unit,
    onDispatchDigest: () -> Unit,
    onEmailContact: (CareContact) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var notifGranted by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mom, Dad & Teachers",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Alerts & Circle",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                OutlinedButton(
                    onClick = onAddContact,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_contact_header_btn"),
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }

        // Runtime Notification Permission Banner on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable instant device alerts",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Get notified when daily summaries or growth alerts fire.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("enable_notif_btn"),
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // Primary Dispatch Daily Digest Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Automated Daily Summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Scheduled for ${profile?.dailyDigestTime ?: "5:30 PM"} • Threshold below ${profile?.focusThresholdPct ?: 75L}% • ${contacts.size} connected recipient(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onDispatchDigest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dispatch_digest_now_btn"),
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send Daily Digest to Moms, Dads & Teachers")
                    }
                }
            }
        }

        // Care Circle Contacts Section
        item {
            Text(
                text = "Connected Care Circle (${contacts.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (contacts.isEmpty()) {
            item {
                EmptyWorkspaceCard(
                    title = "Add Mom, Dad & Teachers",
                    message = "Connect everyone helping guide learning so daily performance summaries and growth alerts reach the right people.",
                    primaryLabel = "Add Contact",
                    onPrimaryClick = onAddContact,
                    testTagPrefix = "circle_empty",
                )
            }
        } else {
            items(contacts, key = { it.id }) { contact ->
                ContactCard(
                    contact = contact,
                    onTogglePref = { daily, growth -> onToggleContactPref(contact, daily, growth) },
                    onEmail = { onEmailContact(contact) },
                    onDelete = { onDeleteContact(contact) },
                )
            }
        }

        // Notification Feed Section
        item {
            Text(
                text = "Notification History (${alerts.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (alerts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Automatic alerts will appear here whenever a low score triggers a growth check-in or you send a daily digest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
                AlertFeedCard(
                    alert = alert,
                    onToggleAck = { onToggleAlertAck(alert) },
                )
            }
        }
    }
}

@Composable
private fun ContactCard(
    contact: CareContact,
    onTogglePref: (Boolean, Boolean) -> Unit,
    onEmail: () -> Unit,
    onDelete: () -> Unit,
) {
    val (fg, bg) = when (contact.relationEnum) {
        ContactRelation.MOM -> PillarChurchColor to PillarChurchTint
        ContactRelation.DAD -> PillarSchoolColor to PillarSchoolTint
        ContactRelation.TEACHER -> PillarHomeworkColor to PillarHomeworkTint
        ContactRelation.CHURCH_MENTOR -> PillarChurchColor to PillarChurchTint
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                InitialsBadge(
                    name = contact.name,
                    containerColor = bg,
                    contentColor = fg,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${contact.relationEnum.label}${if (contact.email.isNotBlank()) " • ${contact.email}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEmail) {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = "Send update to ${contact.name}",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove ${contact.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = contact.notifyDaily,
                    onClick = { onTogglePref(!contact.notifyDaily, contact.notifyGrowthAlerts) },
                    label = { Text("Daily Digest") },
                )
                FilterChip(
                    selected = contact.notifyGrowthAlerts,
                    onClick = { onTogglePref(contact.notifyDaily, !contact.notifyGrowthAlerts) },
                    label = { Text("Growth Alerts") },
                )
            }
        }
    }
}

@Composable
private fun AlertFeedCard(
    alert: ParentTeacherAlert,
    onToggleAck: () -> Unit,
) {
    val (icon, tint, container) = when (alert.categoryEnum) {
        AlertCategory.GROWTH_ALERT -> Triple(Icons.Outlined.WarningAmber, AlertCoral, AlertCoralContainer.copy(alpha = 0.5f))
        AlertCategory.CELEBRATION -> Triple(Icons.Outlined.Celebration, SuccessLeaf, SuccessLeafTint.copy(alpha = 0.65f))
        AlertCategory.AI_TUTOR_NOTE -> Triple(Icons.Outlined.AutoAwesome, PillarHomeworkColor, PillarHomeworkTint.copy(alpha = 0.6f))
        AlertCategory.DAILY_SUMMARY -> Triple(Icons.Outlined.Summarize, PillarSchoolColor, PillarSchoolTint.copy(alpha = 0.55f))
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleAck),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(color = container, shape = RoundedCornerShape(999.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = alert.categoryEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = formatAlertTime(alert.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Sent to: ${alert.recipientsSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (alert.acknowledged) SuccessLeaf else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (alert.acknowledged) "Reviewed" else "Mark read",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (alert.acknowledged) SuccessLeaf else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
