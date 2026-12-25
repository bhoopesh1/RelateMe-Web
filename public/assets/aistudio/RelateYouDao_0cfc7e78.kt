package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RelateYouDao {
    @Query("SELECT * FROM cached_spaces")
    fun observeSpaces(): Flow<List<CachedSpaceEntity>>

    @Query("SELECT * FROM cached_spaces")
    suspend fun getAllSpaces(): List<CachedSpaceEntity>

    @Query("SELECT * FROM cached_spaces WHERE id = :spaceId LIMIT 1")
    suspend fun getSpaceById(spaceId: String): CachedSpaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpaces(items: List<CachedSpaceEntity>)

    @Query("DELETE FROM cached_spaces WHERE id = :spaceId")
    suspend fun deleteSpaceById(spaceId: String)

    @Query("SELECT * FROM cached_trees WHERE spaceId = :spaceId")
    fun observeTrees(spaceId: String): Flow<List<CachedTreeEntity>>

    @Query("SELECT * FROM cached_trees")
    suspend fun getAllTrees(): List<CachedTreeEntity>

    @Query("SELECT * FROM cached_trees WHERE spaceId = :spaceId")
    suspend fun getTreesForSpace(spaceId: String): List<CachedTreeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrees(items: List<CachedTreeEntity>)

    @Query("DELETE FROM cached_trees WHERE id = :treeId")
    suspend fun deleteTreeById(treeId: String)

    @Query("DELETE FROM cached_trees WHERE spaceId = :spaceId")
    suspend fun clearTreesForSpace(spaceId: String)

    @Query("SELECT * FROM cached_persons WHERE spaceId = :spaceId")
    fun observePersons(spaceId: String): Flow<List<CachedPersonEntity>>

    @Query("SELECT * FROM cached_persons")
    suspend fun getAllPersons(): List<CachedPersonEntity>

    @Query("SELECT * FROM cached_persons WHERE spaceId = :spaceId")
    suspend fun getPersonsForSpace(spaceId: String): List<CachedPersonEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersons(items: List<CachedPersonEntity>)

    @Query("DELETE FROM cached_persons WHERE id = :personId")
    suspend fun deletePersonById(personId: String)

    @Query("DELETE FROM cached_persons WHERE spaceId = :spaceId")
    suspend fun clearPersonsForSpace(spaceId: String)

    @Query("SELECT * FROM cached_private_contacts WHERE spaceId = :spaceId AND ownerId = :ownerId")
    fun observePrivateContacts(spaceId: String, ownerId: String): Flow<List<CachedPrivateContactEntity>>

    @Query("SELECT * FROM cached_private_contacts")
    suspend fun getAllPrivateContacts(): List<CachedPrivateContactEntity>

    @Query("SELECT * FROM cached_private_contacts WHERE spaceId = :spaceId")
    suspend fun getPrivateContactsForSpace(spaceId: String): List<CachedPrivateContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivateContacts(items: List<CachedPrivateContactEntity>)

    @Query("DELETE FROM cached_private_contacts WHERE personId = :personId")
    suspend fun deletePrivateContactById(personId: String)

    @Query("DELETE FROM cached_private_contacts WHERE spaceId = :spaceId")
    suspend fun clearPrivateContactsForSpace(spaceId: String)

    @Query("SELECT * FROM cached_relationships WHERE spaceId = :spaceId")
    fun observeRelationships(spaceId: String): Flow<List<CachedRelationshipEntity>>

    @Query("SELECT * FROM cached_relationships")
    suspend fun getAllRelationships(): List<CachedRelationshipEntity>

    @Query("SELECT * FROM cached_relationships WHERE spaceId = :spaceId")
    suspend fun getRelationshipsForSpace(spaceId: String): List<CachedRelationshipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRelationships(items: List<CachedRelationshipEntity>)

    @Query("DELETE FROM cached_relationships WHERE id = :relationshipId")
    suspend fun deleteRelationshipById(relationshipId: String)

    @Query("DELETE FROM cached_relationships WHERE spaceId = :spaceId")
    suspend fun clearRelationshipsForSpace(spaceId: String)

    @Query("SELECT * FROM cached_custom_templates WHERE spaceId = :spaceId")
    fun observeCustomTemplates(spaceId: String): Flow<List<CachedCustomTemplateEntity>>

    @Query("SELECT * FROM cached_custom_templates")
    suspend fun getAllCustomTemplates(): List<CachedCustomTemplateEntity>

    @Query("SELECT * FROM cached_custom_templates WHERE spaceId = :spaceId")
    suspend fun getCustomTemplatesForSpace(spaceId: String): List<CachedCustomTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomTemplates(items: List<CachedCustomTemplateEntity>)

    @Query("DELETE FROM cached_custom_templates WHERE id = :templateId")
    suspend fun deleteCustomTemplateById(templateId: String)

    @Query("DELETE FROM cached_custom_templates WHERE spaceId = :spaceId")
    suspend fun clearCustomTemplatesForSpace(spaceId: String)

    @Query("SELECT * FROM cached_calling_names WHERE spaceId = :spaceId")
    fun observeCallingNames(spaceId: String): Flow<List<CachedCallingNameEntity>>

    @Query("SELECT * FROM cached_calling_names")
    suspend fun getAllCallingNames(): List<CachedCallingNameEntity>

    @Query("SELECT * FROM cached_calling_names WHERE spaceId = :spaceId")
    suspend fun getCallingNamesForSpace(spaceId: String): List<CachedCallingNameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallingNames(items: List<CachedCallingNameEntity>)

    @Query("DELETE FROM cached_calling_names WHERE id = :callingNameId")
    suspend fun deleteCallingNameById(callingNameId: String)

    @Query("DELETE FROM cached_calling_names WHERE spaceId = :spaceId")
    suspend fun clearCallingNamesForSpace(spaceId: String)

    @Query("SELECT * FROM cached_events WHERE spaceId = :spaceId")
    fun observeEvents(spaceId: String): Flow<List<CachedEventEntity>>

    @Query("SELECT * FROM cached_events")
    suspend fun getAllEvents(): List<CachedEventEntity>

    @Query("SELECT * FROM cached_events WHERE spaceId = :spaceId")
    suspend fun getEventsForSpace(spaceId: String): List<CachedEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(items: List<CachedEventEntity>)

    @Query("DELETE FROM cached_events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: String)

    @Query("DELETE FROM cached_events WHERE spaceId = :spaceId")
    suspend fun clearEventsForSpace(spaceId: String)

    @Query("SELECT * FROM cached_memories WHERE spaceId = :spaceId ORDER BY createdAtMillis DESC, rowid DESC")
    fun observeMemories(spaceId: String): Flow<List<CachedMemoryEntity>>

    @Query("SELECT * FROM cached_memories ORDER BY createdAtMillis DESC, rowid DESC")
    suspend fun getAllMemories(): List<CachedMemoryEntity>

    @Query("SELECT * FROM cached_memories WHERE spaceId = :spaceId ORDER BY createdAtMillis DESC, rowid DESC")
    suspend fun getMemoriesForSpace(spaceId: String): List<CachedMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(items: List<CachedMemoryEntity>)

    @Query("DELETE FROM cached_memories WHERE id = :memoryId")
    suspend fun deleteMemoryById(memoryId: String)

    @Query("DELETE FROM cached_memories WHERE spaceId = :spaceId")
    suspend fun clearMemoriesForSpace(spaceId: String)

    @Query("SELECT * FROM cached_lending_records WHERE spaceId = :spaceId")
    fun observeLendingRecords(spaceId: String): Flow<List<CachedLendingRecordEntity>>

    @Query("SELECT * FROM cached_lending_records")
    suspend fun getAllLendingRecords(): List<CachedLendingRecordEntity>

    @Query("SELECT * FROM cached_lending_records WHERE spaceId = :spaceId")
    suspend fun getLendingRecordsForSpace(spaceId: String): List<CachedLendingRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLendingRecords(items: List<CachedLendingRecordEntity>)

    @Query("DELETE FROM cached_lending_records WHERE id = :recordId")
    suspend fun deleteLendingRecordById(recordId: String)

    @Query("DELETE FROM cached_lending_records WHERE spaceId = :spaceId")
    suspend fun clearLendingRecordsForSpace(spaceId: String)

    @Query("SELECT * FROM pending_mutations ORDER BY createdAtMillis ASC")
    fun observePendingMutations(): Flow<List<PendingMutationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingMutation(item: PendingMutationEntity)

    @Query("DELETE FROM pending_mutations WHERE id = :id")
    suspend fun deletePendingMutation(id: String)

    @Query("SELECT * FROM sync_conflicts ORDER BY detectedAtMillis DESC")
    fun observeConflicts(): Flow<List<SyncConflictEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConflict(item: SyncConflictEntity)

    @Query("DELETE FROM sync_conflicts WHERE id = :id")
    suspend fun deleteConflict(id: String)

    @Query("DELETE FROM cached_spaces WHERE ownerId != :guestUid AND id != :guestSpaceId AND id NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudSpaces(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_trees WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudTrees(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_persons WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudPersons(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_private_contacts WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudPrivateContacts(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_relationships WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudRelationships(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_custom_templates WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudCustomTemplates(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_calling_names WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudCallingNames(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_events WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudEvents(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_memories WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudMemories(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM cached_lending_records WHERE ownerId != :guestUid AND spaceId != :guestSpaceId AND spaceId NOT LIKE :guestAltPrefix")
    suspend fun deleteCloudLendingRecords(guestUid: String, guestSpaceId: String, guestAltPrefix: String)

    @Query("DELETE FROM pending_mutations")
    suspend fun clearAllPendingMutations()

    @Query("DELETE FROM sync_conflicts")
    suspend fun clearAllSyncConflicts()

    @Query("DELETE FROM cached_private_contacts")
    suspend fun wipeAllPrivateContacts()

    @Query("DELETE FROM cached_memories")
    suspend fun wipeAllMemories()

    @Query("DELETE FROM cached_events")
    suspend fun wipeAllEvents()

    @Query("DELETE FROM cached_calling_names")
    suspend fun wipeAllCallingNames()

    @Query("DELETE FROM cached_custom_templates")
    suspend fun wipeAllCustomTemplates()

    @Query("DELETE FROM cached_lending_records")
    suspend fun wipeAllLendingRecords()

    @Query("DELETE FROM cached_relationships")
    suspend fun wipeAllRelationships()

    @Query("DELETE FROM cached_persons")
    suspend fun wipeAllPersons()

    @Query("DELETE FROM cached_trees")
    suspend fun wipeAllTrees()

    @Query("DELETE FROM cached_spaces")
    suspend fun wipeAllSpaces()
}
