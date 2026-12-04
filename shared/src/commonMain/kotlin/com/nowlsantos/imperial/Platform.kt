package com.nowlsantos.imperial

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
