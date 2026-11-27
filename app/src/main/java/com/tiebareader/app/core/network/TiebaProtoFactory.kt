package com.tiebareader.app.core.network

import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.ForumThreadCategory
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.core.model.UserSummary
import tieba.AppPosInfoOuterClass.AppPosInfo
import tieba.GetLevelInfo.GetLevelInfoRequest
import tieba.GetLevelInfo.GetLevelInfoRequestData
import tieba.Personalized
import tieba.frsPage.FrsPage
import tieba.pbFloor.PbFloorRequestOuterClass
import tieba.pbPage.PbPageRequestOuterClass
import tiebapure.profile.UserProfile as ProfileProtocol

class TiebaProtoFactory(
    private val requestBuilder: TiebaRequestBuilder,
) {
    fun personalized(account: Account?, page: Int, loadType: Int = 0): Personalized.PersonalizedRequest {
        val data = Personalized.PersonalizedRequestData.newBuilder()
            .setAppPos(AppPosInfo.getDefaultInstance())
            .setCommon(requestBuilder.commonRequest(account))
            .setLoadType(loadType)
            .setPn(page.coerceAtLeast(1))
            .setNeedTags(0)
            .setPageThreadCount(11)
            .setPreAdThreadCount(0)
            .setSugCount(0)
            .setTagCode(0)
            .setQType(1)
            .setNeedForumlist(0)
            .setNewNetType(1)
            .setNewInstall(0)
            .setRequestTimes(0)
            .setInvokeSource("")
            .setScrDip(requestBuilder.device.screenDensity)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setScrW(requestBuilder.device.screenWidthPixels)
            .build()
        return Personalized.PersonalizedRequest.newBuilder().setData(data).build()
    }

    fun forumThreads(
        account: Account?,
        forumName: String,
        page: Int,
        category: ForumThreadCategory,
    ): FrsPage.FrsPageRequest {
        val data = FrsPage.FrsPageRequestData.newBuilder()
            .setAdParam(FrsPage.AdParam.getDefaultInstance())
            .setAppPos(AppPosInfo.getDefaultInstance())
            .setCommon(requestBuilder.commonRequest(account))
            .setKw(forumName)
            .setLoadType(if (page == 1) 1 else 2)
            .setPn(page.coerceAtLeast(1))
            .setQType(2)
            .setRn(90)
            .setRnNeed(30)
            .setScrDip(requestBuilder.device.screenDensity)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setScrW(requestBuilder.device.screenWidthPixels)
            .setStType("recom_flist")
            .setWithGroup(1)
            .setSortType(category.sortType)
            .apply { if (category.isGood) setIsGood(1) }
            .build()
        return FrsPage.FrsPageRequest.newBuilder().setData(data).build()
    }

    fun forumLevel(account: Account, forumId: Long): GetLevelInfoRequest {
        val data = GetLevelInfoRequestData.newBuilder()
            .setForumId(forumId)
            .setCommon(requestBuilder.commonRequest(account))
            .build()
        return GetLevelInfoRequest.newBuilder().setData(data).build()
    }

    fun threadPage(
        account: Account?,
        threadId: Long,
        page: Int,
        forumId: Long? = null,
        postId: ULong? = null,
        onlyThreadAuthor: Boolean = false,
        sort: ThreadReplySort = ThreadReplySort.Ascending,
    ): PbPageRequestOuterClass.PbPageRequest {
        val data = PbPageRequestOuterClass.PbPageRequestData.newBuilder()
            .setCommon(requestBuilder.commonRequest(account))
            .setKz(threadId)
            .setPn(page.coerceAtLeast(1))
            .setR(sort.protocolValue)
            .setLz(if (onlyThreadAuthor) 1 else 0)
            .setForumId(forumId ?: 0)
            .setMark(0)
            .setFloorRn(4)
            .setFloorSortType(1)
            .setQType(2)
            .setRn(15)
            .setScrDip(requestBuilder.device.screenDensity)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setScrW(requestBuilder.device.screenWidthPixels)
            .setSourceType(2)
            .setWithFloor(1)
            .apply {
                postId?.let {
                    setPid(it.toLong())
                    if (page <= 1) setPn(0)
                }
            }
            .build()
        return PbPageRequestOuterClass.PbPageRequest.newBuilder().setData(data).build()
    }

    fun subposts(
        account: Account?,
        threadId: Long,
        postId: ULong,
        forumId: Long,
        page: Int,
        subpostId: ULong = 0uL,
    ): PbFloorRequestOuterClass.PbFloorRequest {
        val data = PbFloorRequestOuterClass.PbFloorRequestData.newBuilder()
            .setCommon(requestBuilder.commonRequest(account))
            .setForumId(forumId)
            .setKz(threadId)
            .setPid(postId.toLong())
            .setPn(page.coerceAtLeast(1))
            .setSpid(subpostId.toLong())
            .setScrDip(requestBuilder.device.screenDensity)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setScrW(requestBuilder.device.screenWidthPixels)
            .setIsCommReverse(0)
            .setOriUgcType(0)
            .build()
        return PbFloorRequestOuterClass.PbFloorRequest.newBuilder().setData(data).build()
    }

    fun userProfile(
        account: Account?,
        user: UserSummary,
    ): ProfileProtocol.UserProfileRequest {
        val accountId = account?.uid?.toLongOrNull()
        val isCurrentUser = accountId != null && accountId == user.id
        val data = ProfileProtocol.UserProfileRequestData.newBuilder()
            .setNeedPostCount(1)
            .setIsGuest(if (isCurrentUser) 0 else 1)
            .setPn(1)
            .setRn(20)
            .setHasPlist(1)
            .setCommon(requestBuilder.commonRequest(account))
            .setScrW(requestBuilder.device.screenWidthPixels)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setQType(0)
            .setScrDip(requestBuilder.device.screenDensity)
            .setIsFromUsercenter(1)
            .setPage(1)
            .apply {
                accountId?.let(::setUid)
                if (!isCurrentUser) {
                    if (user.id != 0L) setFriendUid(user.id) else setFriendUidPortrait("")
                }
            }
            .build()
        return ProfileProtocol.UserProfileRequest.newBuilder().setData(data).build()
    }

    fun userThreads(account: Account?, userId: Long, page: Int): ProfileProtocol.UserThreadsRequest {
        val data = ProfileProtocol.UserThreadsRequestData.newBuilder()
            .setUid(userId)
            .setRn(20)
            .setIsThread(1)
            .setNeedContent(1)
            .setPn(page.coerceAtLeast(1))
            .setCommon(requestBuilder.commonRequest(account))
            .setScrW(requestBuilder.device.screenWidthPixels)
            .setScrH(requestBuilder.device.screenHeightPixels)
            .setScrDip(requestBuilder.device.screenDensity)
            .setQType(1)
            .setIsViewCard(1)
            .build()
        return ProfileProtocol.UserThreadsRequest.newBuilder().setData(data).build()
    }
}
