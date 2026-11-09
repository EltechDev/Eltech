package com.rozetka.network

import com.rozetka.model.AppUserData
import com.rozetka.model.AuthModelState
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.Parameters
import java.net.URLEncoder
import java.nio.charset.StandardCharsets


class ApiMethods() : Methods {


    override suspend fun getAppUserData(token: String): AppUserData {
        val encodedToken = URLEncoder.encode(token, StandardCharsets.UTF_8.toString())
        return provideUnsecureHttpClient()
            .get("https://old-e.mospolytech.ru/lk_api.php?getAppData&token=$encodedToken")
            .body()
    }

    override suspend fun singIn(
        login: String,
        password: String
    ): AuthModelState {
        val request = provideUnsecureHttpClient().post("https://old-e.mospolytech.ru/lk_api.php") {
            setBody(
                FormDataContent(
                    Parameters.build {
                        append("ulogin", login)
                        append("upassword", password)
                    }
                )
            )
        }
        return AuthModelState(
            request.status.value,
            if (request.status.value == 200) request.body() else null
        )
    }
}
