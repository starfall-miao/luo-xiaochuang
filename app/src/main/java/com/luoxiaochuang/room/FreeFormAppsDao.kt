package com.luoxiaochuang.room

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * @author sunshine
 * @date 2021/1/31
 */
@Dao
interface FreeFormAppsDao {

    @Query("INSERT OR IGNORE INTO freeform_apps(packageName, activityName, userId) VALUES(:packageName, :activityName, :userId)")
    fun insert(packageName: String, activityName: String, userId: Int)

    @Query("DELETE FROM freeform_apps WHERE packageName = :packageName and activityName = :activityName and userId = :userId")
    fun delete(packageName: String, activityName: String, userId: Int)

    @Query("SELECT * FROM freeform_apps ORDER BY sortNum ASC")
    fun getAll() : LiveData<List<FreeFormAppsEntity>?>

    @Query("SELECT * FROM freeform_apps ORDER BY sortNum ASC")
    fun getAllByFlow() : Flow<List<FreeFormAppsEntity>?>

    @Query("SELECT packageName FROM freeform_apps")
    fun getAllName() : LiveData<List<String>?>

    @Query("SELECT * FROM freeform_apps ORDER BY sortNum ASC")
    fun getAllWithoutLiveData() : List<FreeFormAppsEntity>?

    @Query("SELECT COUNT(*) FROM freeform_apps")
    fun getCount(): Int

    @Query("DELETE FROM freeform_apps")
    fun deleteAll()

    @Delete
    fun deleteList(freeFormAppsEntityList: List<FreeFormAppsEntity>)

    @Update
    fun update(entity: FreeFormAppsEntity)
}
