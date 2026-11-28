package com.lanileigh.astrbotchat.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Update
    suspend fun update(profile: ProfileEntity)

    @Delete
    suspend fun delete(profile: ProfileEntity)
}

@Dao
interface PersonaDao {
    @Query("SELECT * FROM personas ORDER BY name ASC")
    fun observeAll(): Flow<List<PersonaEntity>>

    @Query("SELECT * FROM personas ORDER BY name ASC")
    suspend fun all(): List<PersonaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(personas: List<PersonaEntity>)

    @Query("DELETE FROM personas")
    suspend fun clear()
}

@Dao
interface PersonaRegistryDao {
    @Query("SELECT * FROM persona_registry ORDER BY sortOrder ASC, code ASC")
    fun observeAll(): Flow<List<PersonaRegistryEntity>>

    @Query("SELECT * FROM persona_registry WHERE enabled = 1 ORDER BY sortOrder ASC, code ASC")
    suspend fun enabled(): List<PersonaRegistryEntity>

    @Query("SELECT * FROM persona_registry WHERE code = :code")
    suspend fun get(code: String): PersonaRegistryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PersonaRegistryEntity)

    @Delete
    suspend fun delete(entry: PersonaRegistryEntity)
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM chat_groups WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observe(profileId: String): Flow<List<GroupEntity>>

    @Query("SELECT * FROM chat_groups WHERE id = :id")
    suspend fun get(id: String): GroupEntity?

    @Insert
    suspend fun insert(group: GroupEntity)

    @Update
    suspend fun update(group: GroupEntity)

    @Delete
    suspend fun delete(group: GroupEntity)
}

@Dao
interface SessionDao {
    /** 私聊会话列表（不含群成员席位）。 */
    @Query(
        "SELECT * FROM sessions WHERE profileId = :profileId AND groupId IS NULL ORDER BY updatedAt DESC"
    )
    fun observePrivate(profileId: String): Flow<List<SessionEntity>>

    @Query(
        "SELECT * FROM sessions WHERE profileId = :profileId AND personaName = :personaName " +
            "AND groupId IS NULL ORDER BY updatedAt DESC"
    )
    fun observeByPersona(profileId: String, personaName: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE groupId = :groupId ORDER BY updatedAt ASC")
    fun observeMembers(groupId: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE groupId = :groupId ORDER BY updatedAt ASC")
    suspend fun membersOnce(groupId: String): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: String): SessionEntity?

    @Insert
    suspend fun insert(session: SessionEntity)

    @Update
    suspend fun update(session: SessionEntity)

    @Delete
    suspend fun delete(session: SessionEntity)

    @Query("DELETE FROM sessions WHERE groupId = :groupId")
    suspend fun deleteMembers(groupId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observe(sessionId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY createdAt ASC")
    fun observeGroup(groupId: String): Flow<List<MessageEntity>>

    @Insert
    suspend fun insert(message: MessageEntity)

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt DESC LIMIT 1")
    fun observeLast(sessionId: String): Flow<MessageEntity?>

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT 1")
    fun observeLastGroup(groupId: String): Flow<MessageEntity?>

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recentGroup(groupId: String, limit: Int): List<MessageEntity>

    @Query("DELETE FROM messages WHERE sessionId = :sessionId")
    suspend fun clearSession(sessionId: String)

    @Query("DELETE FROM messages WHERE groupId = :groupId")
    suspend fun clearGroup(groupId: String)
}
