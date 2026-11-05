package mega.privacy.android.navigation.contract

import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NavOptionsTest {

    private data object Destination : NavKey

    @Test
    fun `test that build rejects bringToFront combined with launchSingleTop`() {
        assertThrows<IllegalArgumentException> {
            navOptions {
                bringToFront = true
                launchSingleTop = true
            }
        }
    }

    @Test
    fun `test that build rejects bringToFront combined with popUpTo`() {
        assertThrows<IllegalArgumentException> {
            navOptions {
                bringToFront = true
                popUpTo(Destination::class)
            }
        }
    }

    @Test
    fun `test that build accepts bringToFront on its own`() {
        val underTest = navOptions { bringToFront = true }

        assertThat(underTest.bringToFront).isTrue()
        assertThat(underTest.launchSingleTop).isFalse()
        assertThat(underTest.popUpTo).isNull()
    }

    @Test
    fun `test that build accepts launchSingleTop with popUpTo when bringToFront is off`() {
        val underTest = navOptions {
            launchSingleTop = true
            popUpTo(Destination::class)
        }

        assertThat(underTest.launchSingleTop).isTrue()
        assertThat(underTest.popUpTo).isNotNull()
    }
}
