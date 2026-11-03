package com.tiebareader.app.core.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.google.protobuf.MessageLite
import com.tiebareader.app.BuildConfig
import com.tiebareader.app.core.model.Account
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

object TiebaHosts {
    val APP: HttpUrl = "https://c.tieba.baidu.com".toHttpUrl()
    val PROTO: HttpUrl = "https://tiebac.baidu.com".toHttpUrl()
    val WEB: HttpUrl = "https://tieba.baidu.com".toHttpUrl()
}

object TiebaClientVersion {
    const val V12 = "12.52.1.0"
    const val V22 = "22.5.1.0"
    const val MINI = "7.2.0.0"
    const val DEFAULT_SECRET = "tiebaclient!!!"
}

data class TiebaDeviceProfile(
    val clientId: String,
    val osVersion: String,
    val model: String,
    val brand: String,
    val screenWidthPixels: Int,
    val screenHeightPixels: Int,
    val screenDensity: Double,
    val androidId: String,
) {
    val cuid: String get() = "${clientId.uppercase(Locale.ROOT)}|000000000000000"
    val baiduId: String by lazy {
        val bytes = ByteArray(16)
        java.security.SecureRandom().nextBytes(bytes)
        bytes.joinToString("") { "%02X".format(it) }
    }
}

fun createDeviceProfile(context: Context): TiebaDeviceProfile {
    val metrics = context.resources.displayMetrics
    val now = System.currentTimeMillis()
    val suffix = (Math.random() * 1000).toInt()
    return TiebaDeviceProfile(
        clientId = "wappc_${now}_$suffix",
        osVersion = Build.VERSION.SDK_INT.toString(),
        model = Build.MODEL.orEmpty().ifBlank { "Android" },
        brand = Build.BRAND.orEmpty().ifBlank { "Android" },
        screenWidthPixels = metrics.widthPixels.coerceAtLeast(1),
        screenHeightPixels = metrics.heightPixels.coerceAtLeast(1),
        screenDensity = metrics.density.toDouble().coerceAtLeast(1.0),
        androidId = androidId(context),
    )
}

@SuppressLint("HardwareIds")
private fun androidId(context: Context): String = runCatching {
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
}.getOrNull().orEmpty().ifBlank { "0000000000000000" }

fun computeSign(fields: Map<String, String>, secret: String = TiebaClientVersion.DEFAULT_SECRET): String {
    val sorted = fields.toSortedMap().entries.joinToString("") { (key, value) -> "$key=$value" }
    val digest = MessageDigest.getInstance("MD5").digest((sorted + secret).toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

object ProtoMultipartBody {
    const val BOUNDARY = "--------7da3d81520810*"
    private val OCTET_STREAM = "application/octet-stream".toMediaType()

    fun create(message: MessageLite, stoken: String? = null): MultipartBody =
        MultipartBody.Builder(BOUNDARY)
            .setType(MultipartBody.FORM)
            .apply {
                stoken?.takeIf { it.isNotBlank() }?.let { addFormDataPart("stoken", it) }
                addFormDataPart("data", "file", message.toByteArray().toRequestBody(OCTET_STREAM))
            }
            .build()
}

class RateLimitInterceptor(
    private val minimumIntervalMillis: Long = 120L,
) : Interceptor {
    private val lastRequestAt = AtomicLong(0)

    override fun intercept(chain: Interceptor.Chain): Response {
        val now = System.currentTimeMillis()
        val previous = lastRequestAt.get()
        val wait = minimumIntervalMillis - (now - previous)
        if (wait > 0) {
            lastRequestAt.compareAndSet(previous, previous + minimumIntervalMillis)
            Thread.sleep(wait)
        } else {
            lastRequestAt.set(now)
        }
        return chain.proceed(chain.request())
    }
}

class TiebaRequestBuilder(
    val device: TiebaDeviceProfile,
) {
    private val formMediaType = "application/x-www-form-urlencoded".toMediaType()

    fun formRequest(
        path: String,
        fields: Map<String, String>,
        host: HttpUrl = TiebaHosts.APP,
        signed: Boolean = true,
        userAgent: String = "bdtb for Android ${TiebaClientVersion.V12}",
    ): Request {
        val enriched = fields.toMutableMap()
        if ("stErrorNums" !in enriched) {
            val number = (100..850).random()
            if (number in 100..120) {
                enriched["stErrorNums"] = "0"
            } else {
                enriched["stErrorNums"] = "1"
                enriched["stMethod"] = "1"
                enriched["stMode"] = "1"
                enriched["stTimesNum"] = "1"
                enriched["stTime"] = number.toString()
                enriched["stSize"] = ((Math.random() * 8 + 0.4) * number).toInt().toString()
            }
        }
        val withSign = if (signed) enriched + ("sign" to computeSign(enriched)) else enriched
        val body = FormBody.Builder()
            .apply {
                withSign.toSortedMap().forEach { (key, value) -> add(key, value) }
            }
            .build()
        return Request.Builder()
            .url(host.newBuilder().encodedPath(path).build())
            .post(body)
            .header("User-Agent", userAgent)
            .header("Cookie", "ka=open; BAIDUID=${device.baiduId}:FG=1")
            .header("Pragma", "no-cache")
            .header("Charset", "UTF-8")
            .header("client_type", "2")
            .header("cuid", device.clientId)
            .header("cuid_galaxy2", device.clientId)
            .header("cuid_gid", "")
            .header("client_logid", System.currentTimeMillis().toString())
            .build()
    }

    fun getRequest(
        host: HttpUrl,
        path: String,
        query: Map<String, String>,
        referer: String? = null,
    ): Request {
        val url = host.newBuilder()
            .encodedPath(path)
            .apply { query.forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
        return Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "tieba/${TiebaClientVersion.V12} skin/default")
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("X-Requested-With", "com.baidu.tieba")
            .apply { referer?.let { header("Referer", it) } }
            .build()
    }

    fun protobufRequest(
        path: String,
        query: Map<String, String>,
        message: MessageLite,
        account: Account?,
        includeStoken: Boolean = true,
        withCookie: Boolean = true,
        host: HttpUrl = TiebaHosts.PROTO,
    ): Request {
        val url = host.newBuilder()
            .encodedPath(path)
            .apply { query.forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
        return Request.Builder()
            .url(url)
            .post(ProtoMultipartBody.create(message, account?.stoken?.takeIf { includeStoken }))
            .header("User-Agent", "tieba/${TiebaClientVersion.V12}")
            .header("x_bd_data_type", "protobuf")
            .header("Connection", "keep-alive")
            .apply {
                if (withCookie) {
                    header("Cookie", "ka=open; BAIDUID=${device.baiduId}:FG=1")
                    header("cuid", device.clientId)
                    header("cuid_galaxy2", device.clientId)
                    header("cuid_gid", "")
                    header("client_type", "2")
                    header("client_logid", System.currentTimeMillis().toString())
                }
            }
            .build()
    }

    fun commonRequest(account: Account?): tieba.CommonRequestOuterClass.CommonRequest =
        tieba.CommonRequestOuterClass.CommonRequest.newBuilder()
            .setBDUSS(account?.bduss.orEmpty())
            .setClientType(2)
            .setClientVersion(TiebaClientVersion.V12)
            .setClientId(device.clientId)
            .setPhoneImei("000000000000000")
            .setTimestamp(System.currentTimeMillis())
            .setOsVersion(device.osVersion)
            .setBrand(device.brand)
            .setCuid(device.clientId)
            .setCuidGalaxy2(device.clientId)
            .setCuidGid("")
            .setFrom("1020031h")
            .setIsTeenager(0)
            .setModel(device.model)
            .setNetType(1)
            .setPversion("1.0.3")
            .setPersonalizedRecSwitch(1)
            .setQType(0)
            .setScrDip(device.screenDensity)
            .setScrW(device.screenWidthPixels)
            .setScrH(device.screenHeightPixels)
            .setStoken(account?.stoken.orEmpty())
            .setUserAgent("tieba/${TiebaClientVersion.V12}")
            .setActiveTimestamp(System.currentTimeMillis())
            .build()

    private companion object {
        val FORM_MEDIA = "application/x-www-form-urlencoded".toMediaType()
    }
}

fun buildOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .cookieJar(okhttp3.CookieJar.NO_COOKIES)
    .retryOnConnectionFailure(false)
    .followRedirects(false)
    .followSslRedirects(false)
    .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .callTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
    .addInterceptor(RateLimitInterceptor())
    .addInterceptor(ImageDownloadProgressInterceptor())
    .build()
