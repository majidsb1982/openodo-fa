// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import ca.cyberengma.openodo.core.validation.ValidationErrorCode
import ca.cyberengma.openodo.core.validation.ValidationResult

/** Persian text for validation error codes shown in forms. */
internal fun validationErrorText(result: ValidationResult): String? = when (result) {
    is ValidationResult.Error -> result.codes.joinToString("، ") { validationCodeText(it) }
        .ifBlank { "اطلاعات واردشده درست نیست" }
    else -> null
}

internal fun validationCodeText(code: ValidationErrorCode): String = when (code) {
    ValidationErrorCode.MISSING_MEASUREMENT -> "مقدار سوخت یا انرژی را وارد کنید"
    ValidationErrorCode.BOTH_MEASUREMENTS -> "فقط یکی از حجم یا انرژی را وارد کنید"
    ValidationErrorCode.NON_POSITIVE_MEASUREMENT -> "مقدار باید بزرگ‌تر از صفر باشد"
    ValidationErrorCode.NEGATIVE_COST -> "هزینه نباید منفی باشد"
    ValidationErrorCode.NO_LINE_ITEMS -> "حداقل یک سرویس انتخاب کنید"
    ValidationErrorCode.FUTURE_DATE -> "تاریخ نمی‌تواند بعد از امروز باشد"
    ValidationErrorCode.NO_INTERVAL -> "حداقل یک بازه ماه یا مسافت وارد کنید"
    ValidationErrorCode.NON_POSITIVE_INTERVAL -> "بازه باید بزرگ‌تر از صفر باشد"
    ValidationErrorCode.NEGATIVE_DISTANCE -> "مسافت نباید منفی باشد"
    ValidationErrorCode.ODOMETER_DECREASED -> "کیلومترشمار از بیشترین مقدار قبلی کمتر است"
}

/** Persian text for importer report codes. Unknown codes stay unchanged. */
internal fun importCodeText(code: String): String = when (code) {
    "MISSING_VEHICLE" -> "بخش خودرو پیدا نشد"
    "INVALID_DATE" -> "تاریخ نامعتبر است"
    "INVALID_ODOMETER" -> "کیلومترشمار نامعتبر است"
    "INVALID_VOLUME" -> "حجم سوخت نامعتبر است"
    "INVALID_COST" -> "هزینه نامعتبر است"
    "INVALID_TYPE" -> "نوع هزینه نامعتبر است"
    "DRIVVO_MISSED_DEFAULT_FALSE" -> "ستون سوخت‌گیری از دست‌رفته وجود ندارد؛ نادرست ثبت شد"
    else -> code
}
