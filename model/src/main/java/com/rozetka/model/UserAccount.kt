package com.rozetka.model

import kotlinx.serialization.Serializable

/**
 * Локально сохранённая запись мультиаккаунта.
 * Записи, полученные из getUser.accounts (связанные учебные записи:
 * магистратура/аспирантура), имеют пустые login/password и переключаются
 * только по token.
 */
@Serializable
data class UserAccount(
    val login: String = "",
    val password: String = "",
    val token: String = "",
    val name: String = "",
    val group: String = "",
    val avatar: String = "",
    val userId: Int = 0,
    val guid: String = "",
    val isActive: Boolean = false,
    val degreeLevel: String = "",
    val status: String = "",
    val userStatus: String = ""
)
