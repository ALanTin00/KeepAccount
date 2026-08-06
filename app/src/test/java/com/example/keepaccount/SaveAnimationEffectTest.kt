package com.example.keepaccount

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveAnimationEffectTest {
    @Test
    fun missingOrUnknownPreferenceUsesCannonGundam() {
        assertEquals(SaveAnimationEffect.CANNON_GUNDAM, SaveAnimationEffect.fromPreference(null))
        assertEquals(SaveAnimationEffect.CANNON_GUNDAM, SaveAnimationEffect.fromPreference("unknown"))
    }

    @Test
    fun everyEffectRoundTripsThroughItsStablePreferenceValue() {
        SaveAnimationEffect.entries.forEach { effect ->
            assertEquals(effect, SaveAnimationEffect.fromPreference(effect.preferenceValue))
        }
    }
}
