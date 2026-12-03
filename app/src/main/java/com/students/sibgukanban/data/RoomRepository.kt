package com.students.sibgukanban.data

import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.RoomMember

internal interface RoomRepository {
    suspend fun listRooms(): List<Room>
    suspend fun createRoom(name: String): Room
    suspend fun joinRoom(code: String): Room
    suspend fun getRoom(id: String): Room
    suspend fun listMembers(id: String): List<RoomMember>
    suspend fun roomAction(roomId: String, action: String, value: String? = null, memberId: String? = null)
}
