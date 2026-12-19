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
import com.example.ui.components.stepRadialFanGesture
import com.example.ui.filterRadialFanNotifications
import com.example.ui.screens.HomeNotificationLayoutCandidate
import com.example.ui.screens.computeNotificationPreviewPushOffsets
import com.example.ui.screens.resolveNotificationPreviewSide
import com.example.ui.theme.AdaptiveContrastState
import kotlin.math.abs
import kotlin.math.atan2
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

    // Step 1: Hover primary folder "work"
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
    assertEquals("folder_work", gesture.activeSlotId)
    assertFalse(gesture.isNotificationBoxOpen)

    // Step 2: Drag onto Slot 5 (adaptive bubble with 3 apps) at t=1100ms
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = adaptiveBubbleLayout.centerPx,
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_100L,
    )
    assertTrue(gesture.isNotificationBoxOpen)
    assertEquals(RADIAL_ADAPTIVE_NOTIF_SLOT_ID, gesture.activeSubSlotId)
    assertEquals(NotificationBoxSelection.ClearAllButton, gesture.notificationBoxSelection)
    assertTrue(gesture.isClearAutoPreSelected)

    // Grace period check: immediate accidental release at +80ms must NOT wipe alerts; after >=220ms MUST commit.
    assertFalse(canCommitClearNotifications(gesture, 1_100L + 80L))
    assertTrue(canCommitClearNotifications(gesture, 1_100L + RADIAL_CLEAR_LOCKIN_GRACE_MS))

    // Step 3: Scrub slightly upward from bubble anchor -> selects notification row 2, then row 1, then row 0 (latest).
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = primaryLayout,
      pointerPx = adaptiveBubbleLayout.centerPx + Offset(0f, -35f),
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
      pointerPx = adaptiveBubbleLayout.centerPx + Offset(0f, -95f),
      density = 1f,
      folderNotificationCounts = mapOf("work" to 5),
      subArcLayouts = subLayoutsMap,
      subArcModels = subModelsMap,
      nowMs = 1_180L,
    )
    assertEquals(NotificationBoxSelection.NotificationRow(0), gesture.notificationBoxSelection)
  }
}

