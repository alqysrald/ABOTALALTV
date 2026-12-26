package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.db.EpisodeEntity
import com.example.data.db.HeroSlideEntity
import com.example.data.db.MovieEntity
import com.example.data.db.NotificationEntity
import com.example.data.db.SeriesEntity
import com.example.data.db.SubscriptionCodeEntity
import com.example.data.db.ViewerEntity
import com.example.data.db.ViewingPolicyEntity
import com.example.data.model.EpisodeDisplayConfig
import com.example.data.model.HeroSliderConfig
import com.example.data.model.LoungeIconConfig
import com.example.data.repository.AbotalalRepository
import com.example.media.LocalStorageManager
import com.example.media.StreamValidator
import com.example.network.NetworkInfoProvider
import com.example.security.SecurityManager
import com.example.server.LocalStreamingServer
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AbotalalSystemTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: AbotalalRepository
    private lateinit var security: SecurityManager
    private lateinit var storage: LocalStorageManager
    private lateinit var server: LocalStreamingServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AbotalalRepository(db)
        security = SecurityManager(context)
        storage = LocalStorageManager(context, security)
        server = LocalStreamingServer(context, repo, storage, security, NetworkInfoProvider(context))
    }

    @After
    fun tearDown() = runBlocking {
        server.stop()
        db.close()
    }

    @Test
    fun `database initializes 15 categories with new_episodes beneath ramadan_series`() = runBlocking {
        repo.ensureInitialized()
        val cats = repo.getCategoriesSnapshot().sortedBy { it.sortOrder }
        assertEquals(15, cats.size)
        val ramadanIdx = cats.indexOfFirst { it.slug == "ramadan_series" }
        val newEpsIdx = cats.indexOfFirst { it.slug == "new_episodes" }
        assertTrue(ramadanIdx >= 0)
        assertEquals(ramadanIdx + 1, newEpsIdx)
        assertEquals("الحلقات الجديدة المضافة", cats[newEpsIdx].title)
        assertTrue(cats.any { it.title == "المكتبة الثقافية" })
        assertEquals(6, AbotalalRepository.SERIES_SUBCATEGORIES.size)
        assertEquals(6, AbotalalRepository.MOVIE_SUBCATEGORIES.size)
        assertTrue(repo.getAllSeriesSnapshot().isEmpty())
        assertTrue(repo.getAllMoviesSnapshot().isEmpty())
    }

    @Test
    fun `security prevents path traversal and dangerous uploads`() = runBlocking {
        val token = security.setupAdminPassword("Secret1234")
        assertTrue(token.isNotBlank())
        assertNotNull(security.verifyAdminPassword("Secret1234"))
        assertNull(security.verifyAdminPassword("WrongPass"))
        assertFalse(security.isSafeUploadFileName("payload.dex"))
        assertTrue(security.isSafeUploadFileName("episode_1.mp4"))
        assertNull(security.resolveSafeChild(storage.mediaRoot, "../../etc/passwd"))
        assertNotNull(security.resolveSafeChild(storage.mediaRoot, "videos/movie.mp4"))
    }

    @Test
    fun `chunked upload finalizes and orphan scan detects unlinked file`() = runBlocking {
        repo.ensureInitialized()
        val sampleBytes = "ABOTALAL_TV_VIDEO_BYTES_0123456789".toByteArray()
        storage.writeChunk("up1", 0, 0L, sampleBytes)
        val media = storage.finalizeChunkedUpload("up1", "sample_video.mp4", "videos")
        assertEquals(sampleBytes.size.toLong(), media.sizeBytes)
        val orphans = storage.findOrphanedFiles(repo.getAllReferencedMediaPaths())
        assertTrue(orphans.any { it.relativePath == "videos/sample_video.mp4" })
    }

    @Test
    fun `local server serves web ui, cairo fonts, catalog, search, 206 partial range video, and chat`() = runBlocking {
        repo.ensureInitialized()
        val moviesCat = repo.getCategoriesSnapshot().first { it.slug == "movies" }
        val seriesCat = repo.getCategoriesSnapshot().first { it.slug == "series" }

        val videoFile = File(storage.mediaRoot, "videos/test_movie.mp4")
        videoFile.parentFile?.mkdirs()
        videoFile.writeBytes("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toByteArray())

        val movieId = repo.saveMovie(
            MovieEntity(
                categoryId = moviesCat.id,
                title = "فيلم تجريبي حقيقي",
                subCategory = "الأفلام العربية",
                translationType = "أصلي",
                isNew = true,
                videoPath = "videos/test_movie.mp4",
                fileSizeBytes = videoFile.length()
            )
        )
        val seriesId = repo.saveSeries(
            SeriesEntity(
                categoryId = seriesCat.id,
                title = "قيامة عثمان",
                subCategory = "المسلسلات التركية",
                translationType = "مترجم",
                isNew = true,
                releaseYear = 2023,
                seasonsCount = 1
            )
        )
        val season = repo.getSeasonsSnapshot(seriesId).first()
        repo.saveEpisode(
            EpisodeEntity(
                seriesId = seriesId,
                seasonId = season.id,
                episodeNumber = 1,
                title = "الحلقة 1",
                videoPath = "videos/test_movie.mp4"
            )
        )

        // Auto-notification check
        val autoNotif = repo.maybeAutoNotifyNewContent("NEW_SERIES", "مسلسل جديد", "قيامة عثمان")
        assertNotNull(autoNotif)

        val port = ServerSocket(0).use { it.localPort }
        val startResult = server.start(port)
        assertTrue(startResult.isSuccess)

        val client = OkHttpClient()
        val base = "http://127.0.0.1:$port"

        // 1. Web client HTML & Font asset
        client.newCall(Request.Builder().url("$base/").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val html = resp.body?.string().orEmpty()
            assertTrue(html.contains("ABOTALAL"))
            assertTrue(html.contains("778215553"))
            assertTrue(html.contains("700897775"))
        }
        client.newCall(Request.Builder().url("$base/fonts/cairo-regular.ttf").build()).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        // 2. Bootstrap & viewer registration
        val bootJson = client.newCall(Request.Builder().url("$base/api/v1/bootstrap").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            resp.body?.string().orEmpty()
        }
        val token = Regex("\"sessionToken\":\"([^\"]+)\"").find(bootJson)?.groupValues?.get(1).orEmpty()
        assertTrue(token.isNotBlank())

        // 3. Catalog includes recentEpisodes & latestSeries
        client.newCall(Request.Builder().url("$base/api/v1/catalog?token=$token").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = resp.body?.string().orEmpty()
            assertTrue(body.contains("فيلم تجريبي حقيقي"))
            assertTrue(body.contains("قيامة عثمان"))
            assertTrue(body.contains("recentEpisodes"))
            assertTrue(body.contains("latestSeries"))
        }

        // 4. Advanced Search endpoint
        client.newCall(Request.Builder().url("$base/api/v1/search?q=عثمان&translationType=مترجم").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val searchBody = resp.body?.string().orEmpty()
            assertTrue(searchBody.contains("قيامة عثمان"))
            assertFalse(searchBody.contains("فيلم تجريبي حقيقي"))
        }

        // 5. HTTP Range Request (206 Partial Content)
        val rangeReq = Request.Builder()
            .url("$base/media/stream/MOVIE/$movieId?token=$token")
            .header("Range", "bytes=0-9")
            .build()
        client.newCall(rangeReq).execute().use { resp ->
            assertEquals(206, resp.code)
            assertEquals("0123456789", resp.body?.string())
        }

        // 6. Chat send & fetch
        val chatReq = Request.Builder()
            .url("$base/api/v1/chat/send")
            .post("""{"sessionToken":"$token","body":"مرحباً من المتصفح"}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(chatReq).execute().use { resp ->
            assertEquals(200, resp.code)
        }
        client.newCall(Request.Builder().url("$base/api/v1/chat/history?token=$token").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("مرحباً من المتصفح"))
        }

        // 7. Restart & stop safety
        val restartRes = server.restart(port)
        assertTrue(restartRes.isSuccess)
        val stopped = server.stop()
        assertFalse(stopped.isRunning)
    }

    @Test
    fun `stream validator detects hls, dash, mkv, rtsp, and youtube ids`() {
        val validator = StreamValidator()
        val hls = validator.validateFormat("https://example.com/live/channel.m3u8", "HLS")
        assertTrue(hls.isFormatCompatible)
        assertEquals("HLS", hls.detectedType)

        val dash = validator.validateFormat("https://example.com/stream/manifest.mpd", "URL")
        assertTrue(dash.isFormatCompatible)
        assertEquals("DASH", dash.detectedType)

        val mkv = validator.validateFormat("https://example.com/video/movie.mkv", "URL")
        assertTrue(mkv.isFormatCompatible)
        assertEquals("MP4", mkv.detectedType)

        val ytWatch = validator.validateFormat("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "URL")
        assertTrue(ytWatch.isFormatCompatible)
        assertEquals("YOUTUBE", ytWatch.detectedType)
        assertEquals("dQw4w9WgXcQ", StreamValidator.extractYoutubeVideoId("https://youtu.be/dQw4w9WgXcQ"))

        val bad = validator.validateFormat("ftp://invalid/stream", "HLS")
        assertFalse(bad.isFormatCompatible)
    }

    @Test
    fun `subscription code redemption extends expiry, enforces maxUses, and unlocks paid content`() = runBlocking {
        repo.ensureInitialized()
        val policy = ViewingPolicyEntity(mode = "HYBRID")
        repo.saveViewingPolicy(policy)

        val viewerId = repo.upsertViewer(
            ViewerEntity(
                sessionToken = "tok-sub-1",
                displayName = "مشاهد مميز",
                subscriptionType = "FREE"
            )
        )
        val viewer = repo.getViewerById(viewerId)!!

        // Before redemption, PAID content is blocked
        val blockedAccess = security.checkViewerAccess(viewer, policy, 1L, "PAID", "MOVIE:10")
        assertFalse(blockedAccess.allowed)
        assertTrue(blockedAccess.requiresSubscriptionCode)

        // Create a single-use 60-minute code
        repo.saveSubscriptionCode(
            SubscriptionCodeEntity(
                code = "ABT-TEST99",
                label = "باقة تجريبية",
                durationMinutes = 60,
                maxUses = 1
            )
        )

        val firstRedeem = repo.redeemSubscriptionCode(viewer, "abt-test99")
        assertTrue(firstRedeem.isSuccess)
        val (updatedViewer, updatedCode) = firstRedeem.getOrThrow()
        assertEquals("PAID", updatedViewer.subscriptionType)
        assertEquals("ABT-TEST99", updatedViewer.activatedCode)
        assertTrue(updatedViewer.expiresAt > System.currentTimeMillis() + 30 * 60_000L)
        assertEquals(1, updatedCode.usedCount)

        // After redemption, PAID content is allowed
        val paidAccess = security.checkViewerAccess(updatedViewer, policy, 1L, "PAID", "MOVIE:10")
        assertTrue(paidAccess.allowed)

        // Second viewer fails because maxUses=1 is reached
        val viewer2Id = repo.upsertViewer(ViewerEntity(sessionToken = "tok-sub-2", displayName = "مشاهد 2"))
        val viewer2 = repo.getViewerById(viewer2Id)!!
        val secondRedeem = repo.redeemSubscriptionCode(viewer2, "ABT-TEST99")
        assertTrue(secondRedeem.isFailure)
    }

    @Test
    fun `viewer password hashing verifies matching password and rejects wrong password`() {
        val (hash, salt) = security.hashViewerPassword("MyPass2026!")
        assertTrue(hash.isNotBlank())
        assertTrue(salt.isNotBlank())
        assertTrue(security.verifyViewerPassword("MyPass2026!", hash, salt))
        assertFalse(security.verifyViewerPassword("WrongPass!", hash, salt))
    }

    @Test
    fun `local storage detects svg mime type accurately`() {
        assertEquals("image/svg+xml", LocalStorageManager.detectMimeType("category_icon.SVG"))
        assertEquals("video/mp4", LocalStorageManager.detectMimeType("episode_1.mp4"))
    }

    @Test
    fun `hero slides, display configs, icon configs, and deep-link notifications persist properly`() = runBlocking {
        repo.ensureInitialized()

        val epDisplay = EpisodeDisplayConfig(
            layoutMode = "GRID",
            columnsCount = 4,
            columnWidthPx = 240,
            cardSize = "LARGE",
            spacingPx = 16
        )
        repo.saveEpisodeDisplayConfig(epDisplay)
        assertEquals(epDisplay, repo.getEpisodeDisplaySnapshot())

        val sliderCfg = HeroSliderConfig(mode = "MANUAL", autoSlideSec = 7, maxAutoSlides = 3)
        repo.saveHeroSliderConfig(sliderCfg)
        assertEquals(sliderCfg, repo.getHeroSliderConfigSnapshot())

        val iconCfg = LoungeIconConfig(
            sizePx = 54,
            cornerRadiusPx = 18,
            borderWidthPx = 2,
            borderColorHex = "#FFD700",
            bgColorHex = "#102A43"
        )
        repo.saveIconConfig(iconCfg)
        assertEquals(iconCfg, repo.getIconConfigSnapshot())

        val slideId = repo.saveHeroSlide(
            HeroSlideEntity(
                slideType = "AD",
                title = "عرض خاص",
                subtitle = "اشتراك شهري",
                badgeText = "إعلان",
                buttonText = "اشترك الآن",
                actionUrl = "https://example.com"
            )
        )
        val slides = repo.getHeroSlidesSnapshot()
        assertTrue(slides.any { it.id == slideId && it.slideType == "AD" && it.title == "عرض خاص" })

        val notifId = repo.saveNotification(
            NotificationEntity(
                type = "NEW_EPISODE",
                title = "حلقة جديدة",
                body = "الحلقة 5 متوفرة الآن",
                targetContentType = "EPISODE",
                targetContentId = 42L
            )
        )
        val notifs = repo.getAllNotificationsSnapshot()
        val savedNotif = notifs.firstOrNull { it.id == notifId }
        assertNotNull(savedNotif)
        assertEquals("EPISODE", savedNotif?.targetContentType)
        assertEquals(42L, savedNotif?.targetContentId)
    }

    @Test
    fun `viewer app ping, pending subscription request, admin approval, and behavior tracking work end to end`(): Unit = runBlocking {
        repo.ensureInitialized()
        val port = ServerSocket(0).use { it.localPort }
        assertTrue(server.start(port).isSuccess)
        val client = OkHttpClient()
        val base = "http://127.0.0.1:$port"

        // 1. Ping discovery endpoint
        client.newCall(Request.Builder().url("$base/api/v1/ping").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = resp.body?.string().orEmpty()
            assertTrue(body.contains("ABOTALAL_TV"))
        }

        // 2. Register subscriber -> created as PENDING
        val regBody = """{"displayName":"أحمد السعيد","phoneNumber":"770123456","password":"Pass1234"}"""
            .toRequestBody("application/json".toMediaType())
        val regJson = client.newCall(Request.Builder().url("$base/api/v1/auth/register").post(regBody).build()).execute().use { resp ->
            assertEquals(200, resp.code)
            resp.body?.string().orEmpty()
        }
        assertTrue(regJson.contains("PENDING"))
        val token = Regex("\"sessionToken\":\"([^\"]+)\"").find(regJson)?.groupValues?.get(1).orEmpty()
        assertTrue(token.isNotBlank())

        // 3. Login while PENDING is rejected with 403
        val loginBody = """{"phoneNumber":"770123456","password":"Pass1234"}"""
            .toRequestBody("application/json".toMediaType())
        client.newCall(Request.Builder().url("$base/api/v1/auth/login").post(loginBody).build()).execute().use { resp ->
            assertEquals(403, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("PENDING"))
        }

        // 4. Admin approves viewer and assigns PAID subscription
        val pendingViewer = repo.getViewerByPhone("770123456")!!
        repo.upsertViewer(
            pendingViewer.copy(
                approvalStatus = "APPROVED",
                subscriptionType = "PAID",
                expiresAt = System.currentTimeMillis() + 86_400_000L
            )
        )

        // 5. Status & Login succeed after approval
        client.newCall(Request.Builder().url("$base/api/v1/auth/status?token=$token&phone=770123456").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("APPROVED"))
        }
        client.newCall(Request.Builder().url("$base/api/v1/auth/login").post(loginBody).build()).execute().use { resp ->
            assertEquals(200, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("\"ok\":true"))
        }

        // 6. Report viewer behavior telemetry and verify DB storage
        val behBody = """{"sessionToken":"$token","eventType":"PLAY_START","categoryTitle":"المسلسلات","contentType":"SERIES","contentId":1,"contentTitle":"قيامة عثمان","subCategory":"تركية"}"""
            .toRequestBody("application/json".toMediaType())
        client.newCall(Request.Builder().url("$base/api/v1/viewer/behavior").post(behBody).build()).execute().use { resp ->
            assertEquals(200, resp.code)
        }
        val events = repo.getAllBehaviorSnapshot()
        assertTrue(events.any { it.eventType == "PLAY_START" && it.contentTitle == "قيامة عثمان" && it.subCategory == "تركية" })

        server.stop()
    }

    @Test
    fun `youtube playlist fetcher extracts ids and parses rss and html`() {
        val fetcher = com.example.media.YouTubePlaylistFetcher
        assertEquals(
            "PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf",
            fetcher.extractPlaylistId("https://www.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")
        )
        assertEquals(
            "PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf",
            fetcher.extractPlaylistId("https://www.youtube.com/watch?v=abcDEF12345&list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")
        )
        assertEquals(
            "PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf",
            fetcher.extractPlaylistId("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")
        )
        assertNull(fetcher.extractPlaylistId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", fetcher.extractVideoId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", fetcher.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))

        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <title>مسلسل تجريبي</title>
              <entry>
                <yt:videoId>vid12345678</yt:videoId>
                <title>الحلقة الأولى</title>
                <media:group>
                  <media:description>وصف الحلقة</media:description>
                  <media:thumbnail url="https://i.ytimg.com/vi/vid12345678/hqdefault.jpg"/>
                </media:group>
              </entry>
            </feed>
        """.trimIndent()
        val (rssTitle, rssVideos) = fetcher.parseRssXml(sampleRss)
        assertEquals("مسلسل تجريبي", rssTitle)
        assertEquals(1, rssVideos.size)
        assertEquals("vid12345678", rssVideos.first().videoId)
        assertEquals("الحلقة الأولى", rssVideos.first().title)

        val sampleHtml = """
            <html><script>var ytInitialData = {"metadata":{"playlistMetadataRenderer":{"title":"قائمة HTML"}},"contents":[{"playlistVideoRenderer":{"videoId":"htm12345678","title":{"runs":[{"text":"الحلقة من HTML"}]},"thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/htm12345678/hqdefault.jpg"}]}}}]};</script></html>
        """.trimIndent()
        val (htmlTitle, htmlVideos) = fetcher.parsePlaylistHtml(sampleHtml)
        assertEquals("قائمة HTML", htmlTitle)
        assertEquals(1, htmlVideos.size)
        assertEquals("htm12345678", htmlVideos.first().videoId)
        assertEquals("الحلقة من HTML", htmlVideos.first().title)
    }

    @Test
    fun `buildLoungeUrl handles port inclusion, port 80, and custom alias`() {
        assertEquals("http://192.168.43.1:8080", server.buildLoungeUrl("192.168.43.1", 8080, "", includePort = true))
        assertEquals("http://192.168.43.1", server.buildLoungeUrl("192.168.43.1", 8080, "", includePort = false))
        assertEquals("http://192.168.43.1", server.buildLoungeUrl("192.168.43.1", 80, "", includePort = true))
        assertEquals("http://tv.local:8080", server.buildLoungeUrl("192.168.43.1", 8080, "tv.local", includePort = true))
        assertEquals("http://tv.local", server.buildLoungeUrl("192.168.43.1", 8080, "tv.local", includePort = false))
        assertEquals("https://lounge.example.com", server.buildLoungeUrl("192.168.43.1", 8080, "https://lounge.example.com", includePort = true))
    }

    @Test
    fun `fallback images, live studio overlay, and download check endpoint work properly`(): Unit = runBlocking {
        repo.ensureInitialized()
        val fallbacks = com.example.data.model.FallbackImagesConfig(
            globalFallbackPath = "posters/global_fallback.png",
            defaultMoviePosterPath = "posters/movie_fallback.png"
        )
        repo.saveFallbackImages(fallbacks)
        assertEquals(fallbacks, repo.getFallbackImagesSnapshot())

        val overlay = com.example.data.model.LiveStudioOverlayConfig(
            studioTitle = "بث مباشر خاص",
            isLiveOnAir = true,
            tickerEnabled = true,
            tickerBadgeText = "مباشر",
            tickerItems = listOf("خبر تجريبي أول"),
            logoAnimation = "FLOAT"
        )
        repo.saveLiveStudioOverlay(overlay)
        assertEquals(overlay, repo.getLiveStudioOverlaySnapshot())

        val movieCat = repo.getCategoriesSnapshot().first { it.slug == "movies" }
        val videoFile = File(storage.mediaRoot, "videos/dl_test.mp4")
        videoFile.parentFile?.mkdirs()
        videoFile.writeBytes("DOWNLOAD_PAYLOAD_DATA".toByteArray())

        val freeMovieId = repo.saveMovie(
            MovieEntity(
                categoryId = movieCat.id,
                title = "فيلم مجاني",
                videoPath = "videos/dl_test.mp4",
                downloadEnabled = true,
                downloadAccessType = "FREE",
                fileSizeBytes = videoFile.length()
            )
        )
        val paidMovieId = repo.saveMovie(
            MovieEntity(
                categoryId = movieCat.id,
                title = "فيلم مدفوع",
                videoPath = "videos/dl_test.mp4",
                downloadEnabled = true,
                downloadAccessType = "PAID",
                fileSizeBytes = videoFile.length()
            )
        )
        val disabledMovieId = repo.saveMovie(
            MovieEntity(
                categoryId = movieCat.id,
                title = "فيلم بدون تحميل",
                videoPath = "videos/dl_test.mp4",
                downloadEnabled = false,
                downloadAccessType = "FREE",
                fileSizeBytes = videoFile.length()
            )
        )

        val viewerId = repo.upsertViewer(
            ViewerEntity(sessionToken = "dl-free-tok", displayName = "زائر مجاني", subscriptionType = "FREE")
        )
        assertTrue(viewerId > 0)

        val port = ServerSocket(0).use { it.localPort }
        assertTrue(server.start(port).isSuccess)
        val client = OkHttpClient()
        val base = "http://127.0.0.1:$port"

        // Bootstrap includes new settings fields
        client.newCall(Request.Builder().url("$base/api/v1/bootstrap?token=dl-free-tok").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = resp.body?.string().orEmpty()
            assertTrue(body.contains("fallbackImages"))
            assertTrue(body.contains("studioOverlay"))
            assertTrue(body.contains("downloadsGlobalEnabled"))
            assertTrue(body.contains("downloadsDefaultMode"))
        }

        // FREE download allowed
        client.newCall(Request.Builder().url("$base/api/v1/download/check/MOVIE/$freeMovieId?token=dl-free-tok").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("\"allowed\":true"))
        }
        // PAID download blocked for FREE viewer
        client.newCall(Request.Builder().url("$base/api/v1/download/check/MOVIE/$paidMovieId?token=dl-free-tok").build()).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = resp.body?.string().orEmpty()
            assertTrue(body.contains("\"allowed\":false"))
            assertTrue(body.contains("\"requiresCode\":true"))
        }
        // Disabled download blocked with 403
        client.newCall(Request.Builder().url("$base/api/v1/download/check/MOVIE/$disabledMovieId?token=dl-free-tok").build()).execute().use { resp ->
            assertEquals(403, resp.code)
            assertTrue(resp.body?.string().orEmpty().contains("\"allowed\":false"))
        }

        server.stop()
    }
}
