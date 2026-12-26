package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object RouteDashboard
@Serializable data object RouteContentHub
@Serializable data object RouteQuickControls
@Serializable data object RouteAboutDeveloper
@Serializable data object RouteAdvancedSearch
@Serializable data object RouteNewEpisodesManage
@Serializable data object RouteLiveTvManage
@Serializable data class RouteCategoryContent(val categoryId: Long)
@Serializable data class RouteSeriesDetailPreview(val seriesId: Long)
@Serializable data class RouteSeriesEditor(val categoryId: Long, val seriesId: Long = 0L)
@Serializable data class RouteSeriesManage(val seriesId: Long)
@Serializable data class RouteMovieEditor(val categoryId: Long, val movieId: Long = 0L)
@Serializable data class RouteProgramEditor(val categoryId: Long, val programId: Long = 0L)
@Serializable data class RouteLiveChannelEditor(val categoryId: Long, val channelId: Long = 0L)
@Serializable data class RouteAudioEditor(val categoryId: Long, val audioId: Long = 0L)
@Serializable data class RouteBookEditor(val categoryId: Long, val bookId: Long = 0L)
@Serializable data class RouteAppEditor(val categoryId: Long, val appId: Long = 0L)
@Serializable data object RouteFileManager
@Serializable data object RouteIdentitySettings
@Serializable data object RouteOccasions
@Serializable data object RouteViewers
@Serializable data object RouteSubscriptions
@Serializable data object RoutePolicyAndMikrotik
@Serializable data object RouteChatCenter
@Serializable data object RouteNotifications
@Serializable data object RouteReports
@Serializable data object RouteSettings
@Serializable data object RouteLiveStudio
@Serializable data object RouteViewerAppControl
@Serializable data class RouteFolderImport(val categoryId: Long, val sectionType: String, val targetSeriesId: Long = 0L, val targetSeasonId: Long = 0L)
@Serializable data class RouteVideoPlayer(val title: String, val source: String, val isLocalFile: Boolean, val subtitlePath: String = "")
