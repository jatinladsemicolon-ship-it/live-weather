package com.jaydippatel.liveweather.smsModule.presentation.group

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddGroupMembersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteGroupUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveGroupsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RemoveGroupMemberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RenameGroupUseCase
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class GroupDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeGroupsUseCase: ObserveGroupsUseCase,
    private val renameGroupUseCase: RenameGroupUseCase,
    private val addGroupMembersUseCase: AddGroupMembersUseCase,
    private val removeGroupMemberUseCase: RemoveGroupMemberUseCase,
    private val deleteGroupUseCase: DeleteGroupUseCase
) : ViewModel() {

    val groupId: String = savedStateHandle.get<String>(GroupDetailsActivity.EXTRA_GROUP_ID).orEmpty()

    private val _uiState = MutableStateFlow(
        GroupDetailsUiState(
            title = savedStateHandle.get<String>(GroupDetailsActivity.EXTRA_TITLE).orEmpty()
        )
    )
    val uiState: StateFlow<GroupDetailsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GroupDetailsEvent>()
    val events: SharedFlow<GroupDetailsEvent> = _events.asSharedFlow()

    private var sawGroup = false

    init {
        if (groupId.isNotBlank()) {
            viewModelScope.launch {
                observeGroupsUseCase().collect { groups ->
                    val group = groups.firstOrNull { it.id == groupId }
                    if (group == null) {
                        if (sawGroup || groups.isNotEmpty()) {
                            _events.emit(GroupDetailsEvent.Closed)
                        }
                    } else {
                        sawGroup = true
                        _uiState.value = GroupDetailsUiState(
                            title = group.name,
                            members = group.members.map { member ->
                                val name = member.displayName.ifBlank { member.phoneNumber }
                                GroupMemberUi(
                                    id = member.id,
                                    name = name,
                                    number = member.phoneNumber,
                                    initial = SelectContactMapper.initial(name),
                                    avatarColorRes = SelectContactMapper.avatarColor(name, colored = true)
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    fun rename(name: String) {
        viewModelScope.launch {
            emitResult(renameGroupUseCase(groupId, name))
        }
    }

    fun addMembers(names: List<String>, numbers: List<String>) {
        val members = numbers.mapIndexedNotNull { index, number ->
            val phone = number.trim()
            if (phone.isEmpty()) return@mapIndexedNotNull null
            SmsGroupMember(
                id = "",
                groupId = groupId,
                displayName = names.getOrNull(index).orEmpty().ifBlank { phone },
                phoneNumber = phone
            )
        }
        if (members.isEmpty()) return
        viewModelScope.launch {
            emitResult(addGroupMembersUseCase(groupId, members))
        }
    }

    fun removeMember(memberId: String) {
        viewModelScope.launch {
            emitResult(removeGroupMemberUseCase(groupId, memberId))
        }
    }

    fun deleteGroup() {
        viewModelScope.launch {
            emitResult(deleteGroupUseCase(groupId))
        }
    }

    fun existingNumbers(): ArrayList<String> =
        ArrayList(_uiState.value.members.map { it.number })

    private suspend fun emitResult(result: SmsResult<Unit>) {
        val event = when (result) {
            is SmsResult.Success -> return
            is SmsResult.Error -> when (val error = result.error) {
                is SmsError.ValidationError -> when (error.reason) {
                    ValidationFailureReason.EMPTY_CONTENT -> GroupDetailsEvent.NameRequired
                    ValidationFailureReason.DUPLICATE_ENTRY -> GroupDetailsEvent.DuplicateMember
                    else -> GroupDetailsEvent.UpdateFailed
                }
                else -> GroupDetailsEvent.UpdateFailed
            }
        }
        _events.emit(event)
    }
}
