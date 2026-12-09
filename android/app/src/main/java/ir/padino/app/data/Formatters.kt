package ir.padino.app.data

import java.text.NumberFormat
import java.util.Locale

fun normalizeIranPhone(raw: String): String? {
    val digits = raw.mapNotNull { char ->
        when (char) {
            in '0'..'9' -> char
            in '۰'..'۹' -> ('0'.code + (char.code - '۰'.code)).toChar()
            in '٠'..'٩' -> ('0'.code + (char.code - '٠'.code)).toChar()
            else -> null
        }
    }.joinToString("")

    val normalized = when {
        digits.startsWith("0098") -> "0" + digits.drop(4)
        digits.startsWith("98") && digits.length == 12 -> "0" + digits.drop(2)
        digits.startsWith("9") && digits.length == 10 -> "0$digits"
        else -> digits
    }
    return normalized.takeIf { it.matches(Regex("^09\\d{9}$")) }
}

fun formatToman(amount: Long): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("fa-IR")).format(amount) + " تومان"

fun adStatusLabel(status: String): String = when (status) {
    "created" -> "ایجاد شده"
    "started" -> "در حال اجرا"
    "client_rewarded" -> "تکمیل اولیه؛ در انتظار بررسی"
    "verified_pending" -> "تأیید اولیه؛ در انتظار تطبیق مالی"
    "released" -> "به کیف پول منتقل شده"
    "rejected" -> "تأیید نشده"
    else -> status
}

fun withdrawalStatusLabel(status: String): String = when (status) {
    "pending_review" -> "در انتظار بررسی مالی"
    "approved" -> "تأیید شده؛ در صف پرداخت"
    "rejected" -> "رد شده و موجودی آزاد شده"
    "paid" -> "پرداخت شده"
    else -> status
}
