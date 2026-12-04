package com.nowlsantos.imperial.ui.component

import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.media_icon
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.imperial.utils.resolveDrawableByName
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
