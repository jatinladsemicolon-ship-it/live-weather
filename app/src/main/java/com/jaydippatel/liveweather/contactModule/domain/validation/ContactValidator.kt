package com.jaydippatel.liveweather.contactModule.domain.validation

import com.jaydippatel.liveweather.contactModule.core.ContactConstants
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.ContactValidationFailureReason
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactValidator @Inject constructor() {

    fun validateContact(contact: Contact): ContactResult<Unit> {
        if (contact.name.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_NAME)
            )
        }
        if (contact.phoneNumber.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return ContactResult.Success(Unit)
    }

    fun validateSpeedDial(key: Int, number: String): ContactResult<Unit> {
        if (key !in ContactConstants.SPEED_DIAL_MIN_KEY..ContactConstants.SPEED_DIAL_MAX_KEY) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.INVALID_SPEED_DIAL_KEY)
            )
        }
        if (number.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return ContactResult.Success(Unit)
    }
}
