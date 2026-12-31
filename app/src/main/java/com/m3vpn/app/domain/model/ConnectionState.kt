package com.m3vpn.app.domain.model
sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Preparing : ConnectionState
    data class Connecting(val serverId: String) : ConnectionState
    data class Connected(val serverId: String, val since: Long) : ConnectionState
    data class Paused(val serverId: String) : ConnectionState
    data object Disconnecting : ConnectionState
    data class Error(val code: AppError) : ConnectionState
}
enum class AppError {
    InvalidInput, UnsupportedFeature, NetworkUnavailable, Timeout, PermissionDenied,
    EngineUnavailable, EngineFailure, StorageFailure, KeyInvalidated, Cancelled
}
fun ConnectionState.persianMessage(): String = when(this) {
    ConnectionState.Idle -> "آماده اتصال"
    ConnectionState.Preparing -> "در حال آماده‌سازی"
    is ConnectionState.Connecting -> "در حال اتصال"
    is ConnectionState.Connected -> "متصل"
    is ConnectionState.Paused -> "متوقف موقت"
    ConnectionState.Disconnecting -> "در حال قطع اتصال"
    is ConnectionState.Error -> when(code) {
        AppError.InvalidInput -> "ورودی نامعتبر است"
        AppError.UnsupportedFeature -> "این قابلیت پشتیبانی نمی‌شود"
        AppError.NetworkUnavailable -> "شبکه در دسترس نیست"
        AppError.Timeout -> "زمان انتظار به پایان رسید"
        AppError.PermissionDenied -> "مجوز اتصال VPN صادر نشد"
        AppError.EngineUnavailable -> "موتور اتصال در دسترس نیست"
        AppError.EngineFailure -> "خطا در موتور اتصال"
        AppError.StorageFailure -> "خطا در ذخیره‌سازی"
        AppError.KeyInvalidated -> "کلید امنیتی نامعتبر است"
        AppError.Cancelled -> "عملیات لغو شد"
    }
}