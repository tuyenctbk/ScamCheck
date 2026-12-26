package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Real Google Play In-App Review, Play In-App Update, and Share App integrations
 * with graceful Play Store listing fallback when running outside Play Store distribution.
 */
object AppGrowthHelper {

    private const val TAG = "AppGrowthHelper"

    suspend fun checkAvailablePlayUpdate(context: Context): AvailableUpdateInfo? =
        suspendCancellableCoroutine { cont ->
            val manager = runCatching { AppUpdateManagerFactory.create(context.applicationContext) }
                .getOrNull()
            if (manager == null) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                    val mapped = AvailableUpdateInfo(
                        isUpdateAvailable = available,
                        availableVersionCode = info.availableVersionCode(),
                        stalenessDays = info.clientVersionStalenessDays() ?: 0,
                        isImmediateRecommended = available &&
                            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
                            (info.clientVersionStalenessDays() ?: 0) >= 7
                    )
                    if (cont.isActive) cont.resume(mapped)
                }
                .addOnFailureListener { e ->
                    Log.d(TAG, "Play AppUpdate check unavailable in current environment: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
        }

    fun launchInAppReviewOrStore(
        activity: Activity,
        fallbackToStoreOnError: Boolean,
        onDone: (openedStoreOrReview: Boolean) -> Unit
    ) {
        val reviewManager = runCatching { ReviewManagerFactory.create(activity) }.getOrNull()
        if (reviewManager == null) {
            if (fallbackToStoreOnError) {
                onDone(openPlayStoreListing(activity))
            } else {
                onDone(false)
            }
            return
        }
        reviewManager.requestReviewFlow()
            .addOnSuccessListener { reviewInfo ->
                reviewManager.launchReviewFlow(activity, reviewInfo)
                    .addOnCompleteListener {
                        onDone(true)
                    }
            }
            .addOnFailureListener { e ->
                Log.d(TAG, "In-app review unavailable: ${e.message}")
                if (fallbackToStoreOnError) {
                    onDone(openPlayStoreListing(activity))
                } else {
                    onDone(false)
                }
            }
    }

    fun openPlayStoreListing(context: Context): Boolean {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(marketIntent) }.isSuccess) {
            return true
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent) }.isSuccess
    }

    fun shareApp(context: Context, language: VerdictLanguage) {
        val locale = language.toUiLocale()
        val cfg = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        val res = context.createConfigurationContext(cfg).resources
        val playUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
        val shareBody = res.getString(com.example.R.string.share_app_body, playUrl)
        val chooserTitle = res.getString(com.example.R.string.share_app_chooser_title)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareBody)
            putExtra(Intent.EXTRA_SUBJECT, res.getString(com.example.R.string.app_name))
        }
        runCatching { context.startActivity(Intent.createChooser(intent, chooserTitle)) }
            .onFailure { Log.w(TAG, "Could not launch app share chooser", it) }
    }
}
