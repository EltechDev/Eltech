package com.rozetka.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Элемент массива accounts из getUser: учебная запись человека
 * (бакалавриат / магистратура / аспирантура). Её token можно
 * использовать для переключения контекста без повторного входа.
 */
@Serializable
data class UserAccountEntry(
    @SerialName("user_status")
    val userStatus: String = "",
    @SerialName("fio")
    val fio: String = "",
    @SerialName("status")
    val status: String = "",
    @SerialName("group")
    val group: String = "",
    @SerialName("course")
    val course: String = "",
    @SerialName("educationForm")
    val educationForm: String = "",
    @SerialName("finance")
    val finance: String = "",
    @SerialName("degreeLevel")
    val degreeLevel: String = "",
    @SerialName("token")
    val token: String = "",
    @SerialName("jwt")
    val jwt: String? = null,
    @SerialName("jwt_refresh")
    val jwtRefresh: String? = null
)
