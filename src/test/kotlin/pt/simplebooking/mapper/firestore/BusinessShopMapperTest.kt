package pt.simplebooking.mapper.firestore

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BusinessShopMapperTest {

    @Test
    fun shouldReadPremiumStatusFromBusinessMap() {
        val business = BusinessShopMapper.fromMap(
            id = "business-1",
            map = mapOf("isPremium" to true)
        )

        assertTrue(business.isPremium)
    }

    @Test
    fun shouldDefaultPremiumStatusToFalseWhenMissing() {
        val business = BusinessShopMapper.fromMap(
            id = "business-1",
            map = emptyMap()
        )

        assertFalse(business.isPremium)
    }
}
