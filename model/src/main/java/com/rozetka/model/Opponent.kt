package com.rozetka.model


import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Opponent(
    @SerialName("avatar")
    val avatar: String? = null,
    @SerialName("data")
    val `data`: String? = null,
    @SerialName("id")
    val id: String,
    @SerialName("name")
    val name: String,
    @SerialName("status")
    val status: String? = null
)
