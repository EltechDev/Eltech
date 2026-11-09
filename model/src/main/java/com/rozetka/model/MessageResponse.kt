package com.rozetka.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageResponse(
    @SerialName("result")
    val result: String = "",

    @SerialName("id")
    val id: String = "",

    @SerialName("error_text")
    val errorText: String? = null,

    @SerialName("request_code")
    val requestCode: String? = null,
)