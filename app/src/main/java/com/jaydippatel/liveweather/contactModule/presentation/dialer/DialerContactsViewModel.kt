package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SyncContactsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DialerContactsViewModel @Inject constructor(
    observeContactsUseCase: ObserveContactsUseCase,
    private val syncContactsUseCase: SyncContactsUseCase
) : ViewModel() {

    private var contacts: List<Contact> = emptyList()
    private var account: String = ALL
    private var favoritesOnly: Boolean = false
    private var syncing: Boolean = false

    private val _uiState = MutableStateFlow(DialerContactsUiState())
    val uiState: StateFlow<DialerContactsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeContactsUseCase().collect { list ->
                contacts = list
                publish()
            }
        }
    }

    fun sync() {
        if (syncing) return
        syncing = true
        publish()
        viewModelScope.launch {
            syncContactsUseCase(force = contacts.isEmpty())
            syncing = false
            publish()
        }
    }

    fun onAccountSelected(name: String) {
        account = name
        publish()
    }

    fun onFavoritesToggled() {
        favoritesOnly = !favoritesOnly
        publish()
    }

    private fun publish() {
        val accounts = listOf(ALL) + contacts.map { it.storageLocation }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val filtered = contacts.filter { contact ->
            val accountMatch = account == ALL || contact.storageLocation.equals(account, ignoreCase = true)
            val favoriteMatch = !favoritesOnly || contact.isFavorite
            accountMatch && favoriteMatch
        }
        _uiState.value = DialerContactsUiState(
            isLoading = syncing && contacts.isEmpty(),
            accountLabel = account,
            accounts = accounts,
            favoritesOnly = favoritesOnly,
            rows = buildRows(filtered),
            isEmpty = !syncing && filtered.isEmpty()
        )
    }

    private fun buildRows(source: List<Contact>): List<DialerContactRow> {
        val rows = mutableListOf<DialerContactRow>()
        val favorites = source.filter { it.isFavorite }.sortedBy { it.name.lowercase() }
        if (favorites.isNotEmpty()) {
            rows += DialerContactRow.Section(favorite = true, letter = "")
            rows += people(favorites)
        }
        val others = source.filterNot { it.isFavorite }
        val grouped = others.groupBy { sectionLetter(it.name) }
        grouped.keys.sortedWith(compareBy { if (it == "#") "{" else it }).forEach { letter ->
            val people = grouped.getValue(letter).sortedBy { it.name.lowercase() }
            rows += DialerContactRow.Section(favorite = false, letter = letter)
            rows += people(people)
        }
        if (rows.isNotEmpty()) {
            rows += DialerContactRow.Spacer
        }
        return rows
    }

    private fun people(contacts: List<Contact>): List<DialerContactRow.Person> {
        return contacts.mapIndexed { index, contact ->
            val edge = when {
                contacts.size == 1 -> RecentCardEdge.SINGLE
                index == 0 -> RecentCardEdge.TOP
                index == contacts.lastIndex -> RecentCardEdge.BOTTOM
                else -> RecentCardEdge.MIDDLE
            }
            DialerContactRow.Person(
                id = contact.id ?: 0L,
                name = contact.name.ifBlank { contact.phoneNumber },
                number = contact.phoneNumber,
                photoUri = contact.photoUri,
                edge = edge
            )
        }
    }

    private fun sectionLetter(name: String): String {
        val first = name.trim().firstOrNull()?.uppercaseChar() ?: return "#"
        return if (first in 'A'..'Z') first.toString() else "#"
    }

    companion object {
        const val ALL = "All Contacts"
    }
}

data class DialerContactsUiState(
    val isLoading: Boolean = false,
    val accountLabel: String = DialerContactsViewModel.ALL,
    val accounts: List<String> = listOf(DialerContactsViewModel.ALL),
    val favoritesOnly: Boolean = false,
    val rows: List<DialerContactRow> = emptyList(),
    val isEmpty: Boolean = false
)

sealed interface DialerContactRow {
    data object Spacer : DialerContactRow
    data class Section(val favorite: Boolean, val letter: String) : DialerContactRow
    data class Person(
        val id: Long,
        val name: String,
        val number: String,
        val photoUri: String?,
        val edge: RecentCardEdge
    ) : DialerContactRow
}
