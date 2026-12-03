package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object LedgerRoute

@Serializable
data object BudgetsRoute

@Serializable
data object SettingsRoute

@Serializable
data class PartyDetailRoute(val partyId: Long)

@Serializable
data object PrivacyPolicyRoute
