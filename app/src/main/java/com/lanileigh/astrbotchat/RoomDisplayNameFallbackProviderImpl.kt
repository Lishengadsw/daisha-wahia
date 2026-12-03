package com.lanileigh.astrbotchat

import org.matrix.android.sdk.api.provider.RoomDisplayNameFallbackProvider

class RoomDisplayNameFallbackProviderImpl : RoomDisplayNameFallbackProvider {
    override fun getNameForRoomInvite() = "房间邀请"
    override fun getNameForEmptyRoom(isDirect: Boolean, leftMemberNames: List<String>) = "空房间"
    override fun getNameFor1member(name: String) = name
    override fun getNameFor2members(name1: String, name2: String) = "$name1、$name2"
    override fun getNameFor3members(name1: String, name2: String, name3: String) = "$name1、$name2、$name3"
    override fun getNameFor4members(name1: String, name2: String, name3: String, name4: String) = "$name1、$name2、$name3、$name4"
    override fun getNameFor4membersAndMore(name1: String, name2: String, name3: String, remainingCount: Int) = "$name1、$name2、$name3 等 $remainingCount 人"
    override fun excludedUserIds(roomId: String): List<String> = emptyList()
}
