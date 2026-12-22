package com.jaydippatel.liveweather.contactModule.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetCallLogsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SyncContactsUseCase
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentCardEdge
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class DialerSearchViewModel @Inject constructor(
    observeContactsUseCase: ObserveContactsUseCase,
    private val syncContactsUseCase: SyncContactsUseCase,
    private val getCallLogsUseCase: GetCallLogsUseCase,
    private val dispatchers: ContactDispatcherProvider
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val contactsFlow = MutableStateFlow<List<Contact>>(emptyList())
    private val callLogsFlow = MutableStateFlow<List<CallLogEntry>>(emptyList())
    private val contactsExpandedFlow = MutableStateFlow(true)
    private val recentsExpandedFlow = MutableStateFlow(true)
    private val sourcesLoadedFlow = MutableStateFlow(false)

    private val _uiState = MutableStateFlow<DialerSearchUiState>(DialerSearchUiState.Loading)
    val uiState: StateFlow<DialerSearchUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeContactsUseCase().collect { list ->
                contactsFlow.value = list
            }
        }
        viewModelScope.launch {
            combine(
                queryFlow.debounce(QUERY_DEBOUNCE_MS).distinctUntilChanged(),
                contactsFlow,
                callLogsFlow,
                contactsExpandedFlow,
                recentsExpandedFlow,
                sourcesLoadedFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                buildUiState(
                    rawQuery = values[0] as String,
                    contacts = values[1] as List<Contact>,
                    callLogs = values[2] as List<CallLogEntry>,
                    contactsExpanded = values[3] as Boolean,
                    recentsExpanded = values[4] as Boolean,
                    sourcesLoaded = values[5] as Boolean
                )
            }
                .flowOn(dispatchers.default)
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun refresh(canReadContacts: Boolean, canReadCallLogs: Boolean) {
        viewModelScope.launch {
            if (canReadContacts) {
                syncContactsUseCase(force = false)
            }
            if (canReadCallLogs) {
                val result = getCallLogsUseCase(limit = CALL_LOG_LIMIT)
                if (result is ContactResult.Success) {
                    callLogsFlow.value = result.data
                }
            } else {
                callLogsFlow.value = emptyList()
            }
            sourcesLoadedFlow.value = true
        }
    }

    fun onQueryChanged(value: String) {
        queryFlow.value = value
    }

    fun toggleSection(section: DialerSearchSection) {
        when (section) {
            DialerSearchSection.CONTACTS -> contactsExpandedFlow.value = !contactsExpandedFlow.value
            DialerSearchSection.RECENTS -> recentsExpandedFlow.value = !recentsExpandedFlow.value
        }
    }

    private fun buildUiState(
        rawQuery: String,
        contacts: List<Contact>,
        callLogs: List<CallLogEntry>,
        contactsExpanded: Boolean,
        recentsExpanded: Boolean,
        sourcesLoaded: Boolean
    ): DialerSearchUiState {
        if (!sourcesLoaded && contacts.isEmpty() && callLogs.isEmpty()) {
            return DialerSearchUiState.Loading
        }
        val query = rawQuery.trim()
        val queryDigits = query.filter { it.isDigit() }

        val matchingContacts = if (query.isEmpty()) {
            contacts
        } else {
            contacts.filter { contact -> matchesContact(contact, query, queryDigits) }
        }

        val matchingLogs = if (query.isEmpty()) {
            callLogs
        } else {
            callLogs.filter { entry -> matchesCallLog(entry, query, queryDigits) }
        }

        val groupedLogs = groupConsecutiveLogs(matchingLogs)
        val items = mutableListOf<DialerSearchItem>()

        if (matchingContacts.isNotEmpty()) {
            items += DialerSearchItem.Header(
                section = DialerSearchSection.CONTACTS,
                count = matchingContacts.size,
                isExpanded = contactsExpanded
            )
            if (contactsExpanded) {
                matchingContacts.forEachIndexed { index, contact ->
                    val displayName = contact.name.ifBlank { contact.phoneNumber }
                    items += DialerSearchItem.ContactItem(
                        id = contact.id ?: -(index.toLong() + 1L),
                        name = displayName,
                        number = contact.phoneNumber,
                        photoUri = contact.photoUri,
                        avatarLetter = avatarLetter(displayName),
                        avatarColorRes = avatarColor(displayName),
                        query = query,
                        cardEdge = edgeFor(index, matchingContacts.size)
                    )
                }
            }
        }

        if (groupedLogs.isNotEmpty()) {
            items += DialerSearchItem.Header(
                section = DialerSearchSection.RECENTS,
                count = groupedLogs.size,
                isExpanded = recentsExpanded
            )
            if (recentsExpanded) {
                val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
                val dayTimeFormat = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
                val today = Calendar.getInstance()

                groupedLogs.forEachIndexed { index, (entry, count) ->
                    val title = entry.name?.takeIf { it.isNotBlank() } ?: entry.number
                    val target = Calendar.getInstance().apply { timeInMillis = entry.timestampMillis }
                    val isToday = today.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                        today.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
                    items += DialerSearchItem.RecentItem(
                        id = entry.id,
                        title = title,
                        number = entry.number,
                        callCount = count,
                        timeText = if (isToday) {
                            timeFormat.format(entry.timestampMillis)
                        } else {
                            dayTimeFormat.format(entry.timestampMillis)
                        },
                        detailPrefixRes = detailPrefix(entry.type),
                        subtitleColorRes = subtitleColor(entry.type),
                        directionIconRes = directionIcon(entry.type),
                        photoUri = entry.photoUri,
                        avatarLetter = avatarLetter(title),
                        avatarColorRes = avatarColor(title),
                        isBlocked = entry.type == CallType.BLOCKED,
                        query = query,
                        cardEdge = edgeFor(index, groupedLogs.size)
                    )
                }
            }
        }

        return if (items.isEmpty()) {
            DialerSearchUiState.Empty(query)
        } else {
            DialerSearchUiState.Content(items)
        }
    }

    private fun matchesContact(contact: Contact, query: String, queryDigits: String): Boolean {
        if (contact.name.contains(query, ignoreCase = true)) return true
        if (contact.phoneNumber.contains(query, ignoreCase = true)) return true
        if (contact.phoneNumber2?.contains(query, ignoreCase = true) == true) return true
        if (queryDigits.isEmpty()) return false
        val primaryDigits = contact.phoneNumber.filter { it.isDigit() }
        val secondaryDigits = contact.phoneNumber2.orEmpty().filter { it.isDigit() }
        return primaryDigits.contains(queryDigits) || secondaryDigits.contains(queryDigits)
    }

    private fun matchesCallLog(entry: CallLogEntry, query: String, queryDigits: String): Boolean {
        if (entry.name?.contains(query, ignoreCase = true) == true) return true
        if (entry.number.contains(query, ignoreCase = true)) return true
        if (queryDigits.isEmpty()) return false
        return entry.number.filter { it.isDigit() }.contains(queryDigits)
    }

    private fun groupConsecutiveLogs(logs: List<CallLogEntry>): List<Pair<CallLogEntry, Int>> {
        if (logs.isEmpty()) return emptyList()
        val result = mutableListOf<Pair<CallLogEntry, Int>>()
        var current = logs.first()
        var count = 1
        for (index in 1 until logs.size) {
            val next = logs[index]
            if (current.type == next.type && PhoneNumberNormalizer.areEqual(current.number, next.number)) {
                count += 1
            } else {
                result += current to count
                current = next
                count = 1
            }
        }
        result += current to count
        return result
    }

    private fun edgeFor(index: Int, size: Int): RecentCardEdge = when {
        size == 1 -> RecentCardEdge.SINGLE
        index == 0 -> RecentCardEdge.TOP
        index == size - 1 -> RecentCardEdge.BOTTOM
        else -> RecentCardEdge.MIDDLE
    }

    private fun detailPrefix(type: CallType): Int? = when (type) {
        CallType.MISSED -> R.string.contact_call_missed
        CallType.REJECTED -> R.string.contact_call_rejected
        CallType.BLOCKED -> R.string.contact_call_blocked
        CallType.INCOMING, CallType.OUTGOING -> null
    }

    private fun subtitleColor(type: CallType): Int = when (type) {
        CallType.MISSED, CallType.REJECTED -> R.color.sms_red
        CallType.BLOCKED -> R.color.contact_item_sub_text
        else -> R.color.sms_timestamp
    }

    private fun directionIcon(type: CallType): Int = when (type) {
        CallType.OUTGOING, CallType.BLOCKED -> R.drawable.ic_contact_outgoing
        CallType.MISSED, CallType.REJECTED -> R.drawable.ic_contact_missed
        CallType.INCOMING -> R.drawable.ic_contact_incoming
    }

    private fun avatarLetter(seed: String): String =
        seed.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"

    private fun avatarColor(seed: String): Int =
        AVATAR_COLORS[abs(seed.hashCode()) % AVATAR_COLORS.size]

    private companion object {
        const val QUERY_DEBOUNCE_MS = 150L
        const val CALL_LOG_LIMIT = 200
        val AVATAR_COLORS = intArrayOf(
            R.color.sms_avatar_purple,
            R.color.sms_avatar_pink,
            R.color.sms_avatar_blue,
            R.color.sms_avatar_orange,
            R.color.sms_avatar_red,
            R.color.sms_avatar_cyan
        )
    }
}
