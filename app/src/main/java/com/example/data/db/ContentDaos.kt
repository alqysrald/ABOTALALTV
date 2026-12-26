package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface SeriesDao {
    @Query("SELECT * FROM series ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<SeriesEntity>

    @Query("SELECT * FROM series WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SeriesEntity?

    @Query("SELECT * FROM series WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<SeriesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(series: SeriesEntity): Long

    @Update
    suspend fun update(series: SeriesEntity)

    @Delete
    suspend fun delete(series: SeriesEntity)

    @Query("UPDATE series SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViews(id: Long)

    @Query("DELETE FROM series")
    suspend fun deleteAll()
}

@Dao
interface SeasonDao {
    @Query("SELECT * FROM seasons WHERE seriesId = :seriesId ORDER BY sortOrder ASC, seasonNumber ASC")
    fun observeBySeries(seriesId: Long): Flow<List<SeasonEntity>>

    @Query("SELECT * FROM seasons WHERE seriesId = :seriesId ORDER BY sortOrder ASC, seasonNumber ASC")
    suspend fun getBySeries(seriesId: Long): List<SeasonEntity>

    @Query("SELECT * FROM seasons")
    suspend fun getAll(): List<SeasonEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(season: SeasonEntity): Long

    @Update
    suspend fun update(season: SeasonEntity)

    @Delete
    suspend fun delete(season: SeasonEntity)

    @Query("DELETE FROM seasons")
    suspend fun deleteAll()
}

@Dao
interface EpisodeDao {
    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY episodeNumber ASC, id ASC")
    fun observeBySeries(seriesId: Long): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE seasonId = :seasonId ORDER BY episodeNumber ASC, id ASC")
    fun observeBySeason(seasonId: Long): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes ORDER BY addedAt DESC")
    suspend fun getAll(): List<EpisodeEntity>

    @Query("SELECT * FROM episodes WHERE status = 'ACTIVE' ORDER BY addedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE status = 'ACTIVE' ORDER BY addedAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 30): List<EpisodeEntity>

    @Query("SELECT * FROM episodes ORDER BY viewCount DESC LIMIT :limit")
    fun observeTopEpisodes(limit: Int = 10): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY episodeNumber ASC, id ASC")
    suspend fun getBySeries(seriesId: Long): List<EpisodeEntity>

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId AND youtubeVideoId = :youtubeVideoId LIMIT 1")
    suspend fun getBySeriesAndYoutubeId(seriesId: Long, youtubeVideoId: String): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): EpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(episode: EpisodeEntity): Long

    @Update
    suspend fun update(episode: EpisodeEntity)

    @Delete
    suspend fun delete(episode: EpisodeEntity)

    @Query("UPDATE episodes SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViews(id: Long)

    @Query("DELETE FROM episodes")
    suspend fun deleteAll()
}

@Dao
interface MovieDao {
    @Query("SELECT * FROM movies ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<MovieEntity>

    @Query("SELECT * FROM movies WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MovieEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(movie: MovieEntity): Long

    @Update
    suspend fun update(movie: MovieEntity)

    @Delete
    suspend fun delete(movie: MovieEntity)

    @Query("UPDATE movies SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViews(id: Long)

    @Query("DELETE FROM movies")
    suspend fun deleteAll()
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<ProgramEntity>

    @Query("SELECT * FROM programs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProgramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(program: ProgramEntity): Long

    @Update
    suspend fun update(program: ProgramEntity)

    @Delete
    suspend fun delete(program: ProgramEntity)

    @Query("UPDATE programs SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViews(id: Long)

    @Query("DELETE FROM programs")
    suspend fun deleteAll()
}

@Dao
interface LiveChannelDao {
    @Query("SELECT * FROM live_channels ORDER BY sortOrder ASC, id DESC")
    fun observeAll(): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels WHERE categoryId = :categoryId ORDER BY sortOrder ASC, id DESC")
    fun observeByCategory(categoryId: Long): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels ORDER BY sortOrder ASC, id DESC")
    suspend fun getAll(): List<LiveChannelEntity>

    @Query("SELECT * FROM live_channels WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LiveChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(channel: LiveChannelEntity): Long

    @Update
    suspend fun update(channel: LiveChannelEntity)

    @Delete
    suspend fun delete(channel: LiveChannelEntity)

    @Query("UPDATE live_channels SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViews(id: Long)

    @Query("DELETE FROM live_channels")
    suspend fun deleteAll()
}

@Dao
interface AudioFileDao {
    @Query("SELECT * FROM audio_files ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<AudioFileEntity>>

    @Query("SELECT * FROM audio_files WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<AudioFileEntity>>

    @Query("SELECT * FROM audio_files ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<AudioFileEntity>

    @Query("SELECT * FROM audio_files WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AudioFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(audio: AudioFileEntity): Long

    @Update
    suspend fun update(audio: AudioFileEntity)

    @Delete
    suspend fun delete(audio: AudioFileEntity)

    @Query("UPDATE audio_files SET playCount = playCount + 1 WHERE id = :id")
    suspend fun incrementPlays(id: Long)

    @Query("DELETE FROM audio_files")
    suspend fun deleteAll()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Delete
    suspend fun delete(book: BookEntity)

    @Query("UPDATE books SET downloadCount = downloadCount + 1 WHERE id = :id")
    suspend fun incrementDownloads(id: Long)

    @Query("DELETE FROM books")
    suspend fun deleteAll()
}

@Dao
interface AndroidAppDao {
    @Query("SELECT * FROM android_apps ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<AndroidAppEntity>>

    @Query("SELECT * FROM android_apps WHERE categoryId = :categoryId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<AndroidAppEntity>>

    @Query("SELECT * FROM android_apps ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<AndroidAppEntity>

    @Query("SELECT * FROM android_apps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AndroidAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(app: AndroidAppEntity): Long

    @Update
    suspend fun update(app: AndroidAppEntity)

    @Delete
    suspend fun delete(app: AndroidAppEntity)

    @Query("UPDATE android_apps SET downloadCount = downloadCount + 1 WHERE id = :id")
    suspend fun incrementDownloads(id: Long)

    @Query("DELETE FROM android_apps")
    suspend fun deleteAll()
}

@Dao
interface PosterDao {
    @Query("SELECT * FROM posters ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<PosterEntity>>

    @Query("SELECT * FROM posters ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<PosterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(poster: PosterEntity): Long

    @Update
    suspend fun update(poster: PosterEntity)

    @Delete
    suspend fun delete(poster: PosterEntity)

    @Query("DELETE FROM posters")
    suspend fun deleteAll()
}

@Dao
interface MediaFileDao {
    @Query("SELECT * FROM media_files ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MediaFileEntity>>

    @Query("SELECT * FROM media_files ORDER BY createdAt DESC")
    suspend fun getAll(): List<MediaFileEntity>

    @Query("SELECT * FROM media_files WHERE relativePath = :path LIMIT 1")
    suspend fun getByPath(path: String): MediaFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(file: MediaFileEntity): Long

    @Update
    suspend fun update(file: MediaFileEntity)

    @Delete
    suspend fun delete(file: MediaFileEntity)

    @Query("DELETE FROM media_files WHERE relativePath = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM media_files")
    suspend fun deleteAll()
}

@Dao
interface HeroSlideDao {
    @Query("SELECT * FROM hero_slides ORDER BY sortOrder ASC, createdAt DESC")
    fun observeAll(): Flow<List<HeroSlideEntity>>

    @Query("SELECT * FROM hero_slides ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAll(): List<HeroSlideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(slide: HeroSlideEntity): Long

    @Update
    suspend fun update(slide: HeroSlideEntity)

    @Delete
    suspend fun delete(slide: HeroSlideEntity)

    @Query("DELETE FROM hero_slides")
    suspend fun deleteAll()
}
