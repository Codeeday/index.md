package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ProBillingUiState(
    val isConnected: Boolean = false,
    val isPurchaseBusy: Boolean = false,
    val formattedPrice: String? = null,
    val productTitle: String = "ShieldPulse Pro — Lifetime",
    val productDetailsAvailable: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val statusMessage: String? = null
)

class ProBillingManager(
    context: Context,
    private val onProVerified: (productId: String) -> Unit,
    private val onUserMessage: (String) -> Unit
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private var cachedProductDetails: ProductDetails? = null

    private val _state = MutableStateFlow(ProBillingUiState())
    val state: StateFlow<ProBillingUiState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryActivePurchases(userInitiated = false)
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.value = _state.value.copy(isConnected = true, statusMessage = null)
                    queryProductDetails()
                    queryActivePurchases(userInitiated = false)
                } else {
                    Log.w(TAG, "Billing setup returned ${billingResult.responseCode}: ${billingResult.debugMessage}")
                    _state.value = _state.value.copy(
                        isConnected = false,
                        statusMessage = "Play Store billing unavailable on this device (${billingResult.debugMessage.ifBlank { "check Play Store sign-in" }})."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = _state.value.copy(isConnected = false)
            }
        })
    }

    private fun queryProductDetails(onLoaded: (() -> Unit)? = null) {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRO_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = queryResult.productDetailsList.firstOrNull { it.productId == PRO_PRODUCT_ID }
                cachedProductDetails = details
                if (details != null) {
                    val price = details.oneTimePurchaseOfferDetails?.formattedPrice
                    _state.value = _state.value.copy(
                        formattedPrice = price,
                        productTitle = details.name.ifBlank { "ShieldPulse Pro — Lifetime" },
                        productDetailsAvailable = true,
                        statusMessage = null
                    )
                } else {
                    _state.value = _state.value.copy(
                        productDetailsAvailable = false,
                        statusMessage = "Product '$PRO_PRODUCT_ID' will go live once configured in Google Play Console."
                    )
                }
            } else {
                Log.w(TAG, "Product query failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
            }
            onLoaded?.invoke()
        }
    }

    fun queryActivePurchases(userInitiated: Boolean = true) {
        if (!billingClient.isReady) {
            if (userInitiated) {
                onUserMessage("Connecting to Google Play Billing… please try again in a moment.")
                start()
            }
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val proPurchase = purchases.firstOrNull { PRO_PRODUCT_ID in it.products }
                if (proPurchase != null) {
                    handlePurchase(proPurchase, fromRestore = userInitiated)
                } else if (userInitiated) {
                    onUserMessage("No previous ShieldPulse Pro purchase found for this Play account.")
                }
            } else if (userInitiated) {
                onUserMessage("Could not verify purchases: ${billingResult.debugMessage}")
            }
        }
    }

    fun launchUpgradeFlow(activity: Activity, obfuscatedUserId: String) {
        if (!billingClient.isReady) {
            onUserMessage("Play Billing is connecting… please try again shortly.")
            start()
            return
        }
        val details = cachedProductDetails
        if (details == null) {
            _state.value = _state.value.copy(isPurchaseBusy = true)
            queryProductDetails {
                _state.value = _state.value.copy(isPurchaseBusy = false)
                val refreshed = cachedProductDetails
                if (refreshed != null) {
                    launchFlowWithDetails(activity, refreshed, obfuscatedUserId)
                } else {
                    onUserMessage(
                        "One-time product '$PRO_PRODUCT_ID' is not published in Google Play Console yet."
                    )
                }
            }
            return
        }
        launchFlowWithDetails(activity, details, obfuscatedUserId)
    }

    private fun launchFlowWithDetails(
        activity: Activity,
        details: ProductDetails,
        obfuscatedUserId: String
    ) {
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .apply {
                if (obfuscatedUserId.isNotBlank()) {
                    setObfuscatedAccountId(obfuscatedUserId.take(64))
                }
            }
            .build()

        _state.value = _state.value.copy(isPurchaseBusy = true)
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.value = _state.value.copy(isPurchaseBusy = false)
            if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                queryActivePurchases(userInitiated = true)
            } else {
                onUserMessage("Unable to open Play checkout: ${result.debugMessage.ifBlank { "Error ${result.responseCode}" }}")
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        _state.value = _state.value.copy(isPurchaseBusy = false)
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (PRO_PRODUCT_ID in purchase.products) {
                        handlePurchase(purchase, fromRestore = false)
                    }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onUserMessage("Upgrade cancelled.")
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActivePurchases(userInitiated = true)
            }

            else -> {
                onUserMessage(
                    "Checkout could not complete (${billingResult.debugMessage.ifBlank { "code ${billingResult.responseCode}" }})."
                )
            }
        }
    }

    private fun handlePurchase(purchase: Purchase, fromRestore: Boolean) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                _state.value = _state.value.copy(isPendingPurchase = false)
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) { ackResult ->
                        if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            onProVerified(PRO_PRODUCT_ID)
                        } else {
                            Log.w(TAG, "Acknowledge failed: ${ackResult.responseCode} ${ackResult.debugMessage}")
                            onUserMessage("Purchase verified, confirming acknowledgment…")
                            onProVerified(PRO_PRODUCT_ID)
                        }
                    }
                } else {
                    onProVerified(PRO_PRODUCT_ID)
                    if (fromRestore) {
                        onUserMessage("ShieldPulse Pro restored!")
                    }
                }
            }

            Purchase.PurchaseState.PENDING -> {
                _state.value = _state.value.copy(
                    isPendingPurchase = true,
                    statusMessage = "Payment is pending confirmation from Google Play."
                )
                onUserMessage("Payment pending — Pro will unlock once Google Play confirms.")
            }

            else -> Unit
        }
    }

    fun destroy() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        const val PRO_PRODUCT_ID = "shieldpulse_pro_lifetime"
        private const val TAG = "ProBilling"
    }
}
