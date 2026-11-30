package com.harsh.gymmanager.ui.screens.settings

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.ui.components.Avatar
import com.harsh.gymmanager.ui.components.Badge
import com.harsh.gymmanager.ui.components.BadgeTone
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymIconButton
import com.harsh.gymmanager.ui.components.MyGymSwitch
import com.harsh.gymmanager.ui.components.SectionHeader
import com.harsh.gymmanager.ui.components.SegmentedControl
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymRadius
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme

/*
 * A design mock for #13, rethinking Settings' order and hierarchy. Static: nothing here is wired
 * to real settings; it's only to judge the layout in Android Studio's Design view.
 *
 * Order: who's signed in first, then the gym, messages and alerts, the app's look,
 * and the rest. Each group is one card of compact rows (icon, title, value, ›) rather than a card
 * and a button per setting. Who's signed in shows at the top; Sign out and Delete account are
 * buttons together at the very bottom.
 */

@Composable
private fun SettingsRedesign() {
    val colors = MyGymTheme.colors
    var theme by remember { mutableStateOf("Phone") }
    var language by remember { mutableStateOf("Phone") }
    var morning by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = MyGymSpace.gutter, vertical = MyGymSpace.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            MyGymIconButton(MyGymIcons.ChevronLeft, "Back", {})
            Text("Settings", style = MyGymTheme.typography.screenTitle)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MyGymSpace.gutter)
                .padding(bottom = MyGymSpace.xl),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
        ) {
            // Who's signed in, and the way out, first.
            Group {
                Column(Modifier.padding(MyGymSpace.lg), verticalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
                        Avatar("Gallery Harsh", null, size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Signed in as", style = MyGymTheme.typography.caption, color = colors.inkMuted)
                            Text("galleryharsh1@gmail.com", style = MyGymTheme.typography.bodyStrong, maxLines = 1)
                        }
                    }
                }
            }

            Section("Gym")
            Group {
                Row(
                    Modifier.fillMaxWidth().clickable {}.padding(MyGymSpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
                ) {
                    Avatar("Ameer Mahajan", null, size = 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Ameer Mahajan", style = MyGymTheme.typography.title)
                        Text("Daltonganj", style = MyGymTheme.typography.body, color = colors.inkMuted)
                    }
                    Chevron()
                }
                Divider()
                NavRow(MyGymIcons.Users, "Staff", "Invite staff, choose who can open the gym")
            }

            Section("Messages & alerts")
            Group {
                NavRow(MyGymIcons.MessageCircle, "WhatsApp", "Not connected", badge = "Experimental")
                Divider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = MyGymSpace.lg, vertical = MyGymSpace.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
                ) {
                    IconDot(MyGymIcons.Bell)
                    Column(Modifier.weight(1f)) {
                        Text("Morning update", style = MyGymTheme.typography.bodyStrong)
                        Text("Every day at 8:00 AM", style = MyGymTheme.typography.caption, color = colors.inkMuted)
                    }
                    MyGymSwitch(morning, { morning = it })
                }
            }

            Section("App")
            Group {
                NavRow(MyGymIcons.LayoutGrid, "Home screen", "4 cards shown")
                Divider()
                Column(Modifier.padding(MyGymSpace.lg), verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                    Text("Appearance", style = MyGymTheme.typography.bodyStrong)
                    SegmentedControl(listOf("Phone", "Light", "Dark"), theme, { it?.let { v -> theme = v } }, { it })
                }
                Divider()
                Column(Modifier.padding(MyGymSpace.lg), verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                    Text("Language", style = MyGymTheme.typography.bodyStrong)
                    SegmentedControl(listOf("Phone", "English", "हिन्दी"), language, { it?.let { v -> language = v } }, { it })
                }
            }

            Section("More")
            Group {
                NavRow(MyGymIcons.Sparkles, "Try the demo", "Sample data, in its own space")
                Divider()
                NavRow(MyGymIcons.Home, "My Gym on the web", "The same gym on a laptop")
                Divider()
                NavRow(MyGymIcons.Info, "Privacy policy and terms", null)
            }

            Spacer(Modifier.height(MyGymSpace.md))
            // Far from Sign out on purpose: deleting can't be undone.
            // Leaving the account, together at the end: signing out first, deleting below it.
            MyGymButton("Sign out", {}, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
            MyGymButton("Delete account", {}, Modifier.fillMaxWidth(), kind = ButtonKind.Danger)
            Text(
                "Version 0.1.0",
                Modifier.fillMaxWidth(),
                style = MyGymTheme.typography.caption,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Section(title: String) = SectionHeader(title, Modifier.padding(top = MyGymSpace.md, start = MyGymSpace.xs))

@Composable
private fun Group(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MyGymRadius.cardShape, color = MyGymTheme.colors.surface) {
        Column { content() }
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(start = 64.dp), color = MyGymTheme.colors.line)

@Composable
private fun Chevron() = Icon(MyGymIcons.ChevronRight, contentDescription = null, tint = MyGymTheme.colors.inkMuted, modifier = Modifier.size(20.dp))

@Composable
private fun IconDot(icon: ImageVector) {
    Box(Modifier.size(36.dp).background(MyGymTheme.colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MyGymTheme.colors.onAccentSoft, modifier = Modifier.size(18.dp))
    }
}

/** A tappable row: icon, title, an optional line saying what it's set to, and ›. */
@Composable
private fun NavRow(icon: ImageVector, title: String, value: String?, badge: String? = null) {
    Row(
        Modifier.fillMaxWidth().clickable {}.heightIn(min = 64.dp).padding(horizontal = MyGymSpace.lg, vertical = MyGymSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        IconDot(icon)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                Text(title, style = MyGymTheme.typography.bodyStrong)
                if (badge != null) Badge(badge, BadgeTone.Expiring, showDot = false)
            }
            if (value != null) Text(value, style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
        }
        Chevron()
    }
}

@Preview(name = "Settings redesign · light", widthDp = 412, heightDp = 1400)
@Composable
private fun SettingsRedesignLightPreview() = MyGymTheme(darkTheme = false) { SettingsRedesign() }

@Preview(name = "Settings redesign · dark", widthDp = 412, heightDp = 1400)
@Composable
private fun SettingsRedesignDarkPreview() = MyGymTheme(darkTheme = true) { SettingsRedesign() }
