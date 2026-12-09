package ir.padino.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {
    @Test
    fun normalizesIranianPhoneFormats() {
        assertEquals("09123456789", normalizeIranPhone("09123456789"))
        assertEquals("09123456789", normalizeIranPhone("+98 912 345 6789"))
        assertEquals("09123456789", normalizeIranPhone("00989123456789"))
        assertEquals("09123456789", normalizeIranPhone("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("09123456789", normalizeIranPhone("٠٩١٢٣٤٥٦٧٨٩"))
    }

    @Test
    fun rejectsInvalidPhone() {
        assertNull(normalizeIranPhone("12345"))
        assertNull(normalizeIranPhone("0912345678"))
        assertNull(normalizeIranPhone("08123456789"))
    }

    @Test
    fun mapsAdStatusesToPersianLabels() {
        assertEquals("تکمیل اولیه؛ در انتظار بررسی", adStatusLabel("client_rewarded"))
        assertEquals("به کیف پول منتقل شده", adStatusLabel("released"))
    }

    @Test
    fun mapsWithdrawalStatusesToPersianLabels() {
        assertEquals("در انتظار بررسی مالی", withdrawalStatusLabel("pending_review"))
        assertEquals("پرداخت شده", withdrawalStatusLabel("paid"))
    }
}
