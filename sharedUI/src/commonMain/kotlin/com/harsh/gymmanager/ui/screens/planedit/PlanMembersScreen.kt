package com.harsh.gymmanager.ui.screens.planedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harsh.gymmanager.LocalAppDependencies
import com.harsh.gymmanager.presentation.planedit.PlanMembersViewModel
import com.harsh.gymmanager.ui.components.EmptyState
import com.harsh.gymmanager.ui.components.LoadingMark
import com.harsh.gymmanager.ui.components.MemberRow
import com.harsh.gymmanager.ui.components.PushedHeader
import com.harsh.gymmanager.ui.format.formatDayMonth
import com.harsh.gymmanager.ui.format.rememberToday
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.screenGutter
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** The members active on a plan, by name, each opening their page. Reached from Edit plan. */
@Composable
fun PlanMembersScreen(planId: String, onBack: () -> Unit, onOpenMember: (String) -> Unit) {
    val deps = LocalAppDependencies.current
    val vm = viewModel(key = "plan-members-$planId") { PlanMembersViewModel(planId, deps.planUseCases, deps.observePlanMembers) }
    val state by vm.state.collectAsStateWithLifecycle()
    val today = rememberToday()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = MyGymSpace.xl),
        verticalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        item { PushedHeader(stringResource(Res.string.plan_active_members_title), onBack, subtitle = state.planName) }
        if (state.isLoading) item { LoadingMark(Modifier.fillParentMaxHeight(0.5f)) }
        if (!state.isLoading && state.items.isEmpty()) {
            item { EmptyState(MyGymIcons.Users, stringResource(Res.string.plan_no_active_members), stringResource(Res.string.plan_active_members_empty_body)) }
        }
        items(state.items, key = { it.member.memberId }) { item ->
            MemberRow(
                item.member,
                today,
                onClick = { onOpenMember(item.member.memberId) },
                modifier = Modifier.screenGutter(),
                secondary = stringResource(Res.string.ends_on_full, item.endsOn.formatDayMonth()),
            )
        }
    }
}
