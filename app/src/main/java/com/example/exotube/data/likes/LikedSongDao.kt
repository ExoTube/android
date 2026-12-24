package com.example.exotube.data.likes

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Una canción a la que se le puso el corazón alguna vez.
 *
 * Al quitarlo la fila se queda, con [isLiked] a false: así se recuerda cuál es su archivo y, si se
 * vuelve a poner el corazón, no se descarga otra vez.
 */
@Entity(tableName = "liked_songs", indices = [Index("mediaUri")])
data class LikedSongEntity(
    /** Ver [likeKey]. */
    @PrimaryKey val songKey: String,
    val title: String,
    val artist: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val channelUrl: String?,
    val videoId: String?,
    /** El archivo del teléfono; null si aún no se ha descargado (o si se borró). */
    val mediaUri: String?,
    val likedAt: Long,
    val isLiked: Boolean,
)

@Dao
interface LikedSongDao {

    @Query("SELECT * FROM liked_songs WHERE isLiked = 1 ORDER BY likedAt DESC")
    fun observeLiked(): Flow<List<LikedSongEntity>>

    /** [id] puede ser la clave o el archivo: la misma canción suena de las dos maneras. */
    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE isLiked = 1 AND (songKey = :id OR mediaUri = :id))")
    fun observeIsLiked(id: String): Flow<Boolean>

    @Query("SELECT * FROM liked_songs WHERE songKey = :id OR mediaUri = :id LIMIT 1")
    suspend fun find(id: String): LikedSongEntity?

    @Upsert
    suspend fun save(song: LikedSongEntity)

    @Query("UPDATE liked_songs SET isLiked = 0 WHERE songKey = :key")
    suspend fun unlike(key: String)

    @Query("UPDATE liked_songs SET mediaUri = :mediaUri WHERE songKey = :key")
    suspend fun setMediaUri(key: String, mediaUri: String)

    /** Un archivo del teléfono que ya no existe no puede gustar... */
    @Query("DELETE FROM liked_songs WHERE songKey = :mediaUri")
    suspend fun deleteLocal(mediaUri: String)

    /** ...pero si vino de internet sigue en la lista: se puede escuchar en línea o bajar otra vez. */
    @Query("UPDATE liked_songs SET mediaUri = NULL WHERE mediaUri = :mediaUri")
    suspend fun forgetFile(mediaUri: String)
}
