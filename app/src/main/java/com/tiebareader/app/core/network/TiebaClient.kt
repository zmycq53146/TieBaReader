package com.tiebareader.app.core.network

import android.util.Log
import com.google.protobuf.MessageLite
import com.google.protobuf.Parser
import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.ForumLevel
import com.tiebareader.app.core.model.ForumPage
import com.tiebareader.app.core.model.ForumThreadCategory
import com.tiebareader.app.core.model.LikeObjectType
import com.tiebareader.app.core.model.MessageItem
import com.tiebareader.app.core.model.SearchPage
import com.tiebareader.app.core.model.SearchForumResult
import com.tiebareader.app.core.model.SearchThreadResult
import com.tiebareader.app.core.model.SearchUserResult
import com.tiebareader.app.core.model.SubpostPage
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.UserProfile
import com.tiebareader.app.core.model.UserSummary
import com.tiebareader.app.core.model.UserThreadsPage
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import tieba.GetLevelInfo
import tieba.Personalized
import tieba.frsPage.FrsPage
import tieba.pbFloor.PbFloorResponseOuterClass
import tieba.pbPage.PbPageResponseOuterClass
import tiebapure.profile.UserProfile as ProfileProtocol

class TiebaClient(
    val requestBuilder: TiebaRequestBuilder,
    val httpClient: OkHttpClient = buildOkHttpClient(),
) {
    private val protoFactory = TiebaProtoFactory(requestBuilder)

    suspend fun home(account: Account?, page: Int): List<ThreadSummary> {
        val protoResult = runCatching {
            val request = requestBuilder.protobufRequest(
                path = "/c/f/excellent/personalized",
                query = mapOf("cmd" to "309264"),
                message = protoFactory.personalized(account, page, loadType = if (page <= 1) 1 else 2),
                account = account,
                includeStoken = false,
            )
            TiebaProtoMapper.personalized(sendProto(request, Personalized.PersonalizedResponse.parser()))
        }
        protoResult.getOrNull()?.let { return it }
        protoResult.exceptionOrNull()?.let { Log.w("TiebaClient", "home proto failed, fallback to json", it) }
        val fields = buildMap {
            putAll(requestBuilder.device.miniFields())
            put("_client_version", "8.0.8.0")
            put("load_type", if (page <= 1) "1" else "2")
            put("pn", page.coerceAtLeast(1).toString())
            put("need_tags", "0")
            put("page_thread_count", "15")
            put("pre_ad_thread_count", "0")
            put("sug_count", "0")
            put("tag_code", "0")
            put("q_type", "1")
            put("need_forumlist", "0")
            put("new_net_type", "1")
            put("new_install", "0")
            put("request_time", System.currentTimeMillis().toString())
            put("invoke_source", "")
            put("scr_dip", requestBuilder.device.screenDensity.toString())
            put("scr_h", requestBuilder.device.screenHeightPixels.toString())
            put("scr_w", requestBuilder.device.screenWidthPixels.toString())
        }
        val request = requestBuilder.formRequest(
            path = "/c/f/excellent/personalized",
            fields = fields,
            userAgent = "bdtb for Android 8.0.8.0",
        )
        return TiebaJsonMapper.personalized(sendText(request))
    }

    suspend fun forum(
        account: Account?,
        forumName: String,
        page: Int,
        category: ForumThreadCategory,
    ): ForumPage {
        val name = forumName.trim().removeSuffix("吧")
        if (name.isBlank()) throw TiebaException.Decode(IllegalArgumentException("吧名不能为空"))
        if (account != null) {
            runCatching {
                val request = requestBuilder.protobufRequest(
                    path = "/c/f/frs/page",
                    query = mapOf("cmd" to "301001"),
                    message = protoFactory.forumThreads(account, name, page, category),
                    account = account,
                )
                return TiebaProtoMapper.forum(sendProto(request, FrsPage.FrsPageResponse.parser()), name, page)
            }
        }
        val fields = buildMap {
            putAll(requestBuilder.device.miniFields())
            put("kw", name)
            put("pn", page.coerceAtLeast(1).toString())
            put("sort_type", category.sortType.toString())
            if (category.isGood) put("is_good", "1")
            put("q_type", "2")
            put("st_type", "tb_forumlist")
            put("with_group", "0")
            put("rn", "30")
            put("scr_dip", requestBuilder.device.screenDensity.toString())
            put("scr_h", requestBuilder.device.screenHeightPixels.toString())
            put("scr_w", requestBuilder.device.screenWidthPixels.toString())
        }
        val request = requestBuilder.formRequest(
            path = "/c/f/frs/page",
            fields = fields,
            userAgent = "bdtb for Android ${TiebaClientVersion.MINI}",
        )
        return TiebaJsonMapper.forum(sendText(request), name, page)
    }

    suspend fun forumInfo(account: Account?, forumName: String): Forum {
        val name = forumName.trim().removeSuffix("吧")
        if (name.isBlank()) throw TiebaException.Decode(IllegalArgumentException("吧名不能为空"))
        val fields = buildMap {
            put("kw", name)
            put("_client_version", TiebaClientVersion.V12)
            put("_client_type", "2")
            put("cuid", requestBuilder.device.clientId)
            put("cuid_galaxy2", requestBuilder.device.clientId)
            account?.bduss?.takeIf { it.isNotBlank() }?.let { put("BDUSS", it) }
            account?.stoken?.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest("/c/f/frs/frsBottom", fields)
        return TiebaJsonMapper.forumInfo(sendText(request), name)
    }

    suspend fun forumLevel(account: Account, forumId: Long): ForumLevel {
        if (forumId <= 0) throw TiebaException.Api(-1, "未获取到贴吧信息")
        val request = requestBuilder.protobufRequest(
            path = "/c/f/forum/getLevelInfo",
            query = mapOf("cmd" to "301005"),
            message = protoFactory.forumLevel(account, forumId),
            account = account,
        )
        return TiebaProtoMapper.forumLevel(
            sendProto(request, GetLevelInfo.GetLevelInfoResponse.parser()),
        )
    }

    suspend fun thread(
        account: Account?,
        threadId: Long,
        page: Int,
        forumId: Long? = null,
        postId: ULong? = null,
        onlyThreadAuthor: Boolean = false,
        sort: ThreadReplySort = ThreadReplySort.Ascending,
    ): ThreadPage {
        val protoResult = runCatching {
            val request = requestBuilder.protobufRequest(
                path = "/c/f/pb/page",
                query = mapOf("cmd" to "302001", "format" to "protobuf"),
                message = protoFactory.threadPage(account, threadId, page, forumId, postId, onlyThreadAuthor, sort),
                account = account,
                host = TiebaHosts.WEB,
            )
            TiebaProtoMapper.threadPage(sendProto(request, PbPageResponseOuterClass.PbPageResponse.parser()))
        }
        protoResult.getOrNull()?.let { return it }
        protoResult.exceptionOrNull()?.let { Log.w("TiebaClient", "thread proto failed, fallback to json", it) }
        val fields = buildMap {
            put("_client_id", requestBuilder.device.clientId)
            put("_client_type", "2")
            put("_client_version", TiebaClientVersion.V12)
            put("_os_version", requestBuilder.device.osVersion)
            put("_phone_imei", "000000000000000")
            put("cuid", requestBuilder.device.clientId)
            put("cuid_galaxy2", requestBuilder.device.clientId)
            put("cuid_gid", "")
            put("from", "1020031h")
            put("model", requestBuilder.device.model)
            put("net_type", "1")
            put("timestamp", System.currentTimeMillis().toString())
            put("kz", threadId.toString())
            put("pn", page.coerceAtLeast(1).toString())
            put("rn", "15")
            put("floor_rn", "3")
            put("floor_sort_type", "1")
            put("with_floor", "1")
            put("mark", "0")
            put("lz", if (onlyThreadAuthor) "1" else "0")
            put("r", sort.protocolValue.toString())
            put("scr_dip", requestBuilder.device.screenDensity.toString())
            put("scr_h", requestBuilder.device.screenHeightPixels.toString())
            put("scr_w", requestBuilder.device.screenWidthPixels.toString())
            postId?.let { put("pid", it.toString()) }
            account?.bduss?.takeIf { it.isNotBlank() }?.let { put("BDUSS", it) }
            account?.stoken?.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
        }
        val request = requestBuilder.formRequest(
            path = "/c/f/pb/page",
            fields = fields,
            userAgent = "bdtb for Android ${TiebaClientVersion.V12}",
        )
        return TiebaJsonMapper.threadPage(sendText(request))
    }

    suspend fun subposts(
        account: Account?,
        threadId: Long,
        postId: ULong,
        forumId: Long,
        page: Int,
        subpostId: ULong = 0uL,
    ): SubpostPage {
        val protoResult = runCatching {
            val request = requestBuilder.protobufRequest(
                path = "/c/f/pb/floor",
                query = mapOf("cmd" to "302002", "format" to "protobuf"),
                message = protoFactory.subposts(account, threadId, postId, forumId, page, subpostId),
                account = account,
                includeStoken = false,
                host = TiebaHosts.WEB,
            )
            TiebaProtoMapper.subposts(
                sendProto(request, PbFloorResponseOuterClass.PbFloorResponse.parser()),
                threadId,
                page,
            )
        }
        protoResult.getOrNull()?.let { return it }
        protoResult.exceptionOrNull()?.let { Log.w("TiebaClient", "subposts proto failed, fallback to json", it) }
        val fields = buildMap {
            put("_client_id", requestBuilder.device.clientId)
            put("_client_type", "2")
            put("_client_version", TiebaClientVersion.V12)
            put("_os_version", requestBuilder.device.osVersion)
            put("_phone_imei", "000000000000000")
            put("cuid", requestBuilder.device.clientId)
            put("cuid_galaxy2", requestBuilder.device.clientId)
            put("cuid_gid", "")
            put("from", "1020031h")
            put("model", requestBuilder.device.model)
            put("net_type", "1")
            put("timestamp", System.currentTimeMillis().toString())
            put("kz", threadId.toString())
            put("pid", postId.toString())
            put("pn", page.coerceAtLeast(1).toString())
            put("spid", subpostId.toString())
            put("floor_rn", "20")
            put("with_floor", "1")
            put("scr_dip", requestBuilder.device.screenDensity.toString())
            put("scr_h", requestBuilder.device.screenHeightPixels.toString())
            put("scr_w", requestBuilder.device.screenWidthPixels.toString())
            account?.bduss?.takeIf { it.isNotBlank() }?.let { put("BDUSS", it) }
            account?.stoken?.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
        }
        val request = requestBuilder.formRequest(
            path = "/c/f/pb/floor",
            fields = fields,
            userAgent = "bdtb for Android ${TiebaClientVersion.V12}",
        )
        return TiebaJsonMapper.subposts(sendText(request), threadId, page)
    }

    suspend fun hotForums(): List<com.tiebareader.app.core.model.Forum> {
        val request = requestBuilder.getRequest(
            TiebaHosts.WEB,
            "/mg/o/getForumHome",
            mapOf("st" to "0", "pn" to "1", "rn" to "30", "eqid" to "", "refer" to ""),
            "https://tieba.baidu.com/index/tbwise/forum?source=index",
        )
        return TiebaJsonMapper.hotForums(sendText(request))
    }

    suspend fun searchThreads(
        keyword: String,
        page: Int,
        forumName: String? = null,
    ): SearchPage<SearchThreadResult> {
        val word = keyword.trim()
        if (word.isBlank()) return SearchPage(emptyList())
        val referer = searchReferer(word, forumName)
        val query = buildMap {
            put("word", word)
            put("pn", page.coerceAtLeast(1).toString())
            put("st", "5")
            put("tt", "2")
            put("ct", if (forumName.isNullOrBlank()) "1" else "2")
            put("cv", if (forumName.isNullOrBlank()) "99.9.101" else TiebaClientVersion.V12)
            forumName?.takeIf { it.isNotBlank() }?.let {
                put("fname", it)
                put("rn", "30")
            }
        }
        val request = requestBuilder.getRequest(TiebaHosts.WEB, "/mo/q/search/thread", query, referer)
        return TiebaJsonMapper.searchThreads(sendText(request))
    }

    suspend fun searchForums(keyword: String, page: Int): SearchPage<SearchForumResult> {
        val word = keyword.trim()
        val request = requestBuilder.getRequest(
            TiebaHosts.WEB,
            "/mo/q/search/forum",
            mapOf("word" to word, "pn" to page.coerceAtLeast(1).toString()),
            searchReferer(word),
        )
        return TiebaJsonMapper.searchForums(sendText(request))
    }

    suspend fun searchUsers(keyword: String): SearchPage<SearchUserResult> {
        val word = keyword.trim().trimStart('@')
        val request = requestBuilder.getRequest(
            TiebaHosts.WEB,
            "/mo/q/search/user",
            mapOf("word" to word, "_client_version" to "8.0.8.0", "cuid_gid" to ""),
            searchReferer(word),
        )
        return TiebaJsonMapper.searchUsers(sendText(request))
    }

    private fun searchReferer(keyword: String, forumName: String? = null): String {
        val builder = TiebaHosts.WEB.newBuilder()
        if (forumName.isNullOrBlank()) {
            builder.encodedPath("/mo/q/hybrid/search").addQueryParameter("keyword", keyword)
        } else {
            builder.encodedPath("/mo/q/hybrid-usergrow-search/searchGlobal")
                .addQueryParameter("entryPage", "frs")
                .addQueryParameter("forumName", forumName)
        }
        return builder.build().toString()
    }

    suspend fun userProfile(account: Account?, user: UserSummary): UserProfile {
        val request = requestBuilder.protobufRequest(
            path = "/c/u/user/profile",
            query = mapOf("cmd" to "303012", "format" to "protobuf"),
            message = protoFactory.userProfile(account, user),
            account = account,
            includeStoken = false,
        )
        return TiebaProtoMapper.userProfile(
            sendProto(request, ProfileProtocol.UserProfileResponse.parser()),
            user,
            isCurrentUser = account?.uid?.toLongOrNull() == user.id,
        )
    }

    suspend fun userThreads(account: Account?, userId: Long, page: Int): UserThreadsPage {
        val request = requestBuilder.protobufRequest(
            path = "/c/u/feed/userpost",
            query = mapOf("cmd" to "303002", "format" to "protobuf"),
            message = protoFactory.userThreads(account, userId, page),
            account = account,
        )
        return TiebaProtoMapper.userThreads(sendProto(request, ProfileProtocol.UserThreadsResponse.parser()), page)
    }

    suspend fun followedForums(account: Account): List<com.tiebareader.app.core.model.Forum> {
        val forums = linkedMapOf<Long, com.tiebareader.app.core.model.Forum>()
        var page = 1
        while (page <= 5) {
            val fields = buildMap {
                put("BDUSS", account.bduss)
                put("_client_type", "2")
                put("_client_version", TiebaClientVersion.V12)
                put("cuid", requestBuilder.device.clientId)
                put("cuid_galaxy2", requestBuilder.device.clientId)
                put("net_type", "1")
                put("friend_uid", account.uid)
                put("page_no", page.toString())
                put("page_size", "200")
                put("timestamp", System.currentTimeMillis().toString())
            }
            val request = requestBuilder.formRequest("/c/f/forum/like", fields)
            val root = json(sendText(request))
            TiebaResponseValidator.validate(root.optInt("error_code", 0), root.optString("error_msg"))
            val list = root.optJSONObject("forum_list")
            val items = list?.optJSONArray("non-gconforum") ?: org.json.JSONArray()
            val gcon = list?.optJSONArray("gconforum") ?: org.json.JSONArray()
            (0 until items.length()).mapNotNull { items.optJSONObject(it) }.forEach { item ->
                val id = item.optString("forum_id").ifBlank { item.optString("id") }.toLongOrNull() ?: 0L
                val name = item.optString("forum_name").ifBlank { item.optString("name") }.trim()
                if (id > 0 && name.isNotEmpty()) {
                    forums.putIfAbsent(
                        id,
                        com.tiebareader.app.core.model.Forum(
                            id = id,
                            name = name,
                            displayName = name,
                            avatarUrl = TiebaRemoteUrl.normalize(item.optString("avatar")),
                            memberCount = item.optString("member_num").toIntOrNull() ?: 0,
                            threadCount = item.optString("post_num").toIntOrNull() ?: 0,
                        ),
                    )
                }
            }
            (0 until gcon.length()).mapNotNull { gcon.optJSONObject(it) }.forEach { item ->
                val id = item.optString("forum_id").ifBlank { item.optString("id") }.toLongOrNull() ?: 0L
                val name = item.optString("forum_name").ifBlank { item.optString("name") }.trim()
                if (id > 0 && name.isNotEmpty()) {
                    forums.putIfAbsent(
                        id,
                        com.tiebareader.app.core.model.Forum(
                            id = id,
                            name = name,
                            displayName = name,
                            avatarUrl = TiebaRemoteUrl.normalize(item.optString("avatar")),
                            memberCount = item.optString("member_num").toIntOrNull() ?: 0,
                            threadCount = item.optString("post_num").toIntOrNull() ?: 0,
                        ),
                    )
                }
            }
            if (root.optInt("has_more", 0) != 1) break
            page++
        }
        return forums.values.toList()
    }

    suspend fun messages(account: Account, isReply: Boolean, page: Int): List<MessageItem> {
        val fields = buildMap {
            put("_client_version", TiebaClientVersion.V12)
            put("_client_type", "2")
            put("BDUSS", account.bduss)
            put("stoken", account.stoken)
            put("cuid", requestBuilder.device.clientId)
            put("cuid_galaxy2", requestBuilder.device.clientId)
            put("cuid_gid", "")
            put("from", "1020031h")
            put("model", requestBuilder.device.model)
            put("net_type", "1")
            put("pn", page.coerceAtLeast(0).toString())
            put("timestamp", System.currentTimeMillis().toString())
            put("sign", "")
        }.filterValues { it.isNotBlank() }
        val request = requestBuilder.formRequest(
            path = if (isReply) "/c/u/feed/replyme" else "/c/u/feed/atme",
            fields = fields,
        )
        return TiebaJsonMapper.replyMessages(sendText(request), isReply)
    }

    suspend fun login(bduss: String, stoken: String): Account {
        val fields = mapOf(
            "_client_version" to TiebaClientVersion.V12,
            "bdusstoken" to bduss,
        )
        val request = requestBuilder.formRequest(path = "/c/s/login", fields = fields)
        val root = json(sendText(request))
        val code = root.optInt("error_code", 0)
        TiebaResponseValidator.validate(code, root.optString("error_msg"))
        val user = root.optJSONObject("user") ?: throw TiebaException.Decode(IllegalStateException("登录响应缺少用户信息"))
        val uid = user.optString("id").ifBlank { user.optString("uid") }
        val tbs = root.optJSONObject("anti")?.optString("tbs").orEmpty()
        return Account(
            uid = uid,
            name = user.optString("name_show").ifBlank { user.optString("name") },
            portraitUrl = TiebaRemoteUrl.portrait(user.optString("portrait")),
            bduss = bduss,
            stoken = stoken,
            tbs = tbs,
        )
    }

    suspend fun agree(
        account: Account,
        threadId: Long,
        postId: ULong,
        objectType: LikeObjectType,
        toLike: Boolean,
    ): Unit {
        val tbs = account.tbs.ifBlank { fetchTbs(account) }
        if (tbs.isBlank()) throw TiebaException.Api(-1, "未获取到点赞校验信息，请重新登录")
        val fields = buildMap {
            put("BDUSS", account.bduss)
            put("post_id", if (objectType == LikeObjectType.Thread) "0" else postId.toString())
            put("thread_id", threadId.toString())
            put("_client_version", TiebaClientVersion.V12)
            put("cuid", requestBuilder.device.cuid)
            put("cuid_gid", "")
            put("agree_type", "2")
            put("obj_type", objectType.protocolValue.toString())
            put("op_type", if (toLike) "0" else "1")
            put("tbs", tbs)
            account.stoken.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest("/c/c/agree/opAgree", fields)
        validateOperation(sendText(request))
    }

    suspend fun followForum(account: Account, forumId: Long, follow: Boolean): Unit {
        if (forumId <= 0) throw TiebaException.Api(-1, "未获取到贴吧信息，请稍后重试")
        val tbs = account.tbs.ifBlank { fetchTbs(account) }
        if (tbs.isBlank()) throw TiebaException.Api(-1, "未获取到关注校验信息，请重新登录")
        val fields = buildMap {
            put("BDUSS", account.bduss)
            put("fid", forumId.toString())
            put("tbs", tbs)
            put("_client_version", TiebaClientVersion.V12)
            account.stoken.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest(
            path = if (follow) "/c/c/forum/like" else "/c/c/forum/unfavolike",
            fields = fields,
        )
        val root = json(sendText(request))
        TiebaResponseValidator.validate(
            root.optInt("error_code", root.optInt("no", 0)),
            root.optString("error_msg").ifBlank { root.optString("error") },
        )
        root.optJSONObject("error")?.let { error ->
            TiebaResponseValidator.validate(error.optInt("errno", 0), error.optString("errmsg"))
        }
    }

    suspend fun signForum(account: Account, forumId: Long, forumName: String): Unit {
        val tbs = account.tbs.ifBlank { fetchTbs(account) }
        if (tbs.isBlank()) throw TiebaException.Api(-1, "未获取到签到校验信息，请重新登录")
        val fields = buildMap {
            put("BDUSS", account.bduss)
            put("fid", forumId.toString())
            put("kw", forumName)
            put("tbs", tbs)
            put("_client_version", TiebaClientVersion.V12)
            account.stoken.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest("/c/c/forum/sign", fields)
        validateOperation(sendText(request))
    }

    suspend fun reply(
        account: Account,
        forumId: Long,
        forumName: String,
        threadId: Long,
        content: String,
        postId: ULong? = null,
        replyUid: Long? = null,
        quoteSubpostId: ULong? = null,
        pictures: List<UploadedPicture> = emptyList(),
    ) {
        val body = TiebaPictures.appendTags(content, pictures)
        if (body.isBlank()) throw TiebaException.Decode(IllegalArgumentException("回复内容不能为空"))
        val tbs = account.tbs.ifBlank { fetchTbs(account) }
        if (tbs.isBlank()) throw TiebaException.Api(-1, "未获取到发布校验信息，请重新登录")
        val fields = buildMap {
            put("BDUSS", account.bduss)
            put("fid", forumId.toString())
            put("kw", forumName)
            put("kz", threadId.toString())
            put("co", body)
            put("tbs", tbs)
            put("_client_version", TiebaClientVersion.V12)
            account.stoken.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            postId?.let {
                put("quote_id", (quoteSubpostId ?: it).toString())
                put("repostid", it.toString())
                replyUid?.takeIf { uid -> uid > 0 }?.let { uid -> put("reply_uid", uid.toString()) }
            }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest("/c/c/post/add", fields)
        validateOperation(sendText(request))
    }

    suspend fun newThread(
        account: Account,
        forumId: Long,
        forumName: String,
        title: String,
        content: String,
        pictures: List<UploadedPicture> = emptyList(),
    ) {
        if (title.isBlank()) throw TiebaException.Decode(IllegalArgumentException("标题不能为空"))
        val tbs = account.tbs.ifBlank { fetchTbs(account) }
        if (tbs.isBlank()) throw TiebaException.Api(-1, "未获取到发布校验信息，请重新登录")
        val fields = buildMap {
            put("BDUSS", account.bduss)
            put("fid", forumId.toString())
            put("kw", forumName)
            put("title", title)
            put("content", TiebaPictures.appendTags(content, pictures))
            put("tbs", tbs)
            put("_client_version", TiebaClientVersion.V12)
            account.stoken.takeIf { it.isNotBlank() }?.let { put("stoken", it) }
            put("timestamp", System.currentTimeMillis().toString())
        }
        val request = requestBuilder.formRequest("/c/c/thread/add", fields)
        validateOperation(sendText(request))
    }

    suspend fun uploadPicture(
        account: Account,
        forumName: String,
        image: PreparedImage,
        watermarkType: Int = TiebaPictures.WATERMARK_NONE,
    ): UploadedPicture {
        if (image.bytes.isEmpty()) throw TiebaException.Api(-1, "图片内容为空")
        val chunkSize = 512_000
        val totalChunks = (image.bytes.size + chunkSize - 1) / chunkSize
        val resourceId = md5(image.bytes) + chunkSize
        var uploaded: UploadedPicture? = null

        for (index in 0 until totalChunks) {
            val start = index * chunkSize
            val end = minOf(start + chunkSize, image.bytes.size)
            val isFinish = index == totalChunks - 1
            val body = MultipartBody.Builder("--------7da3d81520810*")
                .setType(MultipartBody.FORM)
                .addFormDataPart("alt", "json")
                .addFormDataPart("chunkNo", (index + 1).toString())
                .apply { if (forumName.isNotBlank()) addFormDataPart("forum_name", forumName) }
                .addFormDataPart("groupId", "1")
                .addFormDataPart("height", image.height.toString())
                .addFormDataPart("isFinish", if (isFinish) "1" else "0")
                .addFormDataPart("is_bjh", "0")
                .addFormDataPart("pic_water_type", watermarkType.toString())
                .addFormDataPart("resourceId", resourceId)
                .addFormDataPart("saveOrigin", "0")
                .addFormDataPart("size", image.bytes.size.toString())
                .apply { if (forumName.isNotBlank()) addFormDataPart("small_flow_fname", forumName) }
                .addFormDataPart("width", image.width.toString())
                .addFormDataPart(
                    "chunk",
                    "file",
                    image.bytes.copyOfRange(start, end)
                        .toRequestBody("application/octet-stream".toMediaType()),
                )
                .build()
            val request = Request.Builder()
                .url(TiebaHosts.APP.newBuilder().encodedPath("/c/s/uploadPicture").build())
                .post(body)
                .header("User-Agent", "bdtb for Android ${TiebaClientVersion.V12}")
                .header("Cookie", "ka=open; BDUSS=${account.bduss}")
                .header("client_type", "2")
                .header("cuid", requestBuilder.device.clientId)
                .header("cuid_galaxy2", requestBuilder.device.clientId)
                .header("cuid_gid", "")
                .header("client_logid", System.currentTimeMillis().toString())
                .build()
            val root = json(sendText(request))
            val code = root.optString("error_code").toIntOrNull() ?: root.optInt("error_code", 0)
            if (code != 0) {
                throw TiebaException.Api(code, root.optString("error_msg").ifBlank { "图片上传失败" })
            }
            val picId = root.optString("picId")
            if (picId.isNotBlank()) {
                val originPic = root.optJSONObject("picInfo")?.optJSONObject("originPic")
                uploaded = UploadedPicture(
                    picId = picId,
                    width = originPic?.optString("width")?.toIntOrNull()
                        ?: originPic?.optInt("width", image.width.coerceAtLeast(1))
                        ?: image.width.coerceAtLeast(1),
                    height = originPic?.optString("height")?.toIntOrNull()
                        ?: originPic?.optInt("height", image.height.coerceAtLeast(1))
                        ?: image.height.coerceAtLeast(1),
                )
            }
        }
        return uploaded ?: throw TiebaException.Api(-1, "图片上传失败，请稍后重试")
    }

    suspend fun fetchTbs(account: Account): String {
        val request = Request.Builder()
            .url(TiebaHosts.WEB.newBuilder().encodedPath("/dc/common/tbs").build())
            .get()
            .header("User-Agent", "tieba/${TiebaClientVersion.V12} skin/default")
            .header("Cookie", "BDUSS=${account.bduss}; STOKEN=${account.stoken}")
            .build()
        val root = json(sendText(request))
        return root.optString("tbs")
    }

    private fun validateOperation(payload: String) {
        val root = json(payload)
        TiebaResponseValidator.validate(root.optInt("error_code", root.optInt("no", 0)), root.optString("error_msg").ifBlank { root.optString("error") })
    }

    private suspend fun sendText(request: Request): String =
        withContext(Dispatchers.IO) {
            try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw TiebaException.Http(response.code)
                    val bytes = response.body.bytes()
                    decodeGzip(bytes).toString(Charsets.UTF_8)
                }
            } catch (error: TiebaException) {
                throw error
            } catch (error: Exception) {
                Log.e("TiebaClient", "text request failed: ${request.url}", error)
                throw TiebaException.Network(error.message ?: "网络请求失败", error)
            }
        }

    private suspend fun <T : MessageLite> sendProto(request: Request, parser: Parser<T>): T =
        withContext(Dispatchers.IO) {
            val bytes = try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw TiebaException.Http(response.code)
                    decodeGzip(response.body.bytes())
                }
            } catch (error: TiebaException) {
                throw error
            } catch (error: Exception) {
                throw TiebaException.Network(error.message ?: "网络请求失败", error)
            }
            try {
                parser.parseFrom(bytes)
            } catch (error: Exception) {
                Log.w("TiebaClient", "protobuf decode failed (${bytes.size} bytes): ${bytes.take(80).toByteArray().toString(Charsets.UTF_8)}", error)
                throw TiebaException.Decode(error)
            }
        }

    private fun decodeGzip(bytes: ByteArray): ByteArray {
        if (bytes.size < 2 || bytes[0] != 0x1f.toByte() || bytes[1] != 0x8b.toByte()) return bytes
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }.getOrDefault(bytes)
    }

    private fun md5(bytes: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun json(payload: String): JSONObject = try {
        JSONObject(payload)
    } catch (error: Exception) {
        throw TiebaException.Decode(error)
    }
}

private fun TiebaDeviceProfile.miniFields(): Map<String, String> {
    val miniCuid = cuid
    return mapOf(
        "_client_id" to clientId,
        "_client_type" to "2",
        "_client_version" to TiebaClientVersion.MINI,
        "_os_version" to osVersion,
        "_phone_imei" to "000000000000000",
        "cuid" to miniCuid,
        "cuid_galaxy2" to miniCuid,
        "from" to "1021636m",
        "model" to model,
        "net_type" to "1",
        "subapp_type" to "mini",
        "timestamp" to System.currentTimeMillis().toString(),
    )
}
