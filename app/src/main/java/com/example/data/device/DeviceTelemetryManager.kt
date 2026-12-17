package com.example.data.device

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.provider.ContactsContract
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.data.model.SharedFileCategory
import com.example.data.model.UsagePeriodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RealDeviceInfo(
    val deviceName: String,
    val deviceModel: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int
)

data class RealBatteryInfo(
    val batteryPercent: Int,
    val isCharging: Boolean
)

data class RealPermissionSnapshot(
    val cameraGranted: Boolean,
    val microphoneGranted: Boolean,
    val locationGranted: Boolean,
    val contactsGranted: Boolean,
    val notificationsGranted: Boolean,
    val selectedMediaMode: String,
    val usageAccessGranted: Boolean
)

data class RealAppUsageStat(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long,
    val periodType: UsagePeriodType,
    val dateKey: String
)

data class RealLocationReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val providerName: String,
    val addressLabel: String?
)

data class PickedContactInfo(
    val displayName: String,
    val phoneNumber: String,
    val email: String?
)

data class PickedFileMetadata(
    val fileName: String,
    val mimeType: String,
    val category: SharedFileCategory,
    val sizeBytes: Long
)

class DeviceTelemetryManager(private val context: Context) {

    fun readDeviceInfo(): RealDeviceInfo {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        val model = Build.MODEL ?: "Android Device"
        val displayModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"
        return RealDeviceInfo(
            deviceName = displayModel.take(100),
            deviceModel = model.take(100),
            manufacturer = manufacturer.take(80),
            androidVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun readBatteryInfo(): RealBatteryInfo {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            (bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0).coerceIn(0, 100)
        }
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return RealBatteryInfo(batteryPercent = pct, isCharging = charging)
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun readPermissionSnapshot(): RealPermissionSnapshot {
        fun granted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val locationGranted = granted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            granted(Manifest.permission.ACCESS_COARSE_LOCATION)

        return RealPermissionSnapshot(
            cameraGranted = granted(Manifest.permission.CAMERA),
            microphoneGranted = granted(Manifest.permission.RECORD_AUDIO),
            locationGranted = locationGranted,
            contactsGranted = granted(Manifest.permission.READ_CONTACTS),
            notificationsGranted = notificationsGranted,
            selectedMediaMode = "PHOTO_PICKER",
            usageAccessGranted = hasUsageAccess()
        )
    }

    suspend fun readUsageStats(periodType: UsagePeriodType): List<RealAppUsageStat> =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccess()) return@withContext emptyList()
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext emptyList()

            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance()
            val startTime = when (periodType) {
                UsagePeriodType.DAILY -> {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                UsagePeriodType.WEEKLY -> now - 7L * 24L * 60L * 60L * 1000L
                UsagePeriodType.MONTHLY -> now - 30L * 24L * 60L * 60L * 1000L
            }

            val interval = when (periodType) {
                UsagePeriodType.DAILY -> UsageStatsManager.INTERVAL_DAILY
                UsagePeriodType.WEEKLY -> UsageStatsManager.INTERVAL_WEEKLY
                UsagePeriodType.MONTHLY -> UsageStatsManager.INTERVAL_MONTHLY
            }

            val statsMap = usm.queryAndAggregateUsageStats(startTime, now)
                .ifEmpty {
                    usm.queryUsageStats(interval, startTime, now)
                        ?.associateBy { it.packageName }
                        ?: emptyMap()
                }

            val pm = context.packageManager
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

            statsMap.values
                .filter { it.totalTimeInForeground > 1000L }
                .sortedByDescending { it.totalTimeInForeground }
                .take(15)
                .map { stat ->
                    val label = try {
                        val appInfo = pm.getApplicationInfo(stat.packageName, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (_: Exception) {
                        stat.packageName.substringAfterLast('.')
                    }
                    RealAppUsageStat(
                        packageName = stat.packageName.take(200),
                        appLabel = label.take(120).ifBlank { stat.packageName },
                        foregroundTimeMs = stat.totalTimeInForeground,
                        periodType = periodType,
                        dateKey = dateKey
                    )
                }
        }

    @SuppressLint("MissingPermission")
    suspend fun readCurrentLocation(): RealLocationReading? = withContext(Dispatchers.IO) {
        val snapshot = readPermissionSnapshot()
        if (!snapshot.locationGranted) return@withContext null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var bestLocation: Location? = null
        for (provider in providers) {
            val enabled = try {
                lm.isProviderEnabled(provider)
            } catch (_: Exception) {
                false
            }
            if (!enabled) continue
            val loc = try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            }
            if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                bestLocation = loc
            }
        }
        val location = bestLocation ?: return@withContext null
        val addressLabel = resolveAddressLabel(location.latitude, location.longitude)
        RealLocationReading(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy.toDouble().coerceAtLeast(0.0),
            providerName = (location.provider ?: "gps").take(40),
            addressLabel = addressLabel
        )
    }

    @Suppress("DEPRECATION")
    private fun resolveAddressLabel(lat: Double, lon: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            listOfNotNull(addr?.locality, addr?.adminArea, addr?.countryName)
                .joinToString(", ")
                .take(200)
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readFileMetadata(uri: Uri, forcedCategory: SharedFileCategory? = null): PickedFileMetadata? =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            val mimeType = cr.getType(uri) ?: "application/octet-stream"
            var fileName = uri.lastPathSegment ?: "shared_file"
            var sizeBytes = 0L

            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            fileName = cursor.getString(nameIdx) ?: fileName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }

            val category = forcedCategory ?: when {
                mimeType.startsWith("image/") -> SharedFileCategory.PHOTO
                mimeType.startsWith("video/") -> SharedFileCategory.VIDEO
                else -> SharedFileCategory.DOCUMENT
            }

            PickedFileMetadata(
                fileName = fileName.take(200),
                mimeType = mimeType.take(120),
                category = category,
                sizeBytes = sizeBytes
            )
        }

    suspend fun readContactFromPickerUri(contactUri: Uri): PickedContactInfo? =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            var contactId: String? = null
            var displayName = ""

            cr.query(
                contactUri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    if (idIdx >= 0) contactId = cursor.getString(idIdx)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: ""
                }
            }

            if (contactId.isNullOrBlank()) return@withContext null

            var phoneNumber = ""
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                cr.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { phoneCursor ->
                    if (phoneCursor.moveToFirst()) {
                        val numIdx = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        if (numIdx >= 0) phoneNumber = phoneCursor.getString(numIdx) ?: ""
                    }
                }
            }

            var email: String? = null
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                cr.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                    "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )?.use { emailCursor ->
                    if (emailCursor.moveToFirst()) {
                        val emailIdx = emailCursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                        if (emailIdx >= 0) email = emailCursor.getString(emailIdx)?.take(160)
                    }
                }
            }

            if (displayName.isBlank()) return@withContext null
            PickedContactInfo(
                displayName = displayName.take(120),
                phoneNumber = phoneNumber.take(40),
                email = email
            )
        }
}
