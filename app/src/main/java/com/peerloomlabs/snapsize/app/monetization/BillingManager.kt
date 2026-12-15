package com.peerloomlabs.snapsize.app.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.peerloomlabs.snapsize.app.BuildConfig
import com.peerloomlabs.snapsize.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingUiState(
    val isProOwned: Boolean = false,
    val formattedPrice: String = "₹99",
    val isStoreReady: Boolean = false,
    val isBusy: Boolean = false,
    val message: String? = null
)

class BillingManager(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val productId = BuildConfig.PRO_PRODUCT_ID

    private val _billingState = MutableStateFlow(BillingUiState())
    val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private var proProductDetails: ProductDetails? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _billingState.update { it.copy(isProOwned = settings.isProUnlocked) }
            }
        }
        startConnection()
    }

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryOwnedPurchases(showUserFeedback = false)
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.update { it.copy(isStoreReady = true) }
                        queryProductDetails()
                        queryOwnedPurchases(showUserFeedback = false)
                    } else {
                        _billingState.update { it.copy(isStoreReady = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.update { it.copy(isStoreReady = false) }
                }
            })
        }
    }

    private fun queryProductDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = detailsList.firstOrNull { it.productId == productId }
                proProductDetails = details
                val price = details?.oneTimePurchaseOfferDetails?.formattedPrice
                if (!price.isNullOrBlank()) {
                    _billingState.update { it.copy(formattedPrice = price) }
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        if (!billingClient.isReady) {
            startConnection()
            _billingState.update {
                it.copy(message = "Connecting to Google Play Store. Please try again in a moment.")
            }
            return
        }

        val details = proProductDetails
        if (details == null) {
            queryProductDetails()
            _billingState.update {
                it.copy(
                    message = "SnapSize Pro product is not yet active on Google Play for this test build. Once published in Play Console ($productId), purchases will open automatically."
                )
            }
            return
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        _billingState.update { it.copy(isBusy = true, message = null) }
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(
                    isBusy = false,
                    message = "Could not open Google Play checkout (${launchResult.debugMessage})."
                )
            }
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            _billingState.update {
                it.copy(message = "Unable to reach Google Play right now. Check your connection and try again.")
            }
            return
        }
        queryOwnedPurchases(showUserFeedback = true)
    }

    private fun queryOwnedPurchases(showUserFeedback: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        if (showUserFeedback) {
            _billingState.update { it.copy(isBusy = true, message = null) }
        }

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val proPurchase = purchases.firstOrNull { purchase ->
                    purchase.products.contains(productId) &&
                        purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                }

                if (proPurchase != null) {
                    acknowledgeIfNeeded(proPurchase)
                    grantProEntitlement(
                        message = if (showUserFeedback) "SnapSize Pro purchase restored! Ads are removed." else null
                    )
                } else {
                    scope.launch {
                        settingsRepository.setProUnlocked(false)
                    }
                    _billingState.update {
                        it.copy(
                            isProOwned = false,
                            isBusy = false,
                            message = if (showUserFeedback) "No previous SnapSize Pro purchase found on this Google account." else it.message
                        )
                    }
                }
            } else if (showUserFeedback) {
                _billingState.update {
                    it.copy(
                        isBusy = false,
                        message = "Could not verify purchases with Google Play."
                    )
                }
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val proPurchase = purchases?.firstOrNull { it.products.contains(productId) }
                if (proPurchase != null) {
                    when (proPurchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            acknowledgeIfNeeded(proPurchase)
                            grantProEntitlement("Thank you! SnapSize Pro is now active and ads are removed.")
                        }
                        Purchase.PurchaseState.PENDING -> {
                            _billingState.update {
                                it.copy(
                                    isBusy = false,
                                    message = "Payment is pending confirmation from Google Play. Pro will unlock automatically once completed."
                                )
                            }
                        }
                        else -> _billingState.update { it.copy(isBusy = false) }
                    }
                } else {
                    _billingState.update { it.copy(isBusy = false) }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.update { it.copy(isBusy = false, message = null) }
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryOwnedPurchases(showUserFeedback = true)
            }

            else -> {
                _billingState.update {
                    it.copy(
                        isBusy = false,
                        message = "Purchase did not complete (${billingResult.debugMessage})."
                    )
                }
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ackParams) { }
        }
    }

    private fun grantProEntitlement(message: String?) {
        scope.launch {
            settingsRepository.setProUnlocked(true)
        }
        _billingState.update {
            it.copy(
                isProOwned = true,
                isBusy = false,
                message = message ?: it.message
            )
        }
    }

    fun clearMessage() {
        _billingState.update { it.copy(message = null) }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }
}
