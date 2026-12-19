package com.example

import android.app.Application
import android.app.Notification
import android.content.Context
import android.media.session.MediaSession
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.ContactBubbleThread
import com.example.model.DeviceContact
import com.example.model.FolderIconKey
import com.example.model.FolderQuickSlot
import com.example.model.HomeFolderUi
import com.example.model.RadialFanDefaults
import com.example.model.RadialFanNotificationItem
import com.example.service.ActiveNotificationEntry
import com.example.service.VeilNotificationListener
import com.example.ui.LauncherViewModel
import com.example.ui.buildRadialFanNotificationsByFolderId
import com.example.ui.components.AdaptiveBubbleDisplay
import com.example.ui.components.NotificationBoxSelection
import com.example.ui.components.RADIAL_ADAPTIVE_NOTIF_SLOT_ID
import com.example.ui.components.RADIAL_BUTTON_SETTINGS_ID
import com.example.ui.components.RADIAL_CLEAR_LOCKIN_GRACE_MS
import com.example.ui.components.RadialArcTarget
import com.example.ui.components.RadialFanGestureState
import com.example.ui.components.RadialFanTier
import com.example.ui.components.SubArcSlot
import com.example.ui.components.buildExpandedNotificationBoxModel
import com.example.ui.components.canCommitClearNotifications
import com.example.ui.components.computeExpandedNotificationBoxBounds
import com.example.ui.components.computeRadialArcLayout
import com.example.ui.components.computeRadialClearAllPillBounds
import com.example.ui.components.computeRadialNotificationStackBounds
import com.example.ui.components.computeRadialRimNotificationDots
import com.example.ui.components.computeRadialSubArcLayout
import com.example.ui.components.hitTestRadialSlot
import com.example.ui.components.isAngleInBottomDeadZone
import com.example.ui.components.resolveFolderSubArcModel
import com.example.ui.components.resolveRadialFolderIconStyle
import com.example.ui.components.resolveRadialTarget
import com.example.ui.components.resolveRadialTierThresholdsDp
import com.example.ui.components.stepRadialFanGesture
import com.example.ui.filterRadialFanNotifications
import com.example.ui.screens.HomeNotificationLayoutCandidate
import com.example.ui.screens.computeNotificationPreviewPushOffsets
import com.example.ui.screens.resolveNotificationPreviewSide
import com.example.ui.theme.AdaptiveContrastState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RadialFanAndNotificationsTest {

  @Test
  fun `notification listener access check matches enabled component names cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val component = VeilNotificationListener.componentName(context)

    Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
    assertFalse(VeilNotificationListener.hasNotificationAccess(context))

    Settings.Secure.putString(
      context.contentResolver,
      "enabled_notification_listeners",
      "com.other.app/com.other.Listener:${component.flattenToString()}",
    )
    assertTrue(VeilNotificationListener.hasNotificationAccess(context))

    Settings.Secure.putString(
      context.contentResolver,
      "enabled_notification_listeners",
      component.flattenToShortString(),
    )
    assertTrue(VeilNotificationListener.hasNotificationAccess(context))
  }

  @Test
  fun `notification listener filters ongoing media and self notifications while counting real app alerts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val user = Process.myUserHandle()

    fun makeSbn(
      pkg: String,
      id: Int,
      title: String? = null,
      text: String? = null,
      flags: Int = 0,
      template: String? = null,
      category: String? = null,
      mediaSessionToken: MediaSession.Token? = null,
      postTime: Long = 1000L + id,
    ): StatusBarNotification {
      val extras = Bundle().apply {
        if (title != null) putCharSequence(Notification.EXTRA_TITLE, title)
        if (text != null) putCharSequence(Notification.EXTRA_TEXT, text)
        if (template != null) putString(Notification.EXTRA_TEMPLATE, template)
        if (mediaSessionToken != null) putParcelable(Notification.EXTRA_MEDIA_SESSION, mediaSessionToken)
      }
      @Suppress("DEPRECATION")
      val notif = Notification.Builder(context)
        .setContentTitle(title ?: "")
        .setContentText(text ?: "")
        .setExtras(extras)
        .apply { if (category != null) setCategory(category) }
        .build()
      notif.flags = notif.flags or flags
      return StatusBarNotification(pkg, pkg, id, null, 10000, 0, 0, notif, user, postTime)
    }

    val selfSbn = makeSbn(context.packageName, 1, title = "Veil Edge", text = "Active")
    assertFalse(VeilNotificationListener.isNotificationEligible(context, selfSbn))

    val ongoingSbn = makeSbn(
      "com.example.vpn",
      2,
      title = "VPN Connected",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, ongoingSbn))

    val mediaStyleSbn = makeSbn(
      "com.spotify.music",
      3,
      title = "Track",
      text = "Artist",
      template = Notification.MediaStyle::class.java.name,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, mediaStyleSbn))

    val summarySbn = makeSbn(
      "com.whatsapp",
      4,
      title = "2 messages",
      flags = Notification.FLAG_GROUP_SUMMARY,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, summarySbn))

    val msg1 = makeSbn("com.whatsapp", 10, title = "Alex", text = "Hey there!", postTime = 5000L)
    val msg2 = makeSbn("com.whatsapp", 11, title = "Alex", text = "On my way", postTime = 7000L)
    val mail = makeSbn("com.google.android.gm", 12, title = "Receipt", text = "Order confirmed", postTime = 6000L)

    val entries = listOfNotNull(
      VeilNotificationListener.toEntry(context, selfSbn),
      VeilNotificationListener.toEntry(context, ongoingSbn),
      VeilNotificationListener.toEntry(context, mediaStyleSbn),
      VeilNotificationListener.toEntry(context, summarySbn),
      VeilNotificationListener.toEntry(context, msg1),
      VeilNotificationListener.toEntry(context, msg2),
      VeilNotificationListener.toEntry(context, mail),
    )

    val snapshot = VeilNotificationListener.buildSnapshot(entries, isConnected = true)
    assertTrue(snapshot.isConnected)
    assertEquals(2, snapshot.unreadCountsByPackage["com.whatsapp"])
    assertEquals(1, snapshot.unreadCountsByPackage["com.google.android.gm"])
    assertEquals(setOf("com.whatsapp|0", "com.google.android.gm|0"), snapshot.unreadBadgeKeys)
    assertEquals("Alex: On my way", snapshot.latestPreviewByBadgeKey["com.whatsapp|0"]?.message)
    assertEquals("Receipt: Order confirmed", snapshot.latestPreviewByBadgeKey["com.google.android.gm|0"]?.message)
  }

  @Test
  fun `radial folder arc places Button Settings far-left, expands radius, clamps near screen edges, and respects deadzone`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val folders = listOf("f1", "f2", "f3", "f4", "f5").map { id ->
      HomeFolderUi(
        folder = AppFolder(id = id, name = id.uppercase()),
        apps = emptyList(),
        isExpanded = false,
      )
    }

    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertEquals(entries.size, centerLayout.slots.size)
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, centerLayout.slots.first().entryId)
    assertTrue(centerLayout.slots.first().centerPx.x < centerLayout.slots.last().centerPx.x)
    assertTrue(centerLayout.radiusPx >= 170f)
    val minAdjacentChordPx = centerLayout.slots.zipWithNext { a, b ->
      (b.centerPx - a.centerPx).getDistance()
    }.minOrNull() ?: 0f
    assertTrue(minAdjacentChordPx >= 52f)

    // Center deadzone and downward outside arc return null
    assertNull(hitTestRadialSlot(centerLayout, Offset(206f, 750f)))
    assertNull(hitTestRadialSlot(centerLayout, Offset(206f, 845f)))
    // Sliding toward far-left targets ButtonSettings; top folder targets that folder
    val leftSlot = hitTestRadialSlot(centerLayout, centerLayout.slots.first().centerPx)
    assertEquals(RadialArcTarget.ButtonSettings, resolveRadialTarget(leftSlot, folders))
    val midSlot = hitTestRadialSlot(centerLayout, centerLayout.slots[3].centerPx)
    assertEquals(RadialArcTarget.Folder("f3"), resolveRadialTarget(midSlot, folders))

    // Left-edge, right-edge, and bottom-edge origins never clip any slot off-screen
    listOf(
      Offset(48f, 760f),
      Offset(360f, 760f),
      Offset(364f, 760f),
      Offset(206f, 848f),
    ).forEach { edgeOrigin ->
      val edgeLayout = computeRadialArcLayout(
        originPx = edgeOrigin,
        screenWidthPx = 412f,
        screenHeightPx = 892f,
        density = 1f,
        entryIds = entries,
      )
      assertTrue(edgeLayout.slots.all { it.centerPx.x in 38f..374f && it.centerPx.y in 40f..852f })
    }
  }

  @Test
  fun `notification preview displays on side with most screen space, pushes overlapping icons below, and restores on dismiss`() {
    // 1) Side resolution & midpoint width capping
    val rightFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 290f,
      anchorWidthDp = 110f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = true,
    )
    assertTrue(rightFolder.alignEnd)
    assertEquals(260f, rightFolder.maxPreviewWidthDp, 0.01f)

    val draggedRightFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 340f,
      anchorWidthDp = 50f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = false,
    )
    assertTrue(draggedRightFolder.alignEnd)
    assertEquals(260f, draggedRightFolder.maxPreviewWidthDp, 0.01f)

    val draggedLeftFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 10f,
      anchorWidthDp = 100f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = true,
    )
    assertFalse(draggedLeftFolder.alignEnd)
    assertEquals(260f, draggedLeftFolder.maxPreviewWidthDp, 0.01f)

    val midpointFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 180f,
      anchorWidthDp = 48f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = false,
    )
    assertTrue(midpointFolder.alignEnd)
    assertEquals(228f, midpointFolder.maxPreviewWidthDp, 0.01f)

    // 2) Left-aligned cascading push offsets + clean restore on dismiss
    val folder = HomeNotificationLayoutCandidate(
      itemId = "folder_msg",
      restingLeftDp = 0f,
      restingTopDp = 200f,
      baseWidthDp = 160f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 220f,
      expandedHeightDp = 112f,
      isShowingPreview = true,
    )
    val belowInSameCol = HomeNotificationLayoutCandidate(
      itemId = "fav_phone",
      restingLeftDp = 0f,
      restingTopDp = 256f,
      baseWidthDp = 150f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 150f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )
    val thirdRowCascaded = HomeNotificationLayoutCandidate(
      itemId = "fav_cam",
      restingLeftDp = 0f,
      restingTopDp = 312f,
      baseWidthDp = 150f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 150f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )
    val otherColumn = HomeNotificationLayoutCandidate(
      itemId = "fav_notes",
      restingLeftDp = 230f,
      restingTopDp = 256f,
      baseWidthDp = 120f,
      baseHeightDp = 48f,
      expandedLeftDp = 230f,
      expandedRightDp = 350f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )

    val offsets = computeNotificationPreviewPushOffsets(
      candidates = listOf(folder, belowInSameCol, thirdRowCascaded, otherColumn),
      minVerticalGapDp = 6f,
    )
    assertEquals(62f, offsets["fav_phone"] ?: 0f, 0.01f)
    assertEquals(60f, offsets["fav_cam"] ?: 0f, 0.01f)
    assertFalse(offsets.containsKey("fav_notes"))

    val cleared = computeNotificationPreviewPushOffsets(
      candidates = listOf(
        folder.copy(expandedHeightDp = 48f, isShowingPreview = false),
        belowInSameCol,
        thirdRowCascaded,
        otherColumn,
      ),
    )
    assertTrue(cleared.isEmpty())

    // 3) Right-aligned leftward-extending preview pushes icon under its expanded span without moving far-left icon
    val rightPushOffsets = computeNotificationPreviewPushOffsets(
      candidates = listOf(
        HomeNotificationLayoutCandidate(
          itemId = "folder_right",
          restingLeftDp = 290f,
          restingTopDp = 200f,
          baseWidthDp = 110f,
          baseHeightDp = 48f,
          expandedLeftDp = 140f,
          expandedRightDp = 400f,
          expandedHeightDp = 110f,
          isShowingPreview = true,
        ),
        HomeNotificationLayoutCandidate(
          itemId = "app_under_preview",
          restingLeftDp = 160f,
          restingTopDp = 250f,
          baseWidthDp = 100f,
          baseHeightDp = 48f,
          expandedLeftDp = 160f,
          expandedRightDp = 260f,
          expandedHeightDp = 48f,
          isShowingPreview = false,
        ),
        HomeNotificationLayoutCandidate(
          itemId = "app_far_left",
          restingLeftDp = 0f,
          restingTopDp = 250f,
          baseWidthDp = 120f,
          baseHeightDp = 48f,
          expandedLeftDp = 0f,
          expandedRightDp = 120f,
          expandedHeightDp = 48f,
          isShowingPreview = false,
        ),
      ),
      minVerticalGapDp = 6f,
    )
    assertEquals(66f, rightPushOffsets["app_under_preview"] ?: 0f, 0.01f)
    assertFalse(rightPushOffsets.containsKey("app_far_left"))
  }

  @Test
  fun `folder placement toggles absorb to radial fan, move to desktop, and round-trip through backup json`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    val desktopOnly = AppFolder(
      id = "desk_only",
      name = "DeskOnly",
      iconKey = FolderIconKey.TOOLS,
      appKeys = listOf("com.app.one"),
      offsetXdp = 48f,
      offsetYdp = 300f,
      showOnDesktop = true,
      showInRadialFan = false,
    )
    val fanOnly = AppFolder(
      id = "fan_only",
      name = "FanOnly",
      iconKey = FolderIconKey.WORK,
      appKeys = listOf("com.app.two"),
      showOnDesktop = false,
      showInRadialFan = true,
    )
    repo.upsertFolder(desktopOnly)
    repo.upsertFolder(fanOnly)

    val initial = repo.preferencesFlow.first().folders
    val initialDesk = initial.first { it.id == "desk_only" }
    val initialFan = initial.first { it.id == "fan_only" }
    assertTrue(initialDesk.showOnDesktop)
    assertFalse(initialDesk.showInRadialFan)
    assertFalse(initialFan.showOnDesktop)
    assertTrue(initialFan.showInRadialFan)

    repo.absorbFolderIntoRadialFan("desk_only")
    val afterAbsorb = repo.preferencesFlow.first().folders.first { it.id == "desk_only" }
    assertFalse(afterAbsorb.showOnDesktop)
    assertTrue(afterAbsorb.showInRadialFan)
    assertEquals(48f, afterAbsorb.offsetXdp)

    repo.moveFolderToDesktop("fan_only")
    val afterMove = repo.preferencesFlow.first().folders.first { it.id == "fan_only" }
    assertTrue(afterMove.showOnDesktop)
    assertFalse(afterMove.showInRadialFan)

    val backupJson = repo.exportBackupJson()
    repo.deleteFolder("desk_only")
    repo.deleteFolder("fan_only")
    assertTrue(repo.importBackupJson(backupJson))

    val restored = repo.preferencesFlow.first().folders
    val restoredDesk = restored.first { it.id == "desk_only" }
    val restoredFan = restored.first { it.id == "fan_only" }
    assertFalse(restoredDesk.showOnDesktop)
    assertTrue(restoredDesk.showInRadialFan)
    assertTrue(restoredFan.showOnDesktop)
    assertFalse(restoredFan.showInRadialFan)
  }

  @Test
  fun `active bedtime notification detection and radial fan folder icon contrast resolve white in bedtime mode`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val user = Process.myUserHandle()

    fun makeBedtimeSbn(
      pkg: String,
      id: Int,
      title: String,
      text: String,
      flags: Int = Notification.FLAG_ONGOING_EVENT,
      actionTitles: List<String> = emptyList(),
    ): StatusBarNotification {
      val extras = Bundle().apply {
        putCharSequence(Notification.EXTRA_TITLE, title)
        putCharSequence(Notification.EXTRA_TEXT, text)
      }
      @Suppress("DEPRECATION")
      val builder = Notification.Builder(context)
        .setContentTitle(title)
        .setContentText(text)
        .setExtras(extras)
      actionTitles.forEach { actionTitle ->
        @Suppress("DEPRECATION")
        builder.addAction(0, actionTitle, null)
      }
      val notif = builder.build()
      notif.flags = notif.flags or flags
      return StatusBarNotification(pkg, pkg, id, null, 10000, 0, 0, notif, user, 1000L + id)
    }

    val wellbeingActive = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 1,
      title = "Bedtime mode is on",
      text = "Grayscale, Do Not Disturb",
      flags = Notification.FLAG_ONGOING_EVENT,
      actionTitles = listOf("Turn off", "Pause"),
    )
    assertTrue(VeilNotificationListener.isActiveBedtimeModeNotification(context, wellbeingActive))

    val systemModesActive = makeBedtimeSbn(
      pkg = "android",
      id = 2,
      title = "Bedtime",
      text = "On until 7:00 AM",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertTrue(VeilNotificationListener.isActiveBedtimeModeNotification(context, systemModesActive))

    val pausedNotice = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 3,
      title = "Bedtime mode paused",
      text = "Resumes at 11:00 PM",
      flags = Notification.FLAG_ONGOING_EVENT,
      actionTitles = listOf("Resume", "Turn off"),
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, pausedNotice))

    val upcomingReminder = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 4,
      title = "Bedtime mode",
      text = "Starts at 10:30 PM",
      flags = 0,
      actionTitles = listOf("Turn on now"),
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, upcomingReminder))

    val chatMention = makeBedtimeSbn(
      pkg = "com.whatsapp",
      id = 5,
      title = "Alex",
      text = "Bedtime mode is on for me too",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, chatMention))

    val snapshot = VeilNotificationListener.buildSnapshot(
      entries = emptyList(),
      isConnected = true,
      isBedtimeNotificationActive = true,
    )
    assertTrue(snapshot.isBedtimeNotificationActive)

    val normalDayLightStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = false,
        adaptiveNightContrastEnabled = true,
      ),
    )
    assertEquals(Color(0xFF10151E), normalDayLightStyle.untargetedIconTint)
    assertFalse(normalDayLightStyle.shouldTintUntargetedPackBitmap)

    val bedtimeLightWallpaperStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = true,
        adaptiveNightContrastEnabled = true,
      ),
    )
    assertEquals(Color.White, bedtimeLightWallpaperStyle.untargetedIconTint)
    assertTrue(bedtimeLightWallpaperStyle.untargetedShadowTint.luminance() < 0.05f)
    assertTrue(bedtimeLightWallpaperStyle.shouldTintUntargetedPackBitmap)
  }

  @Test
  fun `radial fan folder icon style binds to global color and preserves contrast on blurred dark backdrop`() {
    val customSkyColor = Color(0xFF4FC3F7)
    val blurredLightWallpaperStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = false,
        adaptiveNightContrastEnabled = true,
      ),
      globalFolderColor = customSkyColor,
      hasBlurredDarkBackdrop = true,
    )
    assertEquals(customSkyColor, blurredLightWallpaperStyle.untargetedIconTint)
    assertTrue(blurredLightWallpaperStyle.untargetedIconTint.luminance() > 0.35f)
    assertTrue(blurredLightWallpaperStyle.untargetedShadowTint.luminance() < 0.05f)

    val defaultBlurredStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(),
      globalFolderColor = null,
      hasBlurredDarkBackdrop = true,
    )
    assertEquals(Color(0xFFF3F6FC), defaultBlurredStyle.untargetedIconTint)

    val nightOverrideStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = true,
        isDimOrBedtime = true,
        adaptiveNightContrastEnabled = true,
      ),
      globalFolderColor = Color(0xFF1565C0),
      hasBlurredDarkBackdrop = true,
    )
    assertEquals(Color.White, nightOverrideStyle.untargetedIconTint)
  }

  @Test
  fun `radial fan deduplicates notifications surfaced by active quick-reply contact bubbles`() {
    val userHandle = Process.myUserHandle()
    val whatsappApp = AppItem(
      componentKey = "com.whatsapp/.Main|0",
      packageName = "com.whatsapp",
      className = "com.whatsapp.Main",
      label = "WhatsApp",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val slackApp = AppItem(
      componentKey = "com.slack/.Main|0",
      packageName = "com.slack",
      className = "com.slack.Main",
      label = "Slack",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val mailApp = AppItem(
      componentKey = "com.mail/.Main|0",
      packageName = "com.mail",
      className = "com.mail.Main",
      label = "Mail",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )

    val socialFolder = HomeFolderUi(
      folder = AppFolder(id = "social", name = "Social", iconKey = FolderIconKey.SOCIAL_CHAT_BUBBLES),
      apps = listOf(whatsappApp, slackApp),
      isExpanded = false,
    )
    val workFolder = HomeFolderUi(
      folder = AppFolder(id = "work", name = "Work", iconKey = FolderIconKey.WORK),
      apps = listOf(mailApp),
      isExpanded = false,
    )

    val activeBubble = ContactBubbleThread(
      threadId = "bubble_alice",
      contactKey = "alice",
      senderName = "Alice",
      initials = "AL",
      messageText = "See you soon!",
      timestampMs = 1_000L,
      unreadCount = 1,
      latestSbnKey = "0|com.whatsapp|1|null|100",
      sbnKeys = listOf("0|com.whatsapp|1|null|100", "0|com.slack|2|null|100"),
      packageName = "com.whatsapp",
      conversationIds = setOf("conv_shared_thread"),
    )

    val entries = listOf(
      ActiveNotificationEntry(
        sbnKey = "0|com.whatsapp|1|null|100",
        packageName = "com.whatsapp",
        userSerial = 0L,
        badgeKey = whatsappApp.badgeKey(),
        title = "Alice",
        text = "See you soon!",
        previewText = "Alice: See you soon!",
        timestampMs = 1_000L,
        conversationId = "wa_alice",
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.whatsapp|9|null|100",
        packageName = "com.whatsapp",
        userSerial = 0L,
        badgeKey = whatsappApp.badgeKey(),
        title = "Bob",
        text = "Ping",
        previewText = "Bob: Ping",
        timestampMs = 1_100L,
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.slack|2|null|100",
        packageName = "com.slack",
        userSerial = 0L,
        badgeKey = slackApp.badgeKey(),
        title = "Alice",
        text = "Thread update",
        previewText = "Alice: Thread update",
        timestampMs = 1_200L,
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.slack|3|null|100",
        packageName = "com.slack",
        userSerial = 0L,
        badgeKey = slackApp.badgeKey(),
        title = "Design Sync",
        text = "Merged PR",
        previewText = "Design Sync: Merged PR",
        timestampMs = 1_300L,
        conversationId = "CONV_SHARED_THREAD",
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.mail|4|null|100",
        packageName = "com.mail",
        userSerial = 0L,
        badgeKey = mailApp.badgeKey(),
        title = "Flight Confirmation",
        text = "Boarding at 8:15 PM",
        previewText = "Flight Confirmation: Boarding at 8:15 PM",
        timestampMs = 1_400L,
        conversationId = "mail_flight_1",
      ),
    )

    val filtered = filterRadialFanNotifications(
      entries = entries,
      activeContactBubbles = listOf(activeBubble),
    )
    assertEquals(1, filtered.size)
    assertEquals("0|com.mail|4|null|100", filtered.first().sbnKey)

    val byFolder = buildRadialFanNotificationsByFolderId(
      folders = listOf(socialFolder, workFolder),
      filteredEntries = filtered,
    )
    assertFalse(byFolder.containsKey("social"))
    assertEquals(1, byFolder["work"]?.size)
    assertEquals("Flight Confirmation", byFolder["work"]?.first()?.title)
  }

  @Test
  fun `radial fan clear all clears fan state only without canceling system notifications`() {
    val seeded = listOf(
      ActiveNotificationEntry(
        sbnKey = "0|com.mail|10|null|100",
        packageName = "com.mail",
        userSerial = 0L,
        badgeKey = "com.mail|0",
        title = "Inbox",
        text = "Quarterly summary",
        previewText = "Inbox: Quarterly summary",
        timestampMs = 5_000L,
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.calendar|11|null|100",
        packageName = "com.calendar",
        userSerial = 0L,
        badgeKey = "com.calendar|0",
        title = "Standup",
        text = "Starts in 10 minutes",
        previewText = "Standup: Starts in 10 minutes",
        timestampMs = 6_000L,
      ),
    )
    try {
      VeilNotificationListener.seedEntriesForTesting(seeded, isConnected = true)
      val app = ApplicationProvider.getApplicationContext<Application>()
      val viewModel = LauncherViewModel(app)

      viewModel.clearRadialFanNotifications()

      val systemShadeEntries = VeilNotificationListener.snapshotFlow.value.notifications
      assertEquals(2, systemShadeEntries.size)
      assertEquals(setOf("0|com.mail|10|null|100", "0|com.calendar|11|null|100"), systemShadeEntries.map { it.sbnKey }.toSet())

      val dismissedMap = seeded.associate { it.sbnKey to it.timestampMs }
      assertTrue(
        filterRadialFanNotifications(
          entries = seeded,
          activeContactBubbles = emptyList(),
          dismissedTimestampsByKey = dismissedMap,
        ).isEmpty(),
      )
      val refreshedEntry = seeded.first().copy(timestampMs = 7_500L, text = "Follow-up reply")
      val afterNewMessage = filterRadialFanNotifications(
        entries = listOf(refreshedEntry, seeded[1]),
        activeContactBubbles = emptyList(),
        dismissedTimestampsByKey = dismissedMap,
      )
      assertEquals(1, afterNewMessage.size)
      assertEquals(refreshedEntry.sbnKey, afterNewMessage.first().sbnKey)
    } finally {
      VeilNotificationListener.seedEntriesForTesting(emptyList(), isConnected = false)
    }
  }

  @Test
  fun `radial fan rim notification dots align with screen-edge-adjusted arc vectors and hide empty folders`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val unreadCounts = mapOf(
      "f1" to 2,
      "f2" to 0,
      "f3" to 1,
      "f5" to 4,
    )
    val rimRadiusPx = 29f

    val origins = listOf(
      Offset(206f, 760f),
      Offset(48f, 760f),
      Offset(364f, 760f),
    )

    origins.forEach { origin ->
      val layout = computeRadialArcLayout(
        originPx = origin,
        screenWidthPx = 412f,
        screenHeightPx = 892f,
        density = 1f,
        entryIds = entries,
      )
      val dots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = unreadCounts,
        rimRadiusPx = rimRadiusPx,
      )

      assertEquals(listOf("f1", "f3", "f5"), dots.map { it.folderId })

      dots.forEach { dot ->
        val slot = layout.slots.first { it.entryId == "folder_${dot.folderId}" }
        val expectedAngleDeg = Math.toDegrees(
          atan2((slot.centerPx.y - layout.originPx.y).toDouble(), (slot.centerPx.x - layout.originPx.x).toDouble()),
        ).toFloat()
        assertTrue(
          "Expected rim dot angle $expectedAngleDeg for ${dot.folderId} at origin $origin, got ${dot.angleDeg}",
          abs(dot.angleDeg - expectedAngleDeg) < 0.1f,
        )
        assertEquals(rimRadiusPx, dot.rimOffsetPx.getDistance(), 0.05f)
      }
    }

    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(
      computeRadialRimNotificationDots(
        layout = centerLayout,
        unreadCountByFolderId = mapOf("f1" to 0, "f2" to 0),
        rimRadiusPx = rimRadiusPx,
      ).isEmpty(),
    )
  }

  @Test
  fun `radial fan notification stack and clear all bounds stay onscreen near edges and thumb-scroll locks cleanly`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val screenW = 412f
    val screenH = 892f

    listOf(
      Offset(48f, 760f),
      Offset(364f, 760f),
      Offset(48f, 120f),
      Offset(364f, 120f),
    ).forEach { origin ->
      val layout = computeRadialArcLayout(
        originPx = origin,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
        entryIds = entries,
      )
      layout.slots.forEach { slot ->
        val stackBounds = computeRadialNotificationStackBounds(
          layout = layout,
          activeSlot = slot,
          visibleRowCount = 3,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
        )
        assertTrue("Stack left clipped for $origin: $stackBounds", stackBounds.left >= 12f)
        assertTrue("Stack right clipped for $origin: $stackBounds", stackBounds.right <= screenW - 12f)
        assertTrue("Stack top clipped for $origin: $stackBounds", stackBounds.top >= 12f)
        assertTrue("Stack bottom clipped for $origin: $stackBounds", stackBounds.bottom <= screenH - 12f)

        val pillBounds = computeRadialClearAllPillBounds(
          slotCenterPx = slot.centerPx,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
        )
        assertTrue("Clear All left clipped for $origin: $pillBounds", pillBounds.left >= 12f)
        assertTrue("Clear All right clipped for $origin: $pillBounds", pillBounds.right <= screenW - 12f)
        assertTrue("Clear All top clipped for $origin: $pillBounds", pillBounds.top >= 12f)
        assertTrue("Clear All bottom clipped for $origin: $pillBounds", pillBounds.bottom <= screenH - 12f)
      }
    }

    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val folder2Slot = centerLayout.slots.first { it.entryId == "folder_f2" }
    val counts = mapOf("f2" to 3)

    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = centerLayout,
      pointerPx = folder2Slot.centerPx,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals("folder_f2", gesture.activeSlotId)
    assertFalse(gesture.isStackScrollLocked)

    val lockPoint = folder2Slot.centerPx + Offset(0f, -34f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(0, gesture.highlightedNotificationIndex)

    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint + Offset(90f, -40f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(1, gesture.highlightedNotificationIndex)

    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint + Offset(-90f, -80f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(2, gesture.highlightedNotificationIndex)

    val gearSlot = centerLayout.slots.first { it.entryId == RADIAL_BUTTON_SETTINGS_ID }
    var gearGesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = centerLayout,
      pointerPx = gearSlot.centerPx,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, gearGesture.activeSlotId)
    assertFalse(gearGesture.isClearAllArmed)

    gearGesture = stepRadialFanGesture(
      current = gearGesture,
      layout = centerLayout,
      pointerPx = gearSlot.centerPx + Offset(0f, -36f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, gearGesture.activeSlotId)
    assertTrue(gearGesture.isClearAllArmed)
  }

  @Test
  fun `selecting notification in 5-way fan cancels package notifications on listener and clears rim dot`() {
    val canceledKeys = mutableListOf<String>()

    val myHandle = Process.myUserHandle()
    val groundNewsApp = AppItem(
      componentKey = "com.groundnews.app/.Main|0",
      packageName = "com.groundnews.app",
      className = "com.groundnews.app.Main",
      label = "Ground News",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val roborockApp = AppItem(
      componentKey = "com.roborock.smart/.Main|0",
      packageName = "com.roborock.smart",
      className = "com.roborock.smart.Main",
      label = "Roborock",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val newsFolderUi = HomeFolderUi(
      folder = AppFolder(
        id = "news_folder",
        name = "News",
        appKeys = listOf(groundNewsApp.componentKey),
        iconKey = FolderIconKey.NEWS,
      ),
      apps = listOf(groundNewsApp),
      isExpanded = false,
    )
    val homeFolderUi = HomeFolderUi(
      folder = AppFolder(
        id = "home_folder",
        name = "Home",
        appKeys = listOf(roborockApp.componentKey),
        iconKey = FolderIconKey.HOME,
      ),
      apps = listOf(roborockApp),
      isExpanded = false,
    )
    val foldersUi = listOf(newsFolderUi, homeFolderUi)

    val groundNewsEntry1 = ActiveNotificationEntry(
      sbnKey = "0|com.groundnews.app|101|null|1000",
      packageName = "com.groundnews.app",
      userSerial = 0L,
      badgeKey = "com.groundnews.app|0",
      title = "Breaking Blindspot",
      text = "Top headline coverage",
      previewText = "Breaking Blindspot: Top headline coverage",
      timestampMs = 10_000L,
      groupKey = "0|com.groundnews.app|g:news_group",
    )
    val groundNewsEntry2 = ActiveNotificationEntry(
      sbnKey = "0|com.groundnews.app|102|null|1000",
      packageName = "com.groundnews.app",
      userSerial = 0L,
      badgeKey = "com.groundnews.app|0",
      title = "Daily Briefing",
      text = "Morning digest ready",
      previewText = "Daily Briefing: Morning digest ready",
      timestampMs = 11_000L,
      groupKey = "0|com.groundnews.app|g:news_group",
    )
    val roborockEntry = ActiveNotificationEntry(
      sbnKey = "0|com.roborock.smart|201|null|1000",
      packageName = "com.roborock.smart",
      userSerial = 0L,
      badgeKey = "com.roborock.smart|0",
      title = "Roborock",
      text = "Cleaning finished",
      previewText = "Roborock: Cleaning finished",
      timestampMs = 12_000L,
      groupKey = "0|com.roborock.smart|g:vacuum",
    )

    try {
      VeilNotificationListener.cancelOnServiceHookForTesting = { keys ->
        canceledKeys.addAll(keys)
      }
      VeilNotificationListener.seedEntriesForTesting(
        entries = listOf(groundNewsEntry1, groundNewsEntry2, roborockEntry),
        isConnected = true,
      )

      val app = ApplicationProvider.getApplicationContext<Application>()
      val viewModel = LauncherViewModel(app)

      val layout = computeRadialArcLayout(
        originPx = Offset(206f, 760f),
        screenWidthPx = 412f,
        screenHeightPx = 892f,
        density = 1f,
        entryIds = listOf(RADIAL_BUTTON_SETTINGS_ID, "folder_news_folder", "folder_home_folder"),
      )

      val initialByFolder = buildRadialFanNotificationsByFolderId(
        folders = foldersUi,
        filteredEntries = VeilNotificationListener.snapshotFlow.value.notifications,
      )
      val initialDots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = initialByFolder.mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertEquals(listOf("news_folder", "home_folder"), initialDots.map { it.folderId })

      val selectedGroundNews = initialByFolder.getValue("news_folder").first()
      viewModel.openRadialFanNotification(selectedGroundNews)

      assertTrue(
        "Expected both Ground News notification keys to be canceled, got $canceledKeys",
        canceledKeys.containsAll(listOf(groundNewsEntry1.sbnKey, groundNewsEntry2.sbnKey)),
      )
      assertFalse(
        "Roborock notification must not be canceled when selecting Ground News",
        canceledKeys.contains(roborockEntry.sbnKey),
      )

      val remainingAfterGroundNews = VeilNotificationListener.snapshotFlow.value.notifications
      assertEquals(listOf(roborockEntry.sbnKey), remainingAfterGroundNews.map { it.sbnKey })

      val afterGroundNewsByFolder = buildRadialFanNotificationsByFolderId(
        folders = foldersUi,
        filteredEntries = remainingAfterGroundNews,
      )
      val dotsAfterGroundNews = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = afterGroundNewsByFolder.mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertEquals(listOf("home_folder"), dotsAfterGroundNews.map { it.folderId })

      val selectedRoborock = afterGroundNewsByFolder.getValue("home_folder").first()
      viewModel.openRadialFanNotification(selectedRoborock)
      assertTrue(canceledKeys.contains(roborockEntry.sbnKey))
      assertTrue(VeilNotificationListener.snapshotFlow.value.notifications.isEmpty())

      val finalDots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = buildRadialFanNotificationsByFolderId(
          folders = foldersUi,
          filteredEntries = VeilNotificationListener.snapshotFlow.value.notifications,
        ).mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertTrue("Expected all rim dots to disappear once all notifications are dismissed", finalDots.isEmpty())
    } finally {
      VeilNotificationListener.cancelOnServiceHookForTesting = null
      VeilNotificationListener.seedEntriesForTesting(emptyList(), isConnected = false)
    }
  }

  private fun makeTestApp(pkg: String, label: String): AppItem = AppItem(
    componentKey = "$pkg/.Main|0",
    packageName = pkg,
    className = "$pkg.Main",
    label = label,
    userHandle = Process.myUserHandle(),
    userSerialNumber = 0L,
    isWorkProfile = false,
    iconBitmap = null,
  )

  private fun makeRadialNotif(
    app: AppItem,
    sbnKey: String,
    title: String,
    message: String,
    timestampMs: Long,
    conversationId: String? = null,
  ): RadialFanNotificationItem = RadialFanNotificationItem(
    sbnKey = sbnKey,
    packageName = app.packageName,
    badgeKey = app.badgeKey(),
    app = app,
    title = title,
    message = message,
    timestampMs = timestampMs,
    groupKey = null,
    conversationId = conversationId,
    contentIntent = null,
  )

  @Test
  fun `radial fan 270 excludes bottom 90 degree dead zone for all folder counts and screen edge positions`() {
    val screenW = 412f
    val screenH = 892f
    val origins = listOf(
      Offset(206f, 446f), // Center
      Offset(206f, 760f), // Lower center
      Offset(206f, 848f), // Bottom edge
      Offset(42f, 760f),  // Bottom-left edge
      Offset(370f, 760f), // Bottom-right edge
      Offset(42f, 446f),  // Mid-left edge
      Offset(370f, 446f), // Mid-right edge
      Offset(206f, 96f),  // Near top center
      Offset(48f, 96f),   // Top-left corner
      Offset(364f, 96f),  // Top-right corner
    )

    // Verify dead-zone predicate directly around the bottom 90° cone (45°, 135°).
    assertTrue(isAngleInBottomDeadZone(90f))
    assertTrue(isAngleInBottomDeadZone(46f))
    assertTrue(isAngleInBottomDeadZone(134f))
    assertTrue(isAngleInBottomDeadZone(-270f))
    assertFalse(isAngleInBottomDeadZone(-90f))
    assertFalse(isAngleInBottomDeadZone(0f))
    assertFalse(isAngleInBottomDeadZone(180f))
    assertFalse(isAngleInBottomDeadZone(-180f))
    assertFalse(isAngleInBottomDeadZone(45f))
    assertFalse(isAngleInBottomDeadZone(-225f))

    for (folderCount in 1..9) {
      val entries = buildList {
        add(RADIAL_BUTTON_SETTINGS_ID)
        for (i in 1..folderCount) add("folder_f$i")
      }
      origins.forEach { origin ->
        val layout = computeRadialArcLayout(
          originPx = origin,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
          entryIds = entries,
        )
        assertEquals(entries.size, layout.slots.size)

        layout.slots.forEach { slot ->
          val actualAngleDeg = Math.toDegrees(
            atan2(
              (slot.centerPx.y - origin.y).toDouble(),
              (slot.centerPx.x - origin.x).toDouble(),
            ),
          ).toFloat()
          assertFalse(
            "Slot ${slot.entryId} fell into bottom 90° dead zone ($actualAngleDeg°) for count=$folderCount origin=$origin",
            isAngleInBottomDeadZone(actualAngleDeg),
          )
          assertTrue(
            "Slot ${slot.entryId} clipped horizontally (${slot.centerPx.x}) for count=$folderCount origin=$origin",
            slot.centerPx.x in 38f..(screenW - 38f),
          )
          assertTrue(
            "Slot ${slot.entryId} clipped vertically (${slot.centerPx.y}) for count=$folderCount origin=$origin",
            slot.centerPx.y in 40f..(screenH - 40f),
          )
        }

        // Hit-testing straight down beneath the dome inside the bottom 90° cone must always return null.
        assertNull(hitTestRadialSlot(layout, origin + Offset(0f, 110f)))
        assertNull(hitTestRadialSlot(layout, origin + Offset(30f, 110f)))
        assertNull(hitTestRadialSlot(layout, origin + Offset(-30f, 110f)))
      }
    }
  }

  @Test
  fun `radial fan 270 persists up to 4 folder quick slots across DataStore and JSON backup`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    val app1 = makeTestApp("com.example.mail", "Mail")
    val app2 = makeTestApp("com.example.chat", "Chat")
    val app3 = makeTestApp("com.example.extra", "Extra")
    val contact1 = DeviceContact(
      contactId = 101L,
      lookupKey = "lookup_alice",
      displayName = "Alice Carter",
      phoneNumbers = listOf("+15550101"),
      photoBitmap = null,
    )
    val contact2 = DeviceContact(
      contactId = 102L,
      lookupKey = "lookup_bob",
      displayName = "Bob Diaz",
      phoneNumbers = listOf("+15550102"),
      photoBitmap = null,
    )

    // Attempt to save 5 quick slots; repository must normalize and cap at max 4 while preserving order.
    val folderWithQuickSlots = AppFolder(
      id = "social_quick",
      name = "Social",
      iconKey = FolderIconKey.CHAT,
      appKeys = listOf(app1.componentKey, app2.componentKey),
      quickSlots = listOf(
        FolderQuickSlot.forApp(app1),
        FolderQuickSlot.forContact(contact1, "AC"),
        FolderQuickSlot.forApp(app2),
        FolderQuickSlot.forContact(contact2, "BD"),
        FolderQuickSlot.forApp(app3), // 5th slot -> capped out
      ),
    )

    repo.upsertFolder(folderWithQuickSlots)

    val stored = repo.preferencesFlow.first()
    val savedFolder = stored.folders.first { it.id == "social_quick" }
    assertEquals(4, savedFolder.quickSlots.size)
    assertTrue(savedFolder.quickSlots[0].isApp)
    assertEquals(app1.componentKey, savedFolder.quickSlots[0].appComponentKey)
    assertTrue(savedFolder.quickSlots[1].isContact)
    assertEquals("lookup_alice", savedFolder.quickSlots[1].contactLookupKey)
    assertEquals("AC", savedFolder.quickSlots[1].contactInitials)
    assertTrue(savedFolder.quickSlots[2].isApp)
    assertEquals(app2.componentKey, savedFolder.quickSlots[2].appComponentKey)
    assertTrue(savedFolder.quickSlots[3].isContact)
    assertEquals("lookup_bob", savedFolder.quickSlots[3].contactLookupKey)

    // Export JSON backup, delete folder from DataStore, and restore from JSON backup.
    val exportedJson = repo.exportBackupJson()
    assertTrue(exportedJson.contains("lookup_alice"))
    assertTrue(exportedJson.contains(app1.componentKey))

    repo.deleteFolder("social_quick")
    assertTrue(repo.preferencesFlow.first().folders.none { it.id == "social_quick" })

    val importResult = repo.importBackupJson(exportedJson)
    assertTrue("Expected backup import to succeed: $importResult", importResult)

    val restoredFolder = repo.preferencesFlow.first().folders.first { it.id == "social_quick" }
    assertEquals(4, restoredFolder.quickSlots.size)
    assertEquals(savedFolder.quickSlots, restoredFolder.quickSlots)
  }

  @Test
  fun `radial fan 270 adaptive 5th bubble groups 1 app 2 apps 3 plus apps and strictly deduplicates favorites`() {
    val pinnedApp = makeTestApp("com.example.slack", "Slack")
    val otherApp1 = makeTestApp("com.example.discord", "Discord")
    val otherApp2 = makeTestApp("com.example.telegram", "Telegram")
    val otherApp3 = makeTestApp("com.example.signal", "Signal")
    val smsApp = makeTestApp("com.google.android.apps.messaging", "Messages")

    val pinnedContact = DeviceContact(
      contactId = 201L,
      lookupKey = "lookup_maya",
      displayName = "Maya Lin",
      phoneNumbers = listOf("+15550201"),
      photoBitmap = null,
    )
    val mayaThread = ContactBubbleThread(
      threadId = "lookup_maya",
      contactKey = "lookup_maya",
      senderName = "Maya Lin",
      initials = "ML",
      photoBitmap = null,
      messageText = "Coffee at 3?",
      timestampMs = 5_000L,
      unreadCount = 2,
      latestSbnKey = "sbn_maya_1",
      sbnKeys = listOf("sbn_maya_1"),
      packageName = smsApp.packageName,
      hasMarkAsReadAction = true,
      conversationIds = setOf("conv_maya"),
    )

    val folderUi = HomeFolderUi(
      folder = AppFolder(
        id = "comm",
        name = "Comm",
        appKeys = listOf(
          pinnedApp.componentKey,
          otherApp1.componentKey,
          otherApp2.componentKey,
          otherApp3.componentKey,
          smsApp.componentKey,
        ),
        quickSlots = listOf(
          FolderQuickSlot.forApp(pinnedApp),
          FolderQuickSlot.forContact(pinnedContact, "ML"),
        ),
      ),
      apps = listOf(pinnedApp, otherApp1, otherApp2, otherApp3, smsApp),
      isExpanded = false,
    )

    val pinnedAppAlert = makeRadialNotif(pinnedApp, "sbn_slack_1", "Design Sync", "Starting soon", 6_000L)
    val pinnedContactAlert = makeRadialNotif(smsApp, "sbn_maya_1", "Maya Lin", "Coffee at 3?", 5_000L, conversationId = "conv_maya")
    val other1Alert = makeRadialNotif(otherApp1, "sbn_disc_1", "Guild", "Raid tonight", 4_000L)
    val other2Alert = makeRadialNotif(otherApp2, "sbn_tg_1", "Dev Chat", "Build is green", 7_000L)
    val other3Alert = makeRadialNotif(otherApp3, "sbn_sig_1", "Sam", "Sent photos", 3_000L)

    // Case 0: Only pinned app + pinned contact alerts -> 5th adaptive bubble MUST be hidden,
    // while both pinned slots show their active alerts.
    val onlyFavoritesModel = resolveFolderSubArcModel(
      folderUi = folderUi,
      folderNotifications = listOf(pinnedAppAlert, pinnedContactAlert),
      deviceContactsByKey = mapOf(pinnedContact.lookupKey to pinnedContact),
      pinnedContactThreadsByKey = mapOf(pinnedContact.lookupKey to mayaThread),
    )
    assertNull("5th bubble must not appear when only pinned favorites have alerts", onlyFavoritesModel.adaptiveNotificationSlot)
    assertEquals(2, onlyFavoritesModel.pinnedSlots.size)
    val slot0 = onlyFavoritesModel.pinnedSlots[0] as SubArcSlot.PinnedApp
    val slot1 = onlyFavoritesModel.pinnedSlots[1] as SubArcSlot.PinnedContact
    assertTrue(slot0.hasActiveAlert)
    assertEquals(1, slot0.activeNotifications.size)
    assertTrue(slot1.hasActiveAlert)
    assertEquals("lookup_maya", slot1.activeThread?.contactKey)

    // Case 1: 1 non-favorite app -> SingleApp display; pinned app & contact strictly excluded.
    val singleNonFavModel = resolveFolderSubArcModel(
      folderUi = folderUi,
      folderNotifications = listOf(pinnedAppAlert, pinnedContactAlert, other1Alert),
      deviceContactsByKey = mapOf(pinnedContact.lookupKey to pinnedContact),
      pinnedContactThreadsByKey = mapOf(pinnedContact.lookupKey to mayaThread),
    )
    val singleBubble = singleNonFavModel.adaptiveNotificationSlot
    assertTrue(singleBubble != null)
    assertEquals(1, singleBubble!!.distinctAppCount)
    assertEquals(listOf("sbn_disc_1"), singleBubble.notifications.map { it.sbnKey })
    assertEquals(AdaptiveBubbleDisplay.SingleApp(otherApp1), singleBubble.display)

    // Case 2: 2 non-favorite apps -> DualApps display ordered by recency (otherApp2 @ 7000 > otherApp1 @ 4000).
    val dualNonFavModel = resolveFolderSubArcModel(
      folderUi = folderUi,
      folderNotifications = listOf(pinnedAppAlert, pinnedContactAlert, other1Alert, other2Alert),
      deviceContactsByKey = mapOf(pinnedContact.lookupKey to pinnedContact),
      pinnedContactThreadsByKey = mapOf(pinnedContact.lookupKey to mayaThread),
    )
    val dualBubble = dualNonFavModel.adaptiveNotificationSlot!!
    assertEquals(2, dualBubble.distinctAppCount)
    assertEquals(AdaptiveBubbleDisplay.DualApps(otherApp2, otherApp1), dualBubble.display)

    // Case 3: 3+ non-favorite apps -> OverflowApps with most recent app + "+2" additional count.
    val overflowNonFavModel = resolveFolderSubArcModel(
      folderUi = folderUi,
      folderNotifications = listOf(pinnedAppAlert, pinnedContactAlert, other1Alert, other2Alert, other3Alert),
      deviceContactsByKey = mapOf(pinnedContact.lookupKey to pinnedContact),
      pinnedContactThreadsByKey = mapOf(pinnedContact.lookupKey to mayaThread),
    )
    val overflowBubble = overflowNonFavModel.adaptiveNotificationSlot!!
    assertEquals(3, overflowBubble.distinctAppCount)
    assertEquals(
      AdaptiveBubbleDisplay.OverflowApps(mostRecentApp = otherApp2, additionalAppCount = 2),
      overflowBubble.display,
    )
    assertTrue(overflowBubble.notifications.none { it.packageName == pinnedApp.packageName })
    assertTrue(overflowBubble.notifications.none { it.sbnKey == "sbn_maya_1" })
  }

  @Test
  fun `radial fan 270 expanded notification box auto pre-selects latest for 1 app and Clear Notifications with grace for 2 plus apps`() {
    val appA = makeTestApp("com.example.alpha", "Alpha")
    val appB = makeTestApp("com.example.beta", "Beta")
    val appC = makeTestApp("com.example.gamma", "Gamma")

    val alphaOlder = makeRadialNotif(appA, "a_1", "Alpha", "First msg", 1_000L)
    val alphaMid = makeRadialNotif(appA, "a_2", "Alpha", "Second msg", 2_000L)
    val alphaNewest = makeRadialNotif(appA, "a_3", "Alpha", "Newest msg", 3_000L)
    val betaNewest = makeRadialNotif(appB, "b_2", "Beta", "Beta newest", 2_500L)
    val betaOlder = makeRadialNotif(appB, "b_1", "Beta", "Beta older", 1_500L)
    val gammaOnly = makeRadialNotif(appC, "c_1", "Gamma", "Gamma alert", 1_800L)

    // 1 app with 3 alerts -> shows all 3 latest-first & auto pre-selects latest notification (index 0).
    val singleAppBox = buildExpandedNotificationBoxModel(
      sourceSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
      headerTitle = "Work",
      notifications = listOf(alphaOlder, alphaNewest, alphaMid),
    )
    assertTrue(singleAppBox.isSingleAppMode)
    assertFalse(singleAppBox.requiresClearGrace)
    assertEquals(listOf("a_3", "a_2", "a_1"), singleAppBox.displayedNotifications.map { it.sbnKey })
    assertEquals(NotificationBoxSelection.NotificationRow(0), singleAppBox.defaultSelection)

    // 3 apps with 6 alerts -> shows ONLY latest per app (3 rows) & auto pre-selects Clear Notifications with grace.
    val multiAppBox = buildExpandedNotificationBoxModel(
      sourceSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
      headerTitle = "Work",
      notifications = listOf(alphaOlder, alphaNewest, betaOlder, betaNewest, gammaOnly),
    )
    assertFalse(multiAppBox.isSingleAppMode)
    assertTrue(multiAppBox.requiresClearGrace)
    assertEquals(listOf("a_3", "b_2", "c_1"), multiAppBox.displayedNotifications.map { it.sbnKey })
    assertEquals(5, multiAppBox.allAlertsToClear.size)
    assertEquals(NotificationBoxSelection.ClearAllButton, multiAppBox.defaultSelection)

    // Verify full one-thumb gesture flow onto Slot 5 (2+ apps), lock-in grace period, and vertical scrubbing.
    val screenW = 412f
    val screenH = 892f
    val folderUi = HomeFolderUi(
      folder = AppFolder(
        id = "work",
        name = "Work",
        appKeys = listOf(appA.componentKey, appB.componentKey, appC.componentKey),
      ),
      apps = listOf(appA, appB, appC),
      isExpanded = false,
    )
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = listOf(RADIAL_BUTTON_SETTINGS_ID, "folder_work"),
    )
    val workSlot = primaryLayout.slots.first { it.entryId == "folder_work" }
    val subModel = resolveFolderSubArcModel(
      folderUi = folderUi,
      folderNotifications = listOf(alphaOlder, alphaNewest, betaOlder, betaNewest, gammaOnly),
    )
    val subLayout = computeRadialSubArcLayout(
      primaryLayout = primaryLayout,
      folderSlot = workSlot,
      subArcModel = subModel,
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
    )
    val adaptiveBubbleLayout = subLayout.slots.first { it.slotId == RADIAL_ADAPTIVE_NOTIF_SLOT_ID }

    // Ensure expanded notification box stays onscreen and above the bubble.
    val boxBounds = computeExpandedNotificationBoxBounds(
      bubbleCenterPx = adaptiveBubbleLayout.centerPx,
      rowCount = multiAppBox.displayedNotifications.size,
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
    )
    assertTrue(boxBounds.left >= 12f && boxBounds.right <= screenW - 12f)
    assertTrue(boxBounds.top >= 12f && boxBounds.bottom <= screenH - 12f)

    val subLayoutsMap = mapOf("work" to subLayout)
    val subModelsMap = mapOf("work" to subModel)

    // Step 1: Hover primary folder "work" (Level 1)
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = workSlot.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_000L,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_work", gesture.activeSlotId)
    assertFalse(gesture.isNotificationBoxOpen)

    // Step 2: Slide upward >= 34dp to lock into Level 2 (pre-selecting Slot 5 adaptive bubble)
    val level2Point = workSlot.centerPx + Offset(0f, -35f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level2Point,
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_050L,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)
    assertFalse(gesture.isNotificationBoxOpen)

    // Step 3: Slide upward >= 32dp from Level 2 anchor to lock into Level 3 notification box at t=1100ms
    val level3Point = level2Point + Offset(0f, -33f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level3Point,
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_100L,
    )
    assertEquals(RadialFanTier.LEVEL_3_NOTIFICATION_BOX, gesture.tier)
    assertTrue(gesture.isNotificationBoxOpen)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)
    assertEquals(NotificationBoxSelection.ClearAllButton, gesture.notificationBoxSelection)
    assertTrue(gesture.isClearAutoPreSelected)

    // Grace period check: immediate accidental release at +80ms must NOT wipe alerts; after >=220ms MUST commit.
    assertFalse(canCommitClearNotifications(gesture, 1_100L + 80L))
    assertTrue(canCommitClearNotifications(gesture, 1_100L + RADIAL_CLEAR_LOCKIN_GRACE_MS))

    // Step 4: Scrub slightly upward from Level 3 anchor -> selects notification row 2, then row 0 (latest).
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level3Point + Offset(0f, -35f),
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_150L,
    )
    assertEquals(NotificationBoxSelection.NotificationRow(2), gesture.notificationBoxSelection)

    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level3Point + Offset(0f, -95f),
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_180L,
    )
    assertEquals(NotificationBoxSelection.NotificationRow(0), gesture.notificationBoxSelection)
  }

  @Test
  fun `radial fan tier 1 to tier 2 locks on 34dp upward slide and ignores horizontal folder browsing`() {
    val screenW = 412f
    val screenH = 892f
    val app1 = makeTestApp("com.example.one", "One")
    val app2 = makeTestApp("com.example.two", "Two")
    val app3 = makeTestApp("com.example.three", "Three")
    val app4 = makeTestApp("com.example.four", "Four")

    val folders = (1..5).map { idx ->
      HomeFolderUi(
        folder = AppFolder(
          id = "f$idx",
          name = "Folder $idx",
          appKeys = listOf(app1.componentKey, app2.componentKey, app3.componentKey, app4.componentKey),
          quickSlots = listOf(
            FolderQuickSlot.forApp(app1),
            FolderQuickSlot.forApp(app2),
            FolderQuickSlot.forApp(app3),
            FolderQuickSlot.forApp(app4),
          ),
        ),
        apps = listOf(app1, app2, app3, app4),
        isExpanded = false,
      )
    }
    val entries = listOf(RADIAL_BUTTON_SETTINGS_ID) + folders.map { "folder_${it.folder.id}" }
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val subModels = folders.associate { it.folder.id to resolveFolderSubArcModel(it, emptyList()) }
    val subLayouts = folders.associate { folderUi ->
      val slot = primaryLayout.slots.first { it.entryId == "folder_${folderUi.folder.id}" }
      folderUi.folder.id to computeRadialSubArcLayout(
        primaryLayout = primaryLayout,
        folderSlot = slot,
        subArcModel = subModels.getValue(folderUi.folder.id),
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
      )
    }

    val f2Slot = primaryLayout.slots.first { it.entryId == "folder_f2" }
    val f3Slot = primaryLayout.slots.first { it.entryId == "folder_f3" }

    // Enter folder_f2 in Level 1
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = f2Slot.centerPx,
      density = 1f,
      folderNotificationCounts = emptyMap(),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertNull(gesture.activeSubSlotId)

    // Diagonal / sideways browsing toward folder_f3 (even with >=34dp upward delta) must NOT trigger Level 2
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f2Slot.centerPx + Offset(48f, -35f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertNull(gesture.activeSubSlotId)

    // Sweep cleanly onto folder_f3, then move up only 20dp (<34dp) -> stays in Level 1
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f3Slot.centerPx,
      density = 1f,
      folderNotificationCounts = emptyMap(),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)

    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f3Slot.centerPx + Offset(0f, -20f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertNull(gesture.activeSubSlotId)

    // Slide upward >= 34dp -> locks cleanly into Level 2 on folder_f3 and pre-selects nearest/center bubble
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f3Slot.centerPx + Offset(0f, -34f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)
    assertTrue("Expected Level 2 bubble pre-selected on entry", gesture.activeSubSlotId != null)
  }

  @Test
  fun `radial fan tier 2 horizontal scrubbing stays locked to folder and 30dp downward slide returns to tier 1`() {
    val screenW = 412f
    val screenH = 892f
    val app1 = makeTestApp("com.example.a1", "App1")
    val app2 = makeTestApp("com.example.a2", "App2")
    val app3 = makeTestApp("com.example.a3", "App3")
    val app4 = makeTestApp("com.example.a4", "App4")
    val otherApp = makeTestApp("com.example.other", "Other")

    val folders = (1..5).map { idx ->
      HomeFolderUi(
        folder = AppFolder(
          id = "f$idx",
          name = "Folder $idx",
          appKeys = listOf(app1.componentKey, app2.componentKey, app3.componentKey, app4.componentKey, otherApp.componentKey),
          quickSlots = listOf(
            FolderQuickSlot.forApp(app1),
            FolderQuickSlot.forApp(app2),
            FolderQuickSlot.forApp(app3),
            FolderQuickSlot.forApp(app4),
          ),
        ),
        apps = listOf(app1, app2, app3, app4, otherApp),
        isExpanded = false,
      )
    }
    val entries = listOf(RADIAL_BUTTON_SETTINGS_ID) + folders.map { "folder_${it.folder.id}" }
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val f3Notif = makeRadialNotif(otherApp, "sbn_other", "Other", "Alert", 5_000L)
    val subModels = folders.associate { folderUi ->
      val notifs = if (folderUi.folder.id == "f3") listOf(f3Notif) else emptyList()
      folderUi.folder.id to resolveFolderSubArcModel(folderUi, notifs)
    }
    val subLayouts = folders.associate { folderUi ->
      val slot = primaryLayout.slots.first { it.entryId == "folder_${folderUi.folder.id}" }
      folderUi.folder.id to computeRadialSubArcLayout(
        primaryLayout = primaryLayout,
        folderSlot = slot,
        subArcModel = subModels.getValue(folderUi.folder.id),
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
      )
    }

    val f3Slot = primaryLayout.slots.first { it.entryId == "folder_f3" }
    val f3Ordered = subLayouts.getValue("f3").slots.sortedBy { it.centerPx.x }
    assertEquals(5, f3Ordered.size)

    // Enter Level 1 on f3 -> slide up 34dp into Level 2
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = f3Slot.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("f3" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    val level2Entry = f3Slot.centerPx + Offset(0f, -35f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level2Entry,
      density = 1f,
      folderNotificationCounts = mapOf("f3" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)

    // Scrub far left across neighboring Level 1 folder_f1/f2 space -> stays locked to folder_f3, hits leftmost bubble
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level2Entry + Offset(-140f, 0f),
      density = 1f,
      folderNotificationCounts = mapOf("f3" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)
    assertEquals(f3Ordered.first().slotId, gesture.activeSubSlotId)

    // Scrub far right across neighboring Level 1 folder_f4/f5 space -> stays locked to folder_f3, hits 5th bubble
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level2Entry + Offset(160f, 0f),
      density = 1f,
      folderNotificationCounts = mapOf("f3" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)

    // Slide downward by 30dp from Level 2 vertical baseline -> returns cleanly to Level 1
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = Offset(level2Entry.x + 160f, level2Entry.y + 30f),
      density = 1f,
      folderNotificationCounts = mapOf("f3" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_f3", gesture.activeSlotId)
    assertNull(gesture.activeSubSlotId)
    assertFalse(gesture.isNotificationBoxOpen)
  }

  @Test
  fun `radial fan tier 2 to tier 3 notification box locks on 32dp upward slide and 30dp downward slide returns to tier 2`() {
    val screenW = 412f
    val screenH = 892f
    val pinnedApp = makeTestApp("com.example.pinned", "Pinned")
    val appA = makeTestApp("com.example.alpha", "Alpha")
    val appB = makeTestApp("com.example.beta", "Beta")

    val folderUi = HomeFolderUi(
      folder = AppFolder(
        id = "comm",
        name = "Comm",
        appKeys = listOf(pinnedApp.componentKey, appA.componentKey, appB.componentKey),
        quickSlots = listOf(FolderQuickSlot.forApp(pinnedApp)),
      ),
      apps = listOf(pinnedApp, appA, appB),
      isExpanded = false,
    )
    val notifs = listOf(
      makeRadialNotif(appA, "a1", "Alpha", "Ping 1", 2_000L),
      makeRadialNotif(appB, "b1", "Beta", "Ping 2", 3_000L),
    )
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = listOf(RADIAL_BUTTON_SETTINGS_ID, "folder_comm"),
    )
    val commSlot = primaryLayout.slots.first { it.entryId == "folder_comm" }
    val subModel = resolveFolderSubArcModel(folderUi, notifs)
    val subLayout = computeRadialSubArcLayout(
      primaryLayout = primaryLayout,
      folderSlot = commSlot,
      subArcModel = subModel,
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
    )
    val subModels = mapOf("comm" to subModel)
    val subLayouts = mapOf("comm" to subLayout)

    // Level 1 -> Level 2
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = commSlot.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_000L,
    )
    val level2Point = commSlot.centerPx + Offset(0f, -35f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level2Point,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_050L,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)

    // Scrub horizontally right to highlight the 5th adaptive notification bubble
    val onNotifBubblePoint = level2Point + Offset(40f, 0f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = onNotifBubblePoint,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_080L,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)
    assertFalse(gesture.isNotificationBoxOpen)

    // Small upward move (20dp < 32dp) must stay in Level 2
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = onNotifBubblePoint + Offset(0f, -20f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_100L,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertFalse(gesture.isNotificationBoxOpen)

    // Slide upward >= 32dp -> locks into Level 3 notification box with ClearAllButton auto pre-selected (2+ apps)
    val level3Point = onNotifBubblePoint + Offset(0f, -32f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level3Point,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_150L,
    )
    assertEquals(RadialFanTier.LEVEL_3_NOTIFICATION_BOX, gesture.tier)
    assertTrue(gesture.isNotificationBoxOpen)
    assertEquals(NotificationBoxSelection.ClearAllButton, gesture.notificationBoxSelection)
    assertTrue(gesture.isClearAutoPreSelected)

    // Slide downward >= 30dp below Level 3 anchor -> closes box and drops cleanly back to Level 2
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = level3Point + Offset(0f, 30f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 2),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_200L,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
    assertFalse(gesture.isNotificationBoxOpen)
    assertNull(gesture.notificationBoxSelection)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)
  }

  @Test
  fun `radial fan tier 1 downward slide 36dp and dead zones enter cancelled state so release opens nothing`() {
    val screenW = 412f
    val screenH = 892f
    val folders = (1..5).map { idx ->
      HomeFolderUi(
        folder = AppFolder(id = "f$idx", name = "Folder $idx"),
        apps = emptyList(),
        isExpanded = false,
      )
    }
    val entries = listOf(RADIAL_BUTTON_SETTINGS_ID) + folders.map { "folder_${it.folder.id}" }
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val f2Slot = primaryLayout.slots.first { it.entryId == "folder_f2" }

    // 1) Hover folder_f2 in Level 1
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = f2Slot.centerPx,
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_f2", gesture.activeSlotId)

    // Small downward drift (22dp < 36dp) must NOT cancel yet
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f2Slot.centerPx + Offset(0f, 22f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
    assertEquals("folder_f2", gesture.activeSlotId)

    // Slide downward >= 36dp from folder lock anchor -> enters CANCELLED state with no active folder target
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = f2Slot.centerPx + Offset(0f, 36f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals(RadialFanTier.CANCELLED, gesture.tier)
    assertTrue(gesture.isCancelled)
    assertNull(gesture.activeSlotId)
    assertNull(gesture.activeSubSlotId)
    assertFalse(gesture.isNotificationBoxOpen)
    val resolvedSlot = primaryLayout.slots.firstOrNull { it.entryId == gesture.activeSlotId }
    assertNull(resolveRadialTarget(resolvedSlot, folders))

    // 2) Pulling back into center dome dead-zone from an active folder enters CANCELLED
    val onF3 = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = primaryLayout.slots.first { it.entryId == "folder_f3" }.centerPx,
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals("folder_f3", onF3.activeSlotId)
    val backInCenter = stepRadialFanGesture(
      current = onF3,
      layout = primaryLayout,
      pointerPx = primaryLayout.originPx + Offset(0f, -10f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals(RadialFanTier.CANCELLED, backInCenter.tier)
    assertNull(backInCenter.activeSlotId)

    // 3) Pulling into bottom 90° cone enters CANCELLED
    val inBottomCone = stepRadialFanGesture(
      current = onF3,
      layout = primaryLayout,
      pointerPx = primaryLayout.originPx + Offset(0f, 95f),
      density = 1f,
      folderNotificationCounts = emptyMap(),
    )
    assertEquals(RadialFanTier.CANCELLED, inBottomCone.tier)
    assertNull(inBottomCone.activeSlotId)
  }

  @Test
  fun `radial fan tier flattened level 2 sub arc maintains non overlapping clearance from all level 1 folders`() {
    val screenW = 412f
    val screenH = 892f
    val app1 = makeTestApp("com.example.p1", "P1")
    val app2 = makeTestApp("com.example.p2", "P2")
    val app3 = makeTestApp("com.example.p3", "P3")
    val app4 = makeTestApp("com.example.p4", "P4")
    val alertApp = makeTestApp("com.example.alert", "Alert")
    val alertNotif = makeRadialNotif(alertApp, "sbn_alert", "Alert", "Body", 9_000L)

    val folders = (1..6).map { idx ->
      HomeFolderUi(
        folder = AppFolder(
          id = "f$idx",
          name = "Folder $idx",
          appKeys = listOf(
            app1.componentKey,
            app2.componentKey,
            app3.componentKey,
            app4.componentKey,
            alertApp.componentKey,
          ),
          quickSlots = listOf(
            FolderQuickSlot.forApp(app1),
            FolderQuickSlot.forApp(app2),
            FolderQuickSlot.forApp(app3),
            FolderQuickSlot.forApp(app4),
          ),
        ),
        apps = listOf(app1, app2, app3, app4, alertApp),
        isExpanded = false,
      )
    }
    val entries = listOf(RADIAL_BUTTON_SETTINGS_ID) + folders.map { "folder_${it.folder.id}" }

    val origins = listOf(
      Offset(206f, 760f), // Standard lower center
      Offset(52f, 760f),  // Lower left edge
      Offset(360f, 760f), // Lower right edge
    )

    origins.forEach { origin ->
      val primaryLayout = computeRadialArcLayout(
        originPx = origin,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
        entryIds = entries,
      )

      folders.forEach { folderUi ->
        val folderSlot = primaryLayout.slots.first { it.entryId == "folder_${folderUi.folder.id}" }
        val subModel = resolveFolderSubArcModel(folderUi, listOf(alertNotif))
        val subLayout = computeRadialSubArcLayout(
          primaryLayout = primaryLayout,
          folderSlot = folderSlot,
          subArcModel = subModel,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
        )
        assertEquals(5, subLayout.slots.size)

        // 1) All Level 2 bubbles stay cleanly inside horizontal and top/bottom screen margins
        subLayout.slots.forEach { bubble ->
          assertTrue(
            "Bubble X out of margins (${bubble.centerPx.x}) for ${folderUi.folder.id} at $origin",
            bubble.centerPx.x in 28f..(screenW - 28f),
          )
          assertTrue(
            "Bubble Y out of margins (${bubble.centerPx.y}) for ${folderUi.folder.id} at $origin",
            bubble.centerPx.y in 32f..(screenH - 28f),
          )
        }

        // 2) Flattened curvature: max vertical drop across the entire 5-bubble bow is gentle (<= 16dp)
        val minY = subLayout.slots.minOf { it.centerPx.y }
        val maxY = subLayout.slots.maxOf { it.centerPx.y }
        assertTrue(
          "Expected flattened Level 2 bow (drop <= 16dp), got ${maxY - minY}dp for ${folderUi.folder.id} at $origin",
          (maxY - minY) <= 16f,
        )

        // 3) Zero overlap: every Level 2 bubble center maintains >= 56dp clearance from EVERY Level 1 icon
        subLayout.slots.forEach { bubble ->
          primaryLayout.slots.forEach { level1Slot ->
            val dist = hypot(bubble.centerPx.x - level1Slot.centerPx.x, bubble.centerPx.y - level1Slot.centerPx.y)
            assertTrue(
              "Level 2 bubble ${bubble.slotId} (${bubble.centerPx}) overlapped Level 1 ${level1Slot.entryId} (${level1Slot.centerPx}): dist=$dist < 56dp (origin=$origin, folder=${folderUi.folder.id})",
              dist >= 56f,
            )
          }
        }
      }
    }

    // 4) Top folder center bubble has >= 94dp vertical clearance above selected Level 1 folder (+32dp vs old 66dp)
    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val topFolder = folders[2]
    val topFolderSlot = centerLayout.slots.first { it.entryId == "folder_${topFolder.folder.id}" }
    val topSubLayout = computeRadialSubArcLayout(
      primaryLayout = centerLayout,
      folderSlot = topFolderSlot,
      subArcModel = resolveFolderSubArcModel(topFolder, listOf(alertNotif)),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
    )
    val centerBubble = topSubLayout.slots[2]
    val verticalLiftDp = topFolderSlot.centerPx.y - centerBubble.centerPx.y
    assertTrue("Expected >= 94dp vertical clearance above top folder, got $verticalLiftDp", verticalLiftDp >= 94f)
  }

  @Test
  fun `radial fan tier sensitivity clamps to 20 to 56dp, persists in DataStore, and round-trips through backup json`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    // Default value when unset is 34dp
    assertEquals(
      RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
      repo.preferencesFlow.first().radialTierSlideDistanceDp,
      0.01f,
    )

    // Lower clamp (< 20dp -> 20dp)
    repo.setRadialTierSlideDistanceDp(8f)
    assertEquals(
      RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
      repo.preferencesFlow.first().radialTierSlideDistanceDp,
      0.01f,
    )

    // Upper clamp (> 56dp -> 56dp)
    repo.setRadialTierSlideDistanceDp(92f)
    assertEquals(
      RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
      repo.preferencesFlow.first().radialTierSlideDistanceDp,
      0.01f,
    )

    // Valid custom value persists and round-trips through backup JSON
    repo.setRadialTierSlideDistanceDp(46f)
    assertEquals(46f, repo.preferencesFlow.first().radialTierSlideDistanceDp, 0.01f)

    val backupJson = repo.exportBackupJson()
    assertTrue(backupJson.contains("radialTierSlideDistanceDp"))

    repo.setRadialTierSlideDistanceDp(24f)
    assertEquals(24f, repo.preferencesFlow.first().radialTierSlideDistanceDp, 0.01f)

    assertTrue(repo.importBackupJson(backupJson))
    assertEquals(46f, repo.preferencesFlow.first().radialTierSlideDistanceDp, 0.01f)

    // Older backup JSON without radialTierSlideDistanceDp falls back cleanly to 34dp
    val legacyJson = """{"schemaVersion": 17, "favoriteAppKeys": []}"""
    assertTrue(repo.importBackupJson(legacyJson))
    assertEquals(
      RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
      repo.preferencesFlow.first().radialTierSlideDistanceDp,
      0.01f,
    )
  }

  @Test
  fun `radial fan tier sensitivity updates level 1 to level 2 and cancel thresholds in gesture state machine`() {
    val screenW = 412f
    val screenH = 892f
    val app1 = makeTestApp("com.example.mail", "Mail")
    val app2 = makeTestApp("com.example.chat", "Chat")
    val alertApp = makeTestApp("com.example.alert", "Alert")
    val alertNotif = makeRadialNotif(alertApp, "sbn_sens_1", "Alert", "Ping", 10_000L)

    val folderUi = HomeFolderUi(
      folder = AppFolder(
        id = "comm",
        name = "Comm",
        appKeys = listOf(app1.componentKey, app2.componentKey, alertApp.componentKey),
        quickSlots = listOf(
          FolderQuickSlot.forApp(app1),
          FolderQuickSlot.forApp(app2),
        ),
      ),
      apps = listOf(app1, app2, alertApp),
      isExpanded = false,
    )
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = listOf(RADIAL_BUTTON_SETTINGS_ID, "folder_comm"),
    )
    val commSlot = primaryLayout.slots.first { it.entryId == "folder_comm" }
    val subModel = resolveFolderSubArcModel(folderUi, listOf(alertNotif))
    val subLayout = computeRadialSubArcLayout(
      primaryLayout = primaryLayout,
      folderSlot = commSlot,
      subArcModel = subModel,
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
    )
    val subModels = mapOf("comm" to subModel)
    val subLayouts = mapOf("comm" to subLayout)

    // Verify derived dp thresholds scale proportionally for 24dp vs 48dp
    val shortThresholds = resolveRadialTierThresholdsDp(24f)
    assertEquals(24f, shortThresholds.enterLevel2UpDp, 0.01f)
    assertEquals(23f, shortThresholds.enterLevel3UpDp, 0.01f)
    assertEquals(21f, shortThresholds.stepBackDownDp, 0.01f)
    assertEquals(25f, shortThresholds.cancelDownDp, 0.01f)

    val longThresholds = resolveRadialTierThresholdsDp(48f)
    assertEquals(48f, longThresholds.enterLevel2UpDp, 0.01f)
    assertEquals(45f, longThresholds.enterLevel3UpDp, 0.01f)
    assertEquals(42f, longThresholds.stepBackDownDp, 0.01f)
    assertEquals(51f, longThresholds.cancelDownDp, 0.01f)

    // 1) Shorter sensitivity (24dp): a 24dp lift enters Level 2 immediately
    val initial24 = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = commSlot.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_000L,
      radialTierSlideDistanceDp = 24f,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, initial24.tier)

    val lift24Short = stepRadialFanGesture(
      current = initial24,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, -24f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_050L,
      radialTierSlideDistanceDp = 24f,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, lift24Short.tier)

    // Shorter sensitivity (24dp): a 26dp downward slide cancels (>= 25dp threshold)
    val cancel26Short = stepRadialFanGesture(
      current = initial24,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, 26f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 1_050L,
      radialTierSlideDistanceDp = 24f,
    )
    assertEquals(RadialFanTier.CANCELLED, cancel26Short.tier)

    // 2) Longer sensitivity (48dp): a 36dp lift stays in Level 1, while 48dp enters Level 2
    val initial48 = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = primaryLayout,
      pointerPx = commSlot.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 2_000L,
      radialTierSlideDistanceDp = 48f,
    )
    val lift36Long = stepRadialFanGesture(
      current = initial48,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, -36f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 2_050L,
      radialTierSlideDistanceDp = 48f,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, lift36Long.tier)

    val lift48Long = stepRadialFanGesture(
      current = lift36Long,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, -48f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 2_100L,
      radialTierSlideDistanceDp = 48f,
    )
    assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, lift48Long.tier)

    // Longer sensitivity (48dp): a 40dp downward slide does NOT cancel yet (< 51dp), while 52dp cancels
    val down40Long = stepRadialFanGesture(
      current = initial48,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, 40f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 2_050L,
      radialTierSlideDistanceDp = 48f,
    )
    assertEquals(RadialFanTier.LEVEL_1_FOLDERS, down40Long.tier)

    val down52Long = stepRadialFanGesture(
      current = down40Long,
      layout = primaryLayout,
      pointerPx = commSlot.centerPx + Offset(0f, 52f),
      density = 1f,
      folderNotificationCounts = mapOf("comm" to 1),
      subArcLayouts = subLayouts,
      subArcModels = subModels,
      nowMs = 2_100L,
      radialTierSlideDistanceDp = 48f,
    )
    assertEquals(RadialFanTier.CANCELLED, down52Long.tier)
  }

  private fun build270ArcFixture(): Triple<
    com.example.ui.components.RadialArcLayout,
    Map<String, com.example.ui.components.RadialSubArcLayout>,
    Map<String, com.example.ui.components.FolderSubArcModel>,
    > {
    val screenW = 412f
    val screenH = 892f
    val app1 = makeTestApp("com.example.eq1", "Eq1")
    val app2 = makeTestApp("com.example.eq2", "Eq2")
    val app3 = makeTestApp("com.example.eq3", "Eq3")
    val app4 = makeTestApp("com.example.eq4", "Eq4")
    val alertApp = makeTestApp("com.example.eqalert", "EqAlert")
    val alertNotif = makeRadialNotif(alertApp, "sbn_eq_1", "EqAlert", "Ping", 10_000L)

    val folders = (1..8).map { idx ->
      HomeFolderUi(
        folder = AppFolder(
          id = "f$idx",
          name = "Folder $idx",
          appKeys = listOf(
            app1.componentKey,
            app2.componentKey,
            app3.componentKey,
            app4.componentKey,
            alertApp.componentKey,
          ),
          quickSlots = listOf(
            FolderQuickSlot.forApp(app1),
            FolderQuickSlot.forApp(app2),
            FolderQuickSlot.forApp(app3),
            FolderQuickSlot.forApp(app4),
          ),
        ),
        apps = listOf(app1, app2, app3, app4, alertApp),
        isExpanded = false,
      )
    }
    val entries = listOf(RADIAL_BUTTON_SETTINGS_ID) + folders.map { "folder_${it.folder.id}" }
    val primaryLayout = computeRadialArcLayout(
      originPx = Offset(206f, 520f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val subModels = folders.associate { folderUi ->
      folderUi.folder.id to resolveFolderSubArcModel(folderUi, listOf(alertNotif))
    }
    val subLayouts = folders.associate { folderUi ->
      val slot = primaryLayout.slots.first { it.entryId == "folder_${folderUi.folder.id}" }
      folderUi.folder.id to computeRadialSubArcLayout(
        primaryLayout = primaryLayout,
        folderSlot = slot,
        subArcModel = subModels.getValue(folderUi.folder.id),
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
      )
    }
    return Triple(primaryLayout, subLayouts, subModels)
  }

  @Test
  fun `radial fan equal effort far-left north and far-right enter level 2 with exact slide distance after dwell without switching upward`() {
    val (primaryLayout, subLayouts, subModels) = build270ArcFixture()
    val slideDistanceDp = 34f
    val thresholds = resolveRadialTierThresholdsDp(slideDistanceDp)
    val notifCounts = (1..8).associate { "f$it" to 1 }

    // Test far-left (folder_f1), center-north (folder_f4), and far-right (folder_f8)
    listOf("folder_f1", "folder_f4", "folder_f8").forEach { entryId ->
      val slot = primaryLayout.slots.first { it.entryId == entryId }
      val vec = slot.centerPx - primaryLayout.originPx
      val dist = hypot(vec.x, vec.y)
      val unitDir = Offset(vec.x / dist, vec.y / dist)

      // Place thumb at r = 90dp along the folder ray so lifting straight up 34dp on far-left/far-right
      // crosses squarely into the adjacent upper folder's angular sector unless slot-locked.
      val thumbStart = primaryLayout.originPx + Offset(unitDir.x * 90f, unitDir.y * 90f)
      assertEquals(entryId, hitTestRadialSlot(primaryLayout, thumbStart)?.entryId)
      if (entryId == "folder_f1" || entryId == "folder_f8") {
        val rawHitAtLift = hitTestRadialSlot(primaryLayout, thumbStart + Offset(0f, -slideDistanceDp))
        assertTrue(
          "Expected raw hit-test 34dp above $entryId to cross into adjacent upper folder, got ${rawHitAtLift?.entryId}",
          rawHitAtLift != null && rawHitAtLift.entryId != entryId,
        )
      }

      // 1) Land on folder at t = 1000ms
      var gesture = stepRadialFanGesture(
        current = RadialFanGestureState(),
        layout = primaryLayout,
        pointerPx = thumbStart,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_000L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)
      assertEquals(thumbStart, gesture.tierAnchorPx)
      assertEquals(1_000L, gesture.slotEnteredAtMs)

      // 2) Brief dwell >= 110ms with low tangential jitter
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = thumbStart + Offset(1f, -1f),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_120L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)

      // 3) Begin straight-up lift (>= 8dp) -> locks activeSlotId against angular folder-switching
      for (dy in listOf(10f, 20f, slideDistanceDp - 1f)) {
        gesture = stepRadialFanGesture(
          current = gesture,
          layout = primaryLayout,
          pointerPx = thumbStart + Offset(0f, -dy),
          density = 1f,
          folderNotificationCounts = notifCounts,
          subArcLayouts = subLayouts,
          subArcModels = subModels,
          nowMs = 1_140L + dy.toLong(),
          radialTierSlideDistanceDp = slideDistanceDp,
        )
        assertEquals("Should remain in Level 1 at ${dy}dp on $entryId", RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
        assertEquals("Must not switch away from $entryId during settled upward lift at ${dy}dp", entryId, gesture.activeSlotId)
        assertTrue("Expected upward lift slot lock active on $entryId", gesture.isLevel1UpwardLiftLocked)
      }

      // 4) Reaching exact radialTierSlideDistanceDp (34dp) locks into Level 2 on the exact same folder
      val level2EntryPx = thumbStart + Offset(0f, -slideDistanceDp)
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = level2EntryPx,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_190L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals("Expected Level 2 at exact ${slideDistanceDp}dp lift on $entryId", RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)
      assertEquals(level2EntryPx, gesture.tierAnchorPx)

      // 5) Scrub to 5th adaptive notification bubble, then lift exact enterLevel3UpDp (32dp) -> Level 3
      val scrubbedToAlert = level2EntryPx + Offset(160f, 0f)
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = scrubbedToAlert,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_220L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
      assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)

      val level3Short = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = scrubbedToAlert + Offset(0f, -(thresholds.enterLevel3UpDp - 1f)),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_240L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_2_SUB_ARC, level3Short.tier)

      val level3Entered = stepRadialFanGesture(
        current = level3Short,
        layout = primaryLayout,
        pointerPx = scrubbedToAlert + Offset(0f, -thresholds.enterLevel3UpDp),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_260L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals("Expected Level 3 at exact ${thresholds.enterLevel3UpDp}dp on $entryId", RadialFanTier.LEVEL_3_NOTIFICATION_BOX, level3Entered.tier)

      // 6) Step down exact stepBackDownDp (30dp) from Level 2 returns cleanly to Level 1
      val steppedDownToL1 = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = scrubbedToAlert + Offset(0f, thresholds.stepBackDownDp),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 1_280L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals("Expected Level 1 step-down at exact ${thresholds.stepBackDownDp}dp on $entryId", RadialFanTier.LEVEL_1_FOLDERS, steppedDownToL1.tier)
      assertEquals(entryId, steppedDownToL1.activeSlotId)
    }
  }

  @Test
  fun `radial fan equal effort far-left and far-right folders enter level 2 via equal-distance outward radial push`() {
    val (primaryLayout, subLayouts, subModels) = build270ArcFixture()
    val slideDistanceDp = 34f
    val thresholds = resolveRadialTierThresholdsDp(slideDistanceDp)
    val notifCounts = (1..8).associate { "f$it" to 1 }

    listOf("folder_f1", "folder_f8").forEach { entryId ->
      val slot = primaryLayout.slots.first { it.entryId == entryId }
      val vec = slot.centerPx - primaryLayout.originPx
      val dist = hypot(vec.x, vec.y)
      val unitDir = Offset(vec.x / dist, vec.y / dist)

      // Start at an arbitrary radius along the slot ray (not at slot.centerPx) to verify relative tierAnchorPx
      val thumbStart = primaryLayout.originPx + Offset(unitDir.x * 110f, unitDir.y * 110f)
      var gesture = stepRadialFanGesture(
        current = RadialFanGestureState(),
        layout = primaryLayout,
        pointerPx = thumbStart,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 2_000L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)

      // Push outward radially in two quick steps without dwelling (< 110ms): 18dp then 33dp -> still Level 1
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = thumbStart + Offset(unitDir.x * 18f, unitDir.y * 18f),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 2_020L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)

      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = thumbStart + Offset(unitDir.x * (slideDistanceDp - 1f), unitDir.y * (slideDistanceDp - 1f)),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 2_035L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(RadialFanTier.LEVEL_1_FOLDERS, gesture.tier)

      // Reach exact radialTierSlideDistanceDp (34dp) outward push -> immediately locks into Level 2
      val pushTarget = thumbStart + Offset(unitDir.x * slideDistanceDp, unitDir.y * slideDistanceDp)
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = pushTarget,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 2_050L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals("Expected Level 2 via outward radial push on $entryId", RadialFanTier.LEVEL_2_SUB_ARC, gesture.tier)
      assertEquals(entryId, gesture.activeSlotId)
      assertEquals(pushTarget, gesture.tierAnchorPx)

      // Verify cancel still works cleanly from tierAnchorPx on far-left / far-right folders
      val freshStart = stepRadialFanGesture(
        current = RadialFanGestureState(),
        layout = primaryLayout,
        pointerPx = thumbStart,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 3_000L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      val cancelled = stepRadialFanGesture(
        current = freshStart,
        layout = primaryLayout,
        pointerPx = thumbStart + Offset(0f, thresholds.cancelDownDp),
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 3_040L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals("Expected clean downward cancel on $entryId", RadialFanTier.CANCELLED, cancelled.tier)
      assertNull(cancelled.activeSlotId)
    }
  }

  @Test
  fun `radial fan equal effort continuous fast browsing from far-left to upper-left without dwelling switches folders without triggering level 2`() {
    val (primaryLayout, subLayouts, subModels) = build270ArcFixture()
    val slideDistanceDp = 34f
    val notifCounts = (1..8).associate { "f$it" to 1 }

    val farLeftSlot = primaryLayout.slots.first { it.entryId == "folder_f1" }
    val upperLeftSlot = primaryLayout.slots.first { it.entryId == "folder_f2" }

    // Sweep continuously from far-left (f1) to upper-left (f2) over 60ms (< 110ms dwell)
    val steps = 6
    var gesture = RadialFanGestureState()
    for (i in 0..steps) {
      val t = i.toFloat() / steps.toFloat()
      val px = Offset(
        x = farLeftSlot.centerPx.x + (upperLeftSlot.centerPx.x - farLeftSlot.centerPx.x) * t,
        y = farLeftSlot.centerPx.y + (upperLeftSlot.centerPx.y - farLeftSlot.centerPx.y) * t,
      )
      gesture = stepRadialFanGesture(
        current = gesture,
        layout = primaryLayout,
        pointerPx = px,
        density = 1f,
        folderNotificationCounts = notifCounts,
        subArcLayouts = subLayouts,
        subArcModels = subModels,
        nowMs = 4_000L + i * 10L,
        radialTierSlideDistanceDp = slideDistanceDp,
      )
      assertEquals(
        "Fast browsing step $i must remain in Level 1 without triggering Level 2",
        RadialFanTier.LEVEL_1_FOLDERS,
        gesture.tier,
      )
      assertNull(gesture.activeSubSlotId)
    }

    assertEquals("folder_f2", gesture.activeSlotId)
    assertTrue("Expected slotEnteredAtMs reset when switching to folder_f2", gesture.slotEnteredAtMs > 4_000L)
  }
}


