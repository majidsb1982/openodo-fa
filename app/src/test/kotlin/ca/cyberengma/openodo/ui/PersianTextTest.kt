// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import ca.cyberengma.openodo.core.validation.ValidationErrorCode
import ca.cyberengma.openodo.core.validation.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianTextTest {
    @Test
    fun `every validation error code has a Persian message`() {
        ValidationErrorCode.entries.forEach { code ->
            val text = validationCodeText(code)
            assertTrue(text.isNotBlank())
            assertFalse("untranslated: $code", text.contains(code.name))
            assertFalse("Latin text left: $text", Regex("[A-Za-z]").containsMatchIn(text))
        }
    }

    @Test
    fun `validation errors are joined into one Persian message`() {
        val result = ValidationResult.Error(
            listOf(ValidationErrorCode.FUTURE_DATE, ValidationErrorCode.NEGATIVE_COST),
            "invalid fuel entry",
        )
        val text = validationErrorText(result)!!
        assertTrue(text.contains(validationCodeText(ValidationErrorCode.FUTURE_DATE)))
        assertTrue(text.contains(validationCodeText(ValidationErrorCode.NEGATIVE_COST)))
        assertNull(validationErrorText(ValidationResult.Ok))
    }

    @Test
    fun `importer report codes map to Persian and unknown codes stay`() {
        listOf(
            "MISSING_VEHICLE",
            "INVALID_DATE",
            "INVALID_ODOMETER",
            "INVALID_VOLUME",
            "INVALID_COST",
            "DRIVVO_MISSED_DEFAULT_FALSE",
        ).forEach { code ->
            val text = importCodeText(code)
            assertFalse("untranslated: $code", text == code)
            assertFalse("Latin text left: $text", Regex("[A-Za-z]").containsMatchIn(text))
        }
        assertEquals("NEW_CODE", importCodeText("NEW_CODE"))
    }
}
