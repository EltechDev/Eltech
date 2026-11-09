package com.rozetka.presentation.ui.createApplication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.util.StringObject
import com.rozetka.model.CreateApplicationUiState
import com.rozetka.model.DivisionsAllX
import kotlinx.coroutines.CancellationException
import com.rozetka.network.MospolytechMethods
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SubmitApplicationState {
    data object Idle : SubmitApplicationState
    data object Loading : SubmitApplicationState
    data class Success(val message: String) : SubmitApplicationState
    data class Error(val message: String) : SubmitApplicationState
}

class CreateApplicationViewModel(
    private val repository: MospolytechMethods
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CreateApplicationUiState(
            phone = "",
            email = "",
            comment = "",
            deliveryMethod = "в электронном виде",
            mfcBranch = "Отделение «На Прянишникова»",
            selectedDepartmentId = "",
            subject = "",
            body = "",
            majorCode = "",
            majorName = "",
            eduForm = "",
            budgetBasis = "",
            supportReasonType = "",
            supportReasonText = "",
            tradeUnionTicket = "",
            paymentMethod = "на карту",
            bankAccount = "",
            placeOfDemand = "по месту требования",
            numCopies = "1",
            attachedFiles = emptyList()
        )
    )
    val uiState = _uiState.asStateFlow()

    private val _departments = MutableStateFlow<List<DivisionsAllX>>(emptyList())
    val departments = _departments.asStateFlow()
    private val _prefillError = MutableStateFlow<String?>(null)
    val prefillError = _prefillError.asStateFlow()
    private var phoneEdited = false
    private var emailEdited = false

    init {
        val token = StringObject.ApiToken
        if (token.isNotBlank()) {
            viewModelScope.launch {
                try {
                    val user = repository.getUserInfo(token).user
                    _uiState.update {
                        it.copy(
                            phone = if (phoneEdited) it.phone else user.phone,
                            email = if (emailEdited) it.email else user.email
                        )
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    _prefillError.update { previous ->
                        listOfNotNull(previous, "Не удалось заполнить контакты: ${e.toUserMessage()}")
                            .joinToString("\n")
                    }
                }
            }
            viewModelScope.launch {
                try {
                    val departments = repository.getAppData(token).divisionsAll
                    _departments.value = departments
                    departments.singleOrNull()?.let { department ->
                        _uiState.update {
                            if (it.selectedDepartmentId.isBlank()) it.copy(selectedDepartmentId = department.id) else it
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    _prefillError.update { previous ->
                        listOfNotNull(previous, "Не удалось загрузить подразделения: ${e.toUserMessage()}")
                            .joinToString("\n")
                    }
                }
            }
        }
    }

    private val _submitState = MutableStateFlow<SubmitApplicationState>(SubmitApplicationState.Idle)
    val submitState = _submitState.asStateFlow()

    fun updatePhone(v: String) { phoneEdited = true; _uiState.update { it.copy(phone = v) } }
    fun updateEmail(v: String) { emailEdited = true; _uiState.update { it.copy(email = v) } }
    fun updateComment(v: String) = _uiState.update { it.copy(comment = v) }
    fun updateDepartment(v: String) = _uiState.update { it.copy(selectedDepartmentId = v) }
    fun updateSubject(v: String) = _uiState.update { it.copy(subject = v) }
    fun updateBody(v: String) = _uiState.update { it.copy(body = v) }
    fun updateDelivery(v: String) = _uiState.update { it.copy(deliveryMethod = v) }
    fun updatePlace(v: String) = _uiState.update { it.copy(placeOfDemand = v) }
    fun updateCopies(v: String) = _uiState.update { it.copy(numCopies = v) }
    fun updateBankAccount(v: String) = _uiState.update { it.copy(bankAccount = v) }

    fun addFile(name: String) = _uiState.update { it.copy(attachedFiles = it.attachedFiles + name) }
    fun removeFile(name: String) = _uiState.update { it.copy(attachedFiles = it.attachedFiles - name) }
    fun clearSubmitState() { _submitState.value = SubmitApplicationState.Idle }

    private fun technicalId(routeId: String): String = when (routeId) {
        "arbitrary-request" -> "free_request"
        "student-status" -> "status_regular"
        "certificate-of-attendance" -> "obuch"
        "financial-support" -> "pr_donate"
        "social-agencies" -> "status_sobes"
        "paper-call" -> "sprvizov"
        "retake-for-diploma" -> "dipl_otl"
        "changing-personal-data" -> "pers_data"
        "restoring-the-magnetic-pass" -> "propusk_restore"
        "clarification-of-passport-data" -> "passport_data"
        "state-accreditation" -> "okid_licakkred"
        "holidays-after-training" -> "crs_vacations"
        "provision-academic-leave" -> "crs_academvac"
        "exit-academic-leave" -> "crs_academvexit"
        "independently-deducted" -> "crs_expulsion"
        "extension-attestation" -> "crs_attestat"
        else -> routeId
    }

    fun submit(routeId: String, token: String = StringObject.ApiToken) {
        if (_submitState.value is SubmitApplicationState.Loading) return
        if (token.isBlank()) {
            _submitState.value = SubmitApplicationState.Error("Сессия истекла — войдите заново")
            return
        }

        val state = _uiState.value
        val technicalId = technicalId(routeId)
        if (technicalId == "free_request" && state.selectedDepartmentId.isBlank()) {
            _submitState.value = SubmitApplicationState.Error("Выберите подразделение для обращения")
            return
        }
        val params = mutableMapOf(
            "tel" to state.phone,
            "email" to state.email,
            "user_comment" to state.comment,
        )

        when (technicalId) {
            "free_request" -> {
                params["structural-subdivision"] = state.selectedDepartmentId
                params["subject_appeal"] = state.subject
                params["essence"] = state.body
            }

            "status_regular", "obuch", "status_sobes", "sprvizov",
            "dipl_otl", "pers_data", "propusk_restore", "passport_data",
            "okid_licakkred", "crs_vacations", "crs_academvac", "crs_academvexit",
            "crs_expulsion", "crs_attestat" -> {
                params["trgtplace"] = state.deliveryMethod
                params["place"] = state.placeOfDemand
                params["num_copies"] = state.numCopies
            }

            "pr_donate" -> {
                params["debit_card"] = state.bankAccount
                params["payment_method"] = state.paymentMethod
            }
        }

        _submitState.value = SubmitApplicationState.Loading
        viewModelScope.launch {
            try {
                val response = repository.sendApplicationData(technicalId, token, params)
                _submitState.value = if (
                    response.result.equals("success", true) ||
                    response.result.equals("ok", true)
                ) {
                    SubmitApplicationState.Success("Заявка отправлена")
                } else {
                    SubmitApplicationState.Error(
                        response.errorText ?: "Не удалось отправить заявку (${response.result})"
                    )
                }
            } catch (e: Exception) {
                _submitState.value = SubmitApplicationState.Error(
                    e.toUserMessage()
                )
            }
        }
    }
}
