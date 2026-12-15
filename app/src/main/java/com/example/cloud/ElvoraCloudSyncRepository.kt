package com.example.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.MenuItemEntity
import com.example.data.QrCodeEntity
import com.example.data.RestaurantTenantEntity
import com.example.data.TableEntity
import com.example.qr.QrUrlValidator
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import kotlin.math.max
import kotlin.math.roundToInt

data class CloudCatalogSyncSummary(
  val restaurantToken: String,
  val syncedMenuItems: Int,
  val syncedQrCodes: Int
)

class ElvoraCloudSyncRepository(context: Context) {
  private val appContext: Context = context.applicationContext ?: context
  private val databaseId: String = appContext.getString(R.string.firestore_database_id)
  private val random = SecureRandom()

  private fun ensureFirebaseApp() {
    if (FirebaseApp.getApps(appContext).isEmpty()) {
      runCatching { FirebaseApp.initializeApp(appContext) }
    }
  }

  private fun firestoreOrNull(): FirebaseFirestore? {
    ensureFirebaseApp()
    return runCatching { FirebaseFirestore.getInstance(databaseId) }.getOrNull()
  }

  private fun requireFirestore(): FirebaseFirestore =
    firestoreOrNull() ?: throw IllegalStateException("Firebase Firestore is not initialized on this device.")

  fun currentOwnerUid(): String? {
    ensureFirebaseApp()
    return runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
  }

  suspend fun syncRestaurantCatalogAndQrs(
    restaurant: RestaurantTenantEntity,
    restaurantToken: String,
    currencySymbol: String,
    taxRatePercent: Double,
    publicBaseUrl: String,
    tables: List<TableEntity>,
    menuItems: List<MenuItemEntity>,
    qrCodes: List<QrCodeEntity>
  ): Result<CloudCatalogSyncSummary> {
    val ownerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first to sync your digital menu and QR codes to the cloud."))

    val validatedBaseUrl = QrUrlValidator.validatePublicMenuBaseUrl(publicBaseUrl)
      .getOrElse { return Result.failure(it) }

    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken, "elvora-rest-${restaurant.id}")
    val restPath = "restaurants/$cleanToken"

    return try {
      val firestore = requireFirestore()
      val restRef = firestore.collection("restaurants").document(cleanToken)
      val existingRest = restRef.get().await()

      val tableOptions = tables
        .map { it.tableNumber.trim().ifBlank { it.tableName.trim() } }
        .filter { it.isNotBlank() }
        .distinct()
        .take(100)

      val mutableRestFields = mutableMapOf<String, Any>(
        "localRestaurantId" to restaurant.id,
        "restaurantName" to restaurant.restaurantName.trim().ifBlank { "ELVORA Cafe" }.take(120),
        "restaurantType" to restaurant.restaurantType.trim().take(50),
        "city" to restaurant.city.trim().take(80),
        "address" to restaurant.address.trim().take(200),
        "phone" to restaurant.phone.trim().take(30),
        "currency" to restaurant.currency.trim().ifBlank { "NPR" }.take(30),
        "currencySymbol" to currencySymbol.trim().ifBlank { "Rs." }.take(10),
        "taxRatePercent" to taxRatePercent.coerceIn(0.0, 50.0),
        "googleMapsUrl" to restaurant.googleMapsUrl.trim().take(500),
        "publicBaseUrl" to validatedBaseUrl.take(250),
        "tableOptions" to tableOptions,
        "active" to true,
        "updatedAt" to FieldValue.serverTimestamp()
      )

      if (existingRest.exists()) {
        val existingOwner = existingRest.getString("ownerUid")
        if (existingOwner != null && existingOwner != ownerUid) {
          return Result.failure(
            IllegalStateException("Restaurant token '$cleanToken' belongs to another Google account.")
          )
        }
        restRef.update(mutableRestFields).await()
      } else {
        val createFields = mutableMapOf<String, Any>(
          "restaurantToken" to cleanToken,
          "ownerUid" to ownerUid,
          "createdAt" to FieldValue.serverTimestamp()
        ).apply { putAll(mutableRestFields) }
        restRef.set(createFields).await()
      }

      // Sync menu items (and remove deleted local items if any exist only in cloud)
      val cloudItemsRef = restRef.collection("menu_items")
      val existingCloudItems = cloudItemsRef.get().await()
      val activeDocIds = menuItems.map { "item_${it.id}" }.toSet()

      existingCloudItems.documents.forEach { snap ->
        if (snap.id !in activeDocIds) {
          runCatching { snap.reference.delete().await() }
        }
      }

      var syncedItems = 0
      menuItems.forEachIndexed { index, item ->
        val docId = "item_${item.id}"
        val docRef = cloudItemsRef.document(docId)
        val existingItem = existingCloudItems.documents.firstOrNull { it.id == docId }
        val webImage = buildWebSafeImageUrl(item.imageUrl)

        val mutableItemFields = mutableMapOf<String, Any>(
          "localItemId" to item.id,
          "name" to item.name.trim().ifBlank { "Dish" }.take(120),
          "category" to item.category.trim().ifBlank { "General" }.take(60),
          "price" to item.price.coerceIn(0.0, 1_000_000.0),
          "originalPrice" to item.originalPrice.coerceIn(0.0, 1_000_000.0),
          "offerBadge" to item.offerBadge.trim().take(60),
          "description" to item.description.trim().take(600),
          "webImageUrl" to webImage,
          "veg" to item.isVeg,
          "available" to item.isAvailable,
          "featured" to item.isFeatured,
          "combo" to item.isCombo,
          "expectedPrepMinutes" to item.expectedPrepMinutes.coerceIn(1, 240),
          "sortOrder" to (if (item.sortOrder > 0) item.sortOrder else index + 1).coerceIn(0, 100_000),
          "sizesConfig" to item.sizesConfig.trim().take(400),
          "addonsConfig" to item.addonsConfig.trim().take(400),
          "extrasConfig" to item.extrasConfig.trim().take(400),
          "enableSpiceLevel" to item.enableSpiceLevel,
          "enableSugarLevel" to item.enableSugarLevel,
          "enableIceLevel" to item.enableIceLevel,
          "updatedAt" to FieldValue.serverTimestamp()
        )

        if (existingItem != null && existingItem.exists()) {
          docRef.update(mutableItemFields).await()
        } else {
          val createItem = mutableMapOf<String, Any>(
            "ownerUid" to ownerUid,
            "restaurantToken" to cleanToken,
            "createdAt" to FieldValue.serverTimestamp()
          ).apply { putAll(mutableItemFields) }
          docRef.set(createItem).await()
        }
        syncedItems++
      }

      // Sync QR codes cleanly
      val cloudQrRef = restRef.collection("qr_codes")
      val existingCloudQrs = cloudQrRef
        .whereEqualTo("ownerUid", ownerUid)
        .get()
        .await()
      val activeQrTokens = qrCodes.map { it.qrToken }.toSet()

      existingCloudQrs.documents.forEach { snap ->
        if (snap.id !in activeQrTokens) {
          runCatching { snap.reference.delete().await() }
        }
      }

      var syncedQrs = 0
      qrCodes.forEach { qr ->
        val safeUrl = QrUrlValidator.buildQrMenuUrl(
          baseUrl = validatedBaseUrl,
          restaurantToken = cleanToken,
          qrToken = qr.qrToken,
          tableNumber = qr.tableNumber.takeIf { it.isNotBlank() }
        ).getOrElse { qr.targetUrl }

        val docRef = cloudQrRef.document(qr.qrToken)
        val existingQr = existingCloudQrs.documents.firstOrNull { it.id == qr.qrToken }

        val mutableQrFields = mutableMapOf<String, Any>(
          "qrType" to (if (qr.qrType == "TABLE") "TABLE" else "RESTAURANT_MENU"),
          "localTableId" to qr.tableId.coerceAtLeast(0L),
          "tableNumber" to qr.tableNumber.trim().take(40),
          "tableName" to qr.tableName.trim().ifBlank { "Restaurant Menu" }.take(80),
          "area" to qr.area.trim().take(60),
          "targetUrl" to safeUrl.take(500),
          "active" to qr.isActive,
          "updatedAt" to FieldValue.serverTimestamp()
        )

        if (existingQr != null && existingQr.exists()) {
          docRef.update(mutableQrFields).await()
        } else {
          val createQr = mutableMapOf<String, Any>(
            "qrToken" to qr.qrToken,
            "ownerUid" to ownerUid,
            "restaurantToken" to cleanToken,
            "createdAt" to FieldValue.serverTimestamp()
          ).apply { putAll(mutableQrFields) }
          docRef.set(createQr).await()
        }
        syncedQrs++
      }

      Result.success(
        CloudCatalogSyncSummary(
          restaurantToken = cleanToken,
          syncedMenuItems = syncedItems,
          syncedQrCodes = syncedQrs
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, restPath)
      Result.failure(e)
    }
  }

  suspend fun upsertQrCodeToCloud(
    restaurantToken: String,
    qr: QrCodeEntity
  ): Result<Unit> {
    val ownerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Google Sign-In required to sync QR state."))
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val path = "restaurants/$cleanToken/qr_codes/${qr.qrToken}"

    return try {
      val firestore = requireFirestore()
      val restSnap = firestore.collection("restaurants").document(cleanToken).get().await()
      if (!restSnap.exists()) {
        return Result.failure(IllegalStateException("Please sync your menu catalog once before pushing single QR changes."))
      }
      val docRef = firestore.collection("restaurants").document(cleanToken)
        .collection("qr_codes").document(qr.qrToken)
      val snap = docRef.get().await()
      val mutableFields = mutableMapOf<String, Any>(
        "qrType" to (if (qr.qrType == "TABLE") "TABLE" else "RESTAURANT_MENU"),
        "localTableId" to qr.tableId.coerceAtLeast(0L),
        "tableNumber" to qr.tableNumber.trim().take(40),
        "tableName" to qr.tableName.trim().ifBlank { "Restaurant Menu" }.take(80),
        "area" to qr.area.trim().take(60),
        "targetUrl" to qr.targetUrl.take(500),
        "active" to qr.isActive,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (snap.exists()) {
        docRef.update(mutableFields).await()
      } else {
        val createFields = mutableMapOf<String, Any>(
          "qrToken" to qr.qrToken,
          "ownerUid" to ownerUid,
          "restaurantToken" to cleanToken,
          "createdAt" to FieldValue.serverTimestamp()
        ).apply { putAll(mutableFields) }
        docRef.set(createFields).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeCustomerOrdersForOwner(ownerUid: String): Flow<Result<List<CloudCustomerOrder>>> {
    val firestore = firestoreOrNull()
      ?: return flowOf(Result.failure(IllegalStateException("Firebase Firestore is not initialized on this device.")))
    val query = firestore.collection("customer_orders")
      .whereEqualTo("ownerUid", ownerUid)

    return query.snapshots(MetadataChanges.INCLUDE)
      .map { snapshot ->
        val list = snapshot.documents
          .mapNotNull { CloudCustomerOrder.fromSnapshot(it) }
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
        Result.success(list)
      }
      .catch { error ->
        if (error is CancellationException) throw error
        val fsErr = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        val ex = fsErr ?: (error as? Exception ?: Exception(error.message ?: "Stream error"))
        FirestoreErrorHandler.handleFirestoreError(ex, OperationType.LIST, "customer_orders")
        emit(Result.failure(ex))
      }
  }

  suspend fun updateCustomerOrderStatus(
    cloudOrderId: String,
    newStatus: String,
    prepMinutes: Int? = null,
    rejectionReason: String? = null
  ): Result<Unit> {
    if (currentOwnerUid() == null) {
      return Result.failure(IllegalStateException("Google Sign-In required to update cloud order status."))
    }
    val path = "customer_orders/$cloudOrderId"
    return try {
      val updates = mutableMapOf<String, Any>(
        "status" to newStatus,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (prepMinutes != null && prepMinutes in 1..240) {
        updates["prepMinutes"] = prepMinutes
      }
      if (!rejectionReason.isNullOrBlank()) {
        updates["rejectionReason"] = rejectionReason.trim().take(200)
      }
      requireFirestore().collection("customer_orders").document(cloudOrderId)
        .update(updates)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun submitCustomerOrderToCloud(
    restaurantToken: String,
    ownerUid: String,
    localRestaurantId: Long,
    qrId: String,
    orderNumber: String,
    tableNumber: String,
    tableName: String,
    orderType: String,
    customerName: String,
    customerPhone: String,
    specialInstructions: String,
    itemsSummary: String,
    itemsLines: List<String>,
    subtotal: Double,
    discount: Double,
    tax: Double,
    grandTotal: Double,
    paymentMethod: String,
    source: String = "IN_APP_PREVIEW"
  ): Result<String> {
    val cleanRestToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val bytes = ByteArray(10)
    random.nextBytes(bytes)
    val hex = bytes.joinToString("") { "%02x".format(it) }
    val orderId = "ord_${System.currentTimeMillis()}_$hex"
    val path = "customer_orders/$orderId"

    return try {
      val payload = mutableMapOf<String, Any>(
        "orderNumber" to orderNumber.take(40),
        "restaurantToken" to cleanRestToken,
        "ownerUid" to ownerUid,
        "localRestaurantId" to localRestaurantId.coerceAtLeast(1L),
        "qrId" to qrId.ifBlank { "DIRECT_MENU" }.take(128),
        "tableNumber" to tableNumber.take(40),
        "tableName" to tableName.ifBlank { "Counter" }.take(80),
        "orderType" to (if (orderType == "Takeaway") "Takeaway" else "Dine-in"),
        "itemsSummary" to itemsSummary.ifBlank { "Order items" }.take(1000),
        "itemsLines" to itemsLines.take(50).ifEmpty { listOf("Order items") },
        "subtotal" to subtotal.coerceAtLeast(0.0),
        "discount" to discount.coerceAtLeast(0.0),
        "tax" to tax.coerceAtLeast(0.0),
        "grandTotal" to grandTotal.coerceAtLeast(0.01),
        "status" to "Pending",
        "paymentMethod" to paymentMethod.ifBlank { "Pay at Counter" }.take(40),
        "source" to source.take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (customerName.isNotBlank()) payload["customerName"] = customerName.trim().take(80)
      if (customerPhone.isNotBlank()) payload["customerPhone"] = customerPhone.trim().take(30)
      if (specialInstructions.isNotBlank()) payload["specialInstructions"] = specialInstructions.trim().take(300)

      requireFirestore().collection("customer_orders").document(orderId)
        .set(payload)
        .await()
      Result.success(orderId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  private suspend fun buildWebSafeImageUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return@withContext ""
    if (trimmed.startsWith("res:") || trimmed.startsWith("https://") || trimmed.startsWith("data:image/")) {
      return@withContext trimmed.take(79_500)
    }
    if (!trimmed.startsWith("file://")) return@withContext ""

    return@withContext try {
      val path = Uri.parse(trimmed).path ?: return@withContext ""
      val file = File(path)
      if (!file.exists()) return@withContext ""

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      val maxDim = 280
      var sample = 1
      while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
        sample *= 2
      }

      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
      val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@withContext ""

      val longest = max(decoded.width, decoded.height).coerceAtLeast(1)
      val scaled = if (longest > maxDim) {
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, w, h, true).also {
          if (it !== decoded) decoded.recycle()
        }
      } else {
        decoded
      }

      var encodedResult = ""
      for (quality in listOf(72, 55, 40, 28)) {
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val bytes = baos.toByteArray()
        if (bytes.size <= 54_000) {
          encodedResult = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
          break
        }
      }
      scaled.recycle()
      encodedResult.take(79_500)
    } catch (_: Exception) {
      ""
    }
  }
}
