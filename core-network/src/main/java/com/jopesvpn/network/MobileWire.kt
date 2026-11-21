package com.jopesvpn.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object MobileWire {
    val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class LoginBody(val key: String)

    @Serializable
    data class LoginResponse(
        val token: String,
        val expiresAt: Long,
        val telegramId: Long,
        val name: String? = null,
        val username: String? = null,
    )

    @Serializable
    data class SubscriptionDto(
        val title: String = "",
        val code: String = "",
        val tag: String = "",
        val status: String = "",
        val expiresAt: String? = null,
        val usedBytes: Long = 0,
        val limitBytes: Long? = null,
        val url: String? = null,
        val lastSeen: String? = null,
        val deviceLimit: Int? = null,
        val purchasablePlans: List<String> = emptyList(),
        val botUrl: String? = null,
    )

    @Serializable
    data class PlanTermDto(
        val days: Int = 0,
        val rub: Int = 0,
        val stars: Int = 0,
        val baseRub: Int? = null,
    )

    @Serializable
    data class PlanDto(
        val code: String = "",
        val title: String = "",
        val description: String = "",
        val trafficGb: Int? = null,
        val reset: String = "",
        val terms: List<PlanTermDto> = emptyList(),
    )

    @Serializable
    data class PlansDto(
        val plans: List<PlanDto> = emptyList(),
        val botUrl: String? = null,
    )

    @Serializable
    data class VersionDto(
        val versionName: String = "",
        val versionCode: Int = 0,
        val minVersionCode: Int = 0,
        val url: String = "",
        val sha256: String = "",
        val notes: String = "",
    )

    @Serializable
    data class ErrorDto(val detail: String? = null, val error: String? = null)
}
