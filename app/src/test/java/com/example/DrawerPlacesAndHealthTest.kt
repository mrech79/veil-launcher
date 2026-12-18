package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.data.PlacesAutocompleteRepository
import com.example.model.AppItem
import com.example.model.DeviceContact
import com.example.model.HealthConnectAvailability
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthEdgeSide
import com.example.model.HealthMetricType
import com.example.model.HealthMetricsSnapshot
import com.example.service.VeilAccessibilityService
import com.example.ui.components.buildHealthPillDisplayMetrics
import com.example.ui.screens.DrawerInstantResult
import com.example.ui.screens.buildPlaceNavigationIntents
import com.example.ui.screens.evaluateDrawerQuery
import com.example.ui.screens.matchDrawerContacts
import com.example.ui.screens.normalizeDrawerDecimalPeriodInput
import com.example.ui.screens.shouldShowWorkProfileToggle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DrawerPlacesAndHealthTest {

  @Test
  fun `veil accessibility service enabled check matches enabled accessibility service setting`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val component = VeilAccessibilityService.componentName(context)

    Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
    Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
    assertFalse(VeilAccessibilityService.isEnabled(context))

    Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      "com.other.pkg/.OtherService:${component.flattenToShortString()}",
    )
    assertTrue(VeilAccessibilityService.isEnabled(context))

    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      component.flattenToString(),
    )
    assertTrue(VeilAccessibilityService.isEnabled(context))
  }

  @Test
  fun `work profile header toggle displays only when work profile exists and folder is Work or contains work apps`() {
    val myHandle = Process.myUserHandle()
    val personalApp = AppItem(
      componentKey = "com.example.personal/.Main|0",
      packageName = "com.example.personal",
      className = "com.example.personal.Main",
      label = "Notes",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val workApp = AppItem(
      componentKey = "com.example.work/.Main|10",
      packageName = "com.example.work",
      className = "com.example.work.Main",
      label = "Slack",
      userHandle = myHandle,
      userSerialNumber = 10L,
      isWorkProfile = true,
      iconBitmap = null,
    )

    assertFalse(shouldShowWorkProfileToggle("Work", listOf(workApp), hasManagedWorkProfile = false))
    assertTrue(shouldShowWorkProfileToggle("Work", listOf(personalApp), hasManagedWorkProfile = true))
    assertTrue(shouldShowWorkProfileToggle("work", emptyList(), hasManagedWorkProfile = true))
    assertTrue(shouldShowWorkProfileToggle("Office", listOf(personalApp, workApp), hasManagedWorkProfile = true))
    assertFalse(shouldShowWorkProfileToggle("Games", listOf(personalApp), hasManagedWorkProfile = true))
  }

  @Test
  fun `drawer search evaluator computes live math and unit conversions while ignoring plain app queries`() {
    val mul = evaluateDrawerQuery("48 * 1.07") as? DrawerInstantResult.MathResult
    assertNotNull(mul)
    assertEquals("51.36", mul?.formattedAnswer)
    assertEquals("51.36", mul?.copyText)

    val parens = evaluateDrawerQuery("(120 + 35) / 2") as? DrawerInstantResult.MathResult
    assertNotNull(parens)
    assertEquals("77.5", parens?.formattedAnswer)

    val percentOf = evaluateDrawerQuery("15% of 84") as? DrawerInstantResult.MathResult
    assertNotNull(percentOf)
    assertEquals("12.6", percentOf?.formattedAnswer)

    val temp = evaluateDrawerQuery("180C to F") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(temp)
    assertEquals("356 °F", temp?.formattedAnswer)
    assertEquals("356 °F", temp?.copyText)

    val milesToKm = evaluateDrawerQuery("5 miles to km") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(milesToKm)
    assertEquals("8.0467 km", milesToKm?.formattedAnswer)

    val ozToLbs = evaluateDrawerQuery("72 oz to lbs") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(ozToLbs)
    assertEquals("4.5 lbs", ozToLbs?.formattedAnswer)

    assertNull(evaluateDrawerQuery("2048"))
    assertNull(evaluateDrawerQuery("1Password"))
    assertNull(evaluateDrawerQuery("Settings"))
    assertNull(evaluateDrawerQuery("48 *"))
    assertNull(evaluateDrawerQuery(""))
  }

  @Test
  fun `drawer contact matcher ranks exact and prefix name matches and skips contacts without numbers`() {
    val contacts = listOf(
      DeviceContact(
        contactId = 1L,
        lookupKey = "k1",
        displayName = "Alex Mercer",
        phoneNumbers = listOf("555-0101"),
        normalizedNumbers = setOf("5550101"),
      ),
      DeviceContact(
        contactId = 2L,
        lookupKey = "k2",
        displayName = "Sam Carter",
        phoneNumbers = listOf("555-0199"),
        normalizedNumbers = setOf("5550199"),
        isStarred = true,
      ),
      DeviceContact(
        contactId = 3L,
        lookupKey = "k3",
        displayName = "Sam",
        phoneNumbers = listOf("555-0142"),
        normalizedNumbers = setOf("5550142"),
      ),
      DeviceContact(
        contactId = 4L,
        lookupKey = "k4",
        displayName = "Sam Without Phone",
        phoneNumbers = emptyList(),
      ),
      DeviceContact(
        contactId = 5L,
        lookupKey = "k5",
        displayName = "Jordan Samuels",
        phoneNumbers = listOf("555-0177"),
        normalizedNumbers = setOf("5550177"),
      ),
    )

    assertTrue(matchDrawerContacts("s", contacts).isEmpty())

    val samMatches = matchDrawerContacts("sam", contacts)
    assertEquals(listOf(3L, 2L, 5L), samMatches.map { it.contactId })

    val digitMatches = matchDrawerContacts("0199", contacts)
    assertEquals(listOf(2L), digitMatches.map { it.contactId })
  }

  @Test
  fun `health edge pill preferences persist edge side offset metrics goals and backup round trip`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setHealthEdgePillEnabled(false)
    repo.setHealthEdgePillPosition(HealthEdgeSide.LEFT, 0.64f)
    repo.setHealthEdgePillMetrics(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
    )
    repo.setHealthStepGoal(12_500)
    repo.setHealthCalorieGoal(750)

    val loaded = repo.preferencesFlow.first()
    assertFalse(loaded.healthEdgePillEnabled)
    assertEquals(HealthEdgeSide.LEFT, loaded.healthEdgePillSide)
    assertEquals(0.64f, loaded.healthEdgePillOffsetYFraction, 0.001f)
    assertEquals(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      loaded.healthEdgePillMetrics,
    )
    assertEquals(12_500, loaded.healthStepGoal)
    assertEquals(750, loaded.healthCalorieGoal)

    val backupJson = repo.exportBackupJson()
    repo.setHealthEdgePillEnabled(true)
    repo.setHealthEdgePillPosition(HealthEdgeSide.RIGHT, 0.22f)
    repo.setHealthEdgePillMetrics(HealthEdgePillDefaults.DEFAULT_METRICS)
    repo.setHealthStepGoal(10_000)
    repo.setHealthCalorieGoal(500)

    repo.importBackupJson(backupJson)
    val restored = repo.preferencesFlow.first()
    assertFalse(restored.healthEdgePillEnabled)
    assertEquals(HealthEdgeSide.LEFT, restored.healthEdgePillSide)
    assertEquals(0.64f, restored.healthEdgePillOffsetYFraction, 0.001f)
    assertEquals(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      restored.healthEdgePillMetrics,
    )
    assertEquals(12_500, restored.healthStepGoal)
    assertEquals(750, restored.healthCalorieGoal)
  }

  @Test
  fun `health pill metric builder formats steps heart rate sleep calories distance and empty fallbacks`() {
    val snapshot = HealthMetricsSnapshot(
      availability = HealthConnectAvailability.AVAILABLE,
      hasAnyReadPermission = true,
      stepsToday = 7_500L,
      latestHeartRateBpm = 68L,
      sleepDurationMinutes = 455L,
      activeCaloriesKcal = 600.0,
      distanceKm = 5.0,
    )

    val metricDisplay = buildHealthPillDisplayMetrics(
      selectedMetricKeys = listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.HEART_RATE.key,
        HealthMetricType.SLEEP.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      snapshot = snapshot,
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = false,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )

    assertEquals(5, metricDisplay.size)
    assertEquals(HealthMetricType.STEPS, metricDisplay[0].type)
    assertEquals(0.75f, metricDisplay[0].progressFraction, 0.001f)
    assertEquals("steps", metricDisplay[0].secondaryText)

    assertEquals(HealthMetricType.HEART_RATE, metricDisplay[1].type)
    assertEquals("68", metricDisplay[1].primaryText)
    assertEquals("bpm", metricDisplay[1].secondaryText)

    assertEquals(HealthMetricType.SLEEP, metricDisplay[2].type)
    assertEquals("7h", metricDisplay[2].primaryText)
    assertEquals("35m", metricDisplay[2].secondaryText)

    assertEquals(HealthMetricType.ACTIVE_CALORIES, metricDisplay[3].type)
    assertEquals("600", metricDisplay[3].primaryText)
    assertEquals(1.0f, metricDisplay[3].progressFraction, 0.001f)

    assertEquals(HealthMetricType.DISTANCE, metricDisplay[4].type)
    assertEquals("5.0", metricDisplay[4].primaryText)
    assertEquals("km", metricDisplay[4].secondaryText)

    val imperialAndEmpty = buildHealthPillDisplayMetrics(
      selectedMetricKeys = emptyList(),
      snapshot = HealthMetricsSnapshot(distanceKm = 10.0),
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = true,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )
    assertEquals(3, imperialAndEmpty.size)
    assertEquals("--", imperialAndEmpty[0].primaryText)
    assertEquals(0f, imperialAndEmpty[0].progressFraction, 0.001f)
    assertEquals("--", imperialAndEmpty[1].primaryText)
    assertEquals("--", imperialAndEmpty[2].primaryText)
    assertEquals("sleep", imperialAndEmpty[2].secondaryText)

    val imperialDist = buildHealthPillDisplayMetrics(
      selectedMetricKeys = listOf(HealthMetricType.DISTANCE.key),
      snapshot = HealthMetricsSnapshot(distanceKm = 10.0),
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = true,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )
    assertEquals("6.2", imperialDist.first().primaryText)
    assertEquals("mi", imperialDist.first().secondaryText)
  }

  @Test
  fun `google places api key saves trims clears and stays excluded from backup export`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setGooglePlacesApiKey("  AIzaSyTestPlacesKey123  ")
    val saved = repo.preferencesFlow.first()
    assertEquals("AIzaSyTestPlacesKey123", saved.googlePlacesApiKey)

    val backupJson = repo.exportBackupJson()
    assertFalse(backupJson.contains("AIzaSyTestPlacesKey123"))

    repo.setGooglePlacesApiKey("   ")
    val cleared = repo.preferencesFlow.first()
    assertEquals("", cleared.googlePlacesApiKey)
  }

  @Test
  fun `places autocomplete gating skips blank keys short queries and math or unit expressions`() {
    val validKey = "AIzaSyTestPlacesKey123"
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", ""))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", "   "))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("co", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("  ca  ", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("48 * 1.07", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("(120 + 35) / 2", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("180C to F", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("48 *", validKey))

    assertTrue(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", validKey))
    assertTrue(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("1600 Amphitheatre", validKey))
  }

  @Test
  fun `places autocomplete sends required headers and parses up to five structured predictions`() = runBlocking {
    var capturedUrl = ""
    var capturedMethod = ""
    var capturedApiKey = ""
    var capturedFieldMask = ""
    var capturedContentType = ""
    var capturedBody = ""

    val sampleResponseJson = """
      {
        "suggestions": [
          {
            "placePrediction": {
              "placeId": "pid-1",
              "text": { "text": "Blue Bottle Coffee, Ferry Building, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Blue Bottle Coffee" },
                "secondaryText": { "text": "Ferry Building, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-2",
              "text": { "text": "Sightglass Coffee, 7th Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Sightglass Coffee" },
                "secondaryText": { "text": "7th Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-3",
              "text": { "text": "Philz Coffee, Berry Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Philz Coffee" },
                "secondaryText": { "text": "Berry Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-4",
              "text": { "text": "Ritual Coffee Roasters, Valencia Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Ritual Coffee Roasters" },
                "secondaryText": { "text": "Valencia Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-5",
              "text": { "text": "Four Barrel Coffee, Valencia Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Four Barrel Coffee" },
                "secondaryText": { "text": "Valencia Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-6",
              "text": { "text": "Extra Sixth Place, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Extra Sixth Place" },
                "secondaryText": { "text": "San Francisco, CA" }
              }
            }
          }
        ]
      }
    """.trimIndent()

    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        capturedUrl = req.url.toString()
        capturedMethod = req.method
        capturedApiKey = req.header("X-Goog-Api-Key").orEmpty()
        capturedFieldMask = req.header("X-Goog-FieldMask").orEmpty()
        capturedContentType = req.header("Content-Type").orEmpty()
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        capturedBody = buffer.readUtf8()
        Response.Builder()
          .request(req)
          .protocol(Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .body(sampleResponseJson.toResponseBody("application/json".toMediaType()))
          .build()
      }
      .build()

    val repo = PlacesAutocompleteRepository(
      context = null,
      endpointUrl = PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL,
      httpClient = mockClient,
    )
    val predictions = repo.fetchAutocomplete(query = "coffee", apiKey = "AIzaSyLiveKey999")

    assertEquals(PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL, capturedUrl)
    assertEquals("POST", capturedMethod)
    assertEquals("AIzaSyLiveKey999", capturedApiKey)
    assertEquals(PlacesAutocompleteRepository.FIELD_MASK, capturedFieldMask)
    assertTrue(capturedContentType.startsWith("application/json"))

    val bodyJson = JSONObject(capturedBody)
    assertEquals("coffee", bodyJson.getString("input"))
    assertFalse(bodyJson.getBoolean("includeQueryPredictions"))

    assertEquals(5, predictions.size)
    assertEquals("pid-1", predictions[0].placeId)
    assertEquals("Blue Bottle Coffee", predictions[0].mainText)
    assertEquals("Ferry Building, San Francisco, CA", predictions[0].secondaryText)
    assertEquals("Blue Bottle Coffee, Ferry Building, San Francisco, CA", predictions[0].fullText)
    assertEquals("pid-5", predictions[4].placeId)

    val biasedBody = JSONObject(
      PlacesAutocompleteRepository.buildRequestBodyJson(
        query = "coffee",
        latitude = 37.7749,
        longitude = -122.4194,
      ),
    )
    val circle = biasedBody.getJSONObject("locationBias").getJSONObject("circle")
    assertEquals(37.7749, circle.getJSONObject("center").getDouble("latitude"), 0.0001)
    assertEquals(-122.4194, circle.getJSONObject("center").getDouble("longitude"), 0.0001)
    assertEquals(25000.0, circle.getDouble("radius"), 0.0001)
  }

  @Test
  fun `places location bias preference defaults true persists toggle and restores from backup`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    assertTrue(repo.preferencesFlow.first().placesUseLocationBias)

    repo.setPlacesUseLocationBias(false)
    assertFalse(repo.preferencesFlow.first().placesUseLocationBias)

    val backupJson = repo.exportBackupJson()
    repo.setPlacesUseLocationBias(true)
    assertTrue(repo.preferencesFlow.first().placesUseLocationBias)

    repo.importBackupJson(backupJson)
    assertFalse(repo.preferencesFlow.first().placesUseLocationBias)
  }

  @Test
  fun `places autocomplete injects 25km locationBias only when permitted and toggle enabled`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val locationManager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val shadowLm = Shadows.shadowOf(locationManager)
    val recentLoc = Location(LocationManager.GPS_PROVIDER).apply {
      latitude = 40.7128
      longitude = -74.0060
      time = System.currentTimeMillis()
    }
    shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, recentLoc)

    var lastRequestBody = ""
    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        lastRequestBody = buffer.readUtf8()
        Response.Builder()
          .request(req)
          .protocol(Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .body("""{"suggestions":[]}""".toResponseBody("application/json".toMediaType()))
          .build()
      }
      .build()

    val repo = PlacesAutocompleteRepository(
      context = app,
      endpointUrl = PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL,
      httpClient = mockClient,
    )

    Shadows.shadowOf(app).denyPermissions(
      Manifest.permission.ACCESS_FINE_LOCATION,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    assertFalse(repo.hasLocationPermission())
    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = true)
    assertFalse(JSONObject(lastRequestBody).has("locationBias"))

    Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
    assertTrue(repo.hasLocationPermission())
    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = true)
    val biasedJson = JSONObject(lastRequestBody)
    assertTrue(biasedJson.has("locationBias"))
    val circle = biasedJson.getJSONObject("locationBias").getJSONObject("circle")
    assertEquals(40.7128, circle.getJSONObject("center").getDouble("latitude"), 0.0001)
    assertEquals(-74.0060, circle.getJSONObject("center").getDouble("longitude"), 0.0001)
    assertEquals(25000.0, circle.getDouble("radius"), 0.0001)

    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = false)
    assertFalse(JSONObject(lastRequestBody).has("locationBias"))
  }

  @Test
  fun `places navigation intents target google maps driving navigation with geo fallback`() {
    val destination = "Blue Bottle Coffee, Ferry Building, San Francisco, CA"
    val (primary, fallback) = buildPlaceNavigationIntents(destination)

    assertEquals(Intent.ACTION_VIEW, primary.action)
    assertEquals("com.google.android.apps.maps", primary.`package`)
    assertEquals("google.navigation", primary.data?.scheme)
    assertTrue(primary.data.toString().startsWith("google.navigation:q="))
    assertTrue(primary.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)

    assertEquals(Intent.ACTION_VIEW, fallback.action)
    assertNull(fallback.`package`)
    assertEquals("geo", fallback.data?.scheme)
    assertTrue(fallback.data.toString().startsWith("geo:0,0?q="))
    assertTrue(fallback.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
  }

  @Test
  fun `drawer search decimal period input strips extra space added after period while preserving normal spacing`() {
    val afterImmediateDot = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1", TextRange(1)),
      incoming = TextFieldValue("1. ", TextRange(3)),
    )
    assertEquals("1.", afterImmediateDot.text)
    assertEquals(TextRange(2), afterImmediateDot.selection)

    val afterDeferredDigit = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.", TextRange(2)),
      incoming = TextFieldValue("1. 5", TextRange(4)),
    )
    assertEquals("1.5", afterDeferredDigit.text)
    assertEquals(TextRange(3), afterDeferredDigit.selection)

    val afterSeparateSpace = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.", TextRange(2)),
      incoming = TextFieldValue("1. ", TextRange(3)),
    )
    assertEquals("1.", afterSeparateSpace.text)
    assertEquals(TextRange(2), afterSeparateSpace.selection)

    val leadingDot = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("", TextRange(0)),
      incoming = TextFieldValue(". ", TextRange(2)),
    )
    assertEquals(".", leadingDot.text)
    assertEquals(TextRange(1), leadingDot.selection)

    val leadingDigit = normalizeDrawerDecimalPeriodInput(
      previous = leadingDot,
      incoming = TextFieldValue(". 5", TextRange(3)),
    )
    assertEquals(".5", leadingDigit.text)
    assertEquals(TextRange(2), leadingDigit.selection)

    val afterOperator = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("4 + ", TextRange(4)),
      incoming = TextFieldValue("4 + . ", TextRange(6)),
    )
    assertEquals("4 + .", afterOperator.text)
    assertEquals(TextRange(5), afterOperator.selection)

    val middleInsert = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("12", TextRange(1)),
      incoming = TextFieldValue("1. 2", TextRange(3)),
    )
    assertEquals("1.2", middleInsert.text)
    assertEquals(TextRange(2), middleInsert.selection)

    val spaceAfterNumber = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.5", TextRange(3)),
      incoming = TextFieldValue("1.5 ", TextRange(4)),
    )
    assertEquals("1.5 ", spaceAfterNumber.text)

    val spaceAfterAbbrev = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("St.", TextRange(3)),
      incoming = TextFieldValue("St. ", TextRange(4)),
    )
    assertEquals("St. ", spaceAfterAbbrev.text)

    val pastedAddress = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("", TextRange(0)),
      incoming = TextFieldValue("St. Louis, MO", TextRange(13)),
    )
    assertEquals("St. Louis, MO", pastedAddress.text)
  }
}
