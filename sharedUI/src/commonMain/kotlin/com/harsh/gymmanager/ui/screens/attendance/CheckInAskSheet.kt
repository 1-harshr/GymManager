package com.harsh.gymmanager.ui.screens.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.presentation.CheckInPrompt
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.MyGymBottomSheet
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * Asked before checking in someone with no membership or one that has ended: add a membership
 * first, or check them in anyway. Dismissing it does neither.
 */
@Composable
fun CheckInAskSheet(
    prompt: CheckInPrompt,
    onAddMembership: () -> Unit,
    onCheckInAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = if (prompt.status == MembershipStatus.EXPIRED) Res.string.check_in_ask_expired_title else Res.string.check_in_ask_no_plan_title
    MyGymBottomSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(stringResource(title, prompt.name), style = MyGymTheme.typography.title)
            Text(stringResource(Res.string.check_in_ask_body), style = MyGymTheme.typography.body, color = MyGymTheme.colors.inkMuted)
        }
        MyGymButton(stringResource(Res.string.add_membership), onClick = onAddMembership, modifier = Modifier.fillMaxWidth())
        MyGymButton(stringResource(Res.string.check_in_anyway), onClick = onCheckInAnyway, modifier = Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
    }
}
