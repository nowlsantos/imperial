package com.nowlsantos.imperial.ui.component

import androidx.compose.ui.graphics.ColorFilter
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.controls_icon
import com.nowlsantos.imperial.resources.dining_ordering_icon
import com.nowlsantos.imperial.resources.gs_airport_flight_icon
import com.nowlsantos.imperial.resources.media_icon
import com.nowlsantos.imperial.resources.penchat
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.imperial.ui.theme.DarkImperialColors
import com.nowlsantos.imperial.ui.theme.LightImperialColors
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.resolveDrawableByName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IconUtilsTest {

    @Test
    fun resolveDrawableByName_resolves_exact_matching_drawables() {
        val res = resolveDrawableByName("media")
        assertEquals(Res.drawable.media_icon, res)
    }

    @Test
    fun resolveDrawableByName_falls_back_to_services_icon_if_not_found() {
        val res = resolveDrawableByName("Unknown Mystery Service")
        assertEquals(Res.drawable.services_icon, res)
    }

    @Test
    fun iconColorFilter_adapts_monochrome_icons_for_light_and_dark_themes() {
        assertNull(iconColorFilter(Res.drawable.dining_ordering_icon, DarkImperialColors))
        assertEquals(
            ColorFilter.tint(LightImperialColors.textPrimary),
            iconColorFilter(Res.drawable.dining_ordering_icon, LightImperialColors)
        )

        assertNull(iconColorFilter(Res.drawable.controls_icon, DarkImperialColors))
        assertEquals(
            ColorFilter.tint(LightImperialColors.accentGold),
            iconColorFilter(Res.drawable.controls_icon, LightImperialColors)
        )

        assertEquals(
            ColorFilter.tint(DarkImperialColors.textPrimary),
            iconColorFilter(Res.drawable.gs_airport_flight_icon, DarkImperialColors)
        )
        assertNull(iconColorFilter(Res.drawable.gs_airport_flight_icon, LightImperialColors))

        assertNull(iconColorFilter(Res.drawable.penchat, DarkImperialColors))
        assertNull(iconColorFilter(Res.drawable.penchat, LightImperialColors))
    }
}
