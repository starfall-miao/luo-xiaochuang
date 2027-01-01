package com.luoxiaochuang.room

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey


/**
 * @author sunshine
 * @date 2021/1/31
 * 开启小窗数据库实体类
 */
@Entity(
    tableName = "freeform_apps",
    indices = [Index(value = ["packageName", "activityName", "userId"], unique = true)],
)
class FreeFormAppsEntity(
    //用于排序
    @PrimaryKey(autoGenerate = true)
    val sortNum: Int,
    var packageName: String,
    var activityName: String,
    var userId: Int = 0
) {
    override fun toString(): String {
        return "FreeFormAppsEntity(sortNum=$sortNum, packageName='$packageName')"
    }
}
