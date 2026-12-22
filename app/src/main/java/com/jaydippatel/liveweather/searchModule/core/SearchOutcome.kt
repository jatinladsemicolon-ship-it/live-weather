package com.jaydippatel.liveweather.searchModule.core

sealed interface SearchError {
    data class DatabaseError(val message: String? = null) : SearchError
    data class Unknown(val message: String? = null) : SearchError
}

sealed interface SearchOutcome<out T> {
    data class Success<out T>(val data: T) : SearchOutcome<T>
    data class Error(val error: SearchError) : SearchOutcome<Nothing>
}
