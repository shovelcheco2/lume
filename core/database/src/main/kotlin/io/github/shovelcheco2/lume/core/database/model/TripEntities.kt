package io.github.shovelcheco2.lume.core.database.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Items the user took out of trips; global, so the choice survives trips being planned again from other dates. */
@Entity(tableName = "trip_exclusion")
data class TripExclusionEntity(
    @PrimaryKey val mediaId: Long,
)
