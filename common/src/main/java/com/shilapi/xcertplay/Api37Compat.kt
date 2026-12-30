package com.shilapi.xcertplay

/**
 * Constants from Android 17 (API 37). The iQ 5 port compiles against SDK 36, so these
 * are declared locally instead of referencing Api37.SDK_INT and
 * Api37.ACCESS_LOCAL_NETWORK, which do not exist in the SDK 36 stubs.
 */
internal object Api37 {
    const val SDK_INT = 37
    const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
}
