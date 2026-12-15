package andromedvn.logscope.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(LogScopeColors.Surface)
            .border(1.dp, LogScopeColors.Border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
fun AppMonogram(label: String, modifier: Modifier = Modifier) {
    val words = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val text = when {
        label.length <= 3 -> label.uppercase()
        words.size > 1 -> words.take(2).joinToString("") { it.first().uppercase() }
        else -> label.take(2).uppercase()
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(LogScopeColors.SurfaceStrong)
            .border(1.dp, LogScopeColors.Border, RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = LogScopeColors.AccentStrong)
    }
}

@Composable
fun WarmButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, leadingDot: Boolean = false) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = LogScopeColors.Accent,
            contentColor = LogScopeColors.OnAccent,
        ),
    ) {
        if (leadingDot) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(LogScopeColors.OnAccent))
                Text(text, fontWeight = FontWeight.Bold)
            }
        } else {
            Text(text, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun WarmOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, leadingIcon: ImageVector? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LogScopeColors.Text),
        border = BorderStroke(1.dp, LogScopeColors.Border),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun WarmSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LogScopeColors.Accent,
            unfocusedBorderColor = LogScopeColors.Border,
            focusedTextColor = LogScopeColors.Text,
            unfocusedTextColor = LogScopeColors.Text,
            focusedPlaceholderColor = LogScopeColors.Faint,
            unfocusedPlaceholderColor = LogScopeColors.Faint,
        ),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(vertical = 7.dp),
        style = MaterialTheme.typography.labelMedium,
        color = LogScopeColors.Faint,
    )
}

@Composable
fun SmallBadge(text: String, color: Color = LogScopeColors.Muted) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(LogScopeColors.SurfaceRaised)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color,
    )
}


@Composable
fun LogScopeBottomNav(selected: String, onApps: () -> Unit, onIncidents: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(LogScopeColors.Surface).navigationBarsPadding().padding(horizontal = 12.dp)) {
        TextButton(onClick = onApps, modifier = Modifier.weight(1f).heightIn(min = 58.dp)) {
            Text("[ ]  Apps", color = if (selected == "apps") LogScopeColors.AccentStrong else LogScopeColors.Faint)
        }
        TextButton(onClick = onIncidents, modifier = Modifier.weight(1f).heightIn(min = 58.dp)) {
            Text("!  Incidents", color = if (selected == "incidents") LogScopeColors.AccentStrong else LogScopeColors.Faint)
        }
    }
}

@Composable
fun VerticalSpace(height: Int) {
    Spacer(Modifier.height(height.dp))
}

/** Square icon-only back control using the real Material back arrow. */
@Composable
fun BackIconButton(onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp).semantics { this.contentDescription = description },
    ) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = LogScopeColors.Text)
    }
}

/** Back control that pairs the Material back arrow with a readable label. */
@Composable
fun BackButton(onClick: () -> Unit, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.heightIn(min = 48.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = LogScopeColors.Text)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = LogScopeColors.Text)
    }
}
