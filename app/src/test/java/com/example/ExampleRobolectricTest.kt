package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExampleRobolectricTest {
    @Test
    fun appResourcesLoadCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Vel Xerox", context.getString(R.string.app_name))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_vel_xerox_logo))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.img_natural_sky_bg_1796752570200))
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.img_real_print_shop_1796752572832))
    }
}
