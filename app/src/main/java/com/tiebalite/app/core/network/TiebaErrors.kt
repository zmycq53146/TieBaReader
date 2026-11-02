package com.tiebalite.app.core.network

import android.util.Log
import java.io.IOException

sealed class TiebaException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    class Network(message: String, cause: Throwable? = null) : TiebaException(message, cause)
    class Http(val code: Int) : TiebaException("服务器返回 HTTP $code")
    class Decode(cause: Throwable) : TiebaException("贴吧数据解析失败", cause)
    class Api(val code: Int, message: String) : TiebaException(message.ifBlank { "贴吧接口错误 ($code)" })
    class LoginRequired : TiebaException("请先登录后再操作")
    class SessionExpired : TiebaException("登录状态已失效，请重新登录")
    class FeatureDisabled(feature: String) : TiebaException("$feature 已在设置中关闭")
}

object TiebaResponseValidator {
    private val sessionCodes = setOf(110001, 110002, 110003, 110004)

    fun validate(code: Int, message: String) {
        if (code == 0) return
        Log.w("TiebaApi", "code=$code message=$message")
        if (code in sessionCodes || (code == 4 && listOf("登录", "登陆", "bduss", "stoken", "失效", "过期").any(message.lowercase()::contains))) {
            throw TiebaException.SessionExpired()
        }
        throw TiebaException.Api(code, message)
    }
}
