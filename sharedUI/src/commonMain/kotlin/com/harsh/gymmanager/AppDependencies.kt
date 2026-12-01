package com.harsh.gymmanager

import androidx.compose.runtime.staticCompositionLocalOf
import com.harsh.gymmanager.domain.assistant.GymAssistant
import com.harsh.gymmanager.domain.digest.MorningDigestUseCase
import com.harsh.gymmanager.domain.insights.ObserveInsightsUseCase
import com.harsh.gymmanager.domain.insights.WriteBriefUseCase
import com.harsh.gymmanager.domain.suggestions.SuggestionsUseCase
import com.harsh.gymmanager.domain.repository.GymSync
import com.harsh.gymmanager.domain.usecase.AttendanceUseCases
import com.harsh.gymmanager.domain.usecase.InboxUseCases
import com.harsh.gymmanager.domain.messaging.MessagingUseCases
import com.harsh.gymmanager.domain.usecase.BulkRenewUseCase
import com.harsh.gymmanager.domain.usecase.ImportMembersUseCase
import com.harsh.gymmanager.domain.usecase.MemberUseCases
import com.harsh.gymmanager.domain.usecase.MembershipUseCases
import com.harsh.gymmanager.domain.usecase.ObserveDashboardUseCase
import com.harsh.gymmanager.domain.usecase.ObserveMemberDetailUseCase
import com.harsh.gymmanager.domain.usecase.ObservePlanMembersUseCase
import com.harsh.gymmanager.domain.usecase.PaymentUseCases
import com.harsh.gymmanager.domain.usecase.PlanUseCases
import com.harsh.gymmanager.domain.usecase.SettingsUseCases
import com.harsh.gymmanager.domain.whatsapp.WhatsAppMessaging
import com.harsh.gymmanager.domain.whatsapp.WhatsAppScheduler
import com.harsh.gymmanager.ui.notifications.MorningUpdateScheduler

/** What the screens and voice assistants need from the app; each platform provides it. */
interface AppDependencies {
    val memberUseCases: MemberUseCases
    val planUseCases: PlanUseCases
    val membershipUseCases: MembershipUseCases
    val paymentUseCases: PaymentUseCases
    val attendance: AttendanceUseCases
    val observeDashboard: ObserveDashboardUseCase
    val observeMemberDetail: ObserveMemberDetailUseCase
    val observePlanMembers: ObservePlanMembersUseCase
    val bulkRenew: BulkRenewUseCase
    val importMembers: ImportMembersUseCase
    val settingsUseCases: SettingsUseCases
    val messaging: MessagingUseCases
    val assistant: GymAssistant
    val morningDigest: MorningDigestUseCase
    val morningUpdates: MorningUpdateScheduler
    val insights: ObserveInsightsUseCase
    val brief: WriteBriefUseCase
    val inbox: InboxUseCases
    val suggestions: SuggestionsUseCase
    val whatsApp: WhatsAppMessaging
    val whatsAppScheduler: WhatsAppScheduler

    /** Reads the gym's records from the server again, for pull to refresh; null when they live on the phone, as in demo mode. */
    val sync: GymSync? get() = null
}

val LocalAppDependencies = staticCompositionLocalOf<AppDependencies> { error("AppDependencies not provided") }
