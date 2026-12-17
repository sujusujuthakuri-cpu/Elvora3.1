package com.example.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.CustomerEntity
import com.example.data.InventoryItemEntity
import com.example.data.MenuItemEntity
import com.example.data.OrderEntity
import com.example.data.QrCodeEntity
import com.example.data.RestaurantTenantEntity
import com.example.data.StaffEntity
import com.example.data.TableEntity
import com.example.data.TransactionEntity
import com.example.qr.QrUrlValidator
import java.security.MessageDigest
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class CloudCatalogSyncSummary(
  val restaurantToken: String,
  val syncedMenuItems: Int
)

class ElvoraCloudSyncRepository(context: Context) {
  private val appContext: Context = context.applicationContext ?: context
  private val databaseId: String = appContext.getString(R.string.firestore_database_id)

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

  suspend fun syncRestaurantCatalog(
    restaurant: RestaurantTenantEntity,
    restaurantToken: String,
    currencySymbol: String,
    taxRatePercent: Double,
    publicBaseUrl: String,
    tables: List<TableEntity>,
    menuItems: List<MenuItemEntity>
  ): Result<CloudCatalogSyncSummary> {
    val ownerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first to sync your cafe workspace to the cloud."))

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
        "restaurantType" to restaurant.restaurantType.trim().ifBlank { "Cafe" }.take(50),
        "city" to restaurant.city.trim().take(80),
        "address" to restaurant.address.trim().take(200),
        "phone" to restaurant.phone.trim().take(30),
        "currency" to restaurant.currency.trim().ifBlank { "NPR" }.take(30),
        "currencySymbol" to currencySymbol.trim().ifBlank { "Rs." }.take(10),
        "taxRatePercent" to taxRatePercent.coerceIn(0.0, 50.0),
        "googleMapsUrl" to restaurant.googleMapsUrl.trim().take(500),
        "publicBaseUrl" to validatedBaseUrl.take(250),
        "tableOptions" to tableOptions,
        "menuPublished" to restaurant.menuPublished,
        "tagline" to restaurant.tagline.trim().take(160),
        "logoUrl" to buildWebSafeImageUrl(restaurant.logoUrl),
        "updatedAt" to FieldValue.serverTimestamp()
      )

      val effectiveOwnerUid: String
      if (existingRest.exists()) {
        val existingOwner = existingRest.getString("ownerUid") ?: ownerUid
        val existingRoles = (existingRest.get("memberRoles") as? Map<*, *>)?.entries
          ?.mapNotNull { (k, v) ->
            val ks = k as? String
            val vs = v as? String
            if (ks != null && vs != null) ks to vs else null
          }?.toMap()?.toMutableMap() ?: mutableMapOf()
        val isManager = existingRoles[ownerUid] == "Manager"
        if (existingOwner != ownerUid && !isManager) {
          return Result.failure(
            IllegalStateException("Restaurant token '$cleanToken' belongs to another Google account.")
          )
        }
        effectiveOwnerUid = existingOwner
        val existingUids = (existingRest.get("memberUids") as? List<*>)?.mapNotNull { it as? String }?.toMutableSet()
          ?: mutableSetOf()
        existingUids.add(effectiveOwnerUid)
        existingUids.add(ownerUid)
        if (!existingRoles.containsKey(effectiveOwnerUid)) {
          existingRoles[effectiveOwnerUid] = "Owner"
        }
        mutableRestFields["memberUids"] = existingUids.toList().take(50)
        mutableRestFields["memberRoles"] = existingRoles
        if (existingOwner == ownerUid) {
          mutableRestFields["active"] = true
        } else {
          // Manager updates cannot mutate active or localRestaurantId under security rules
          mutableRestFields.remove("localRestaurantId")
        }
        restRef.update(mutableRestFields).await()
      } else {
        effectiveOwnerUid = ownerUid
        val createFields = mutableMapOf<String, Any>(
          "restaurantToken" to cleanToken,
          "ownerUid" to effectiveOwnerUid,
          "memberUids" to listOf(effectiveOwnerUid),
          "memberRoles" to mapOf(effectiveOwnerUid to "Owner"),
          "active" to true,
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
            "ownerUid" to effectiveOwnerUid,
            "restaurantToken" to cleanToken,
            "createdAt" to FieldValue.serverTimestamp()
          ).apply { putAll(mutableItemFields) }
          docRef.set(createItem).await()
        }
        syncedItems++
      }

      Result.success(
        CloudCatalogSyncSummary(
          restaurantToken = cleanToken,
          syncedMenuItems = syncedItems
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, restPath)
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

  // =========================================================================
  // MULTI-DEVICE WORKSPACE ACCESS, RBAC & REAL-TIME SYNC
  // =========================================================================

  private data class WorkspaceAcl(
    val restaurantToken: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val memberRoles: Map<String, String>,
    val privilegedUids: List<String>,
    val financeUids: List<String>,
    val managerUids: List<String>,
    val memberEmails: List<String>,
    val privilegedEmails: List<String>,
    val financeEmails: List<String>,
    val callerRole: String
  )

  private suspend fun resolveWorkspaceAcl(
    firestore: FirebaseFirestore,
    restaurantToken: String,
    callerUid: String
  ): WorkspaceAcl? {
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val restRef = firestore.collection("restaurants").document(cleanToken)
    val restSnap = restRef.get().await()
    if (!restSnap.exists()) return null

    val ownerUid = restSnap.getString("ownerUid") ?: callerUid
    val rawRoles = (restSnap.get("memberRoles") as? Map<*, *>)?.entries
      ?.mapNotNull { (k, v) ->
        val ks = k as? String
        val vs = v as? String
        if (ks != null && vs != null) ks to vs else null
      }?.toMap()?.toMutableMap() ?: mutableMapOf()
    if (!rawRoles.containsKey(ownerUid)) rawRoles[ownerUid] = "Owner"

    val rawUids = ((restSnap.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList())
      .toMutableSet()
    rawUids.add(ownerUid)

    val callerRole = when {
      ownerUid == callerUid -> "Owner"
      else -> rawRoles[callerUid] ?: ""
    }
    if (callerRole.isBlank()) return null

    val managerUids = rawRoles.filterValues { it == "Owner" || it == "Manager" }.keys.toMutableSet().apply {
      add(ownerUid)
    }.toList().take(50)

    val financeUids = rawRoles.filterValues { it == "Owner" || it == "Manager" || it == "Cashier" }.keys.toMutableSet().apply {
      add(ownerUid)
    }.toList().take(50)

    val authEmails = mutableListOf<CloudAuthorizedMember>()
    if (callerRole == "Owner" || callerRole == "Manager") {
      runCatching {
        val emailSnaps = restRef.collection("authorized_emails")
          .whereEqualTo("ownerUid", ownerUid)
          .get()
          .await()
        emailSnaps.documents.mapNotNull { CloudAuthorizedMember.fromSnapshot(it) }
          .filter { it.status == "Active" }
          .let { authEmails.addAll(it) }
      }
    }

    val memberEmails = authEmails.map { it.email.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(50)
    val privilegedEmails = authEmails.filter { it.role == "Manager" }.map { it.email.trim().lowercase() }.distinct().take(50)
    val financeEmails = authEmails.filter { it.role == "Manager" || it.role == "Cashier" }.map { it.email.trim().lowercase() }.distinct().take(50)

    return WorkspaceAcl(
      restaurantToken = cleanToken,
      ownerUid = ownerUid,
      memberUids = rawUids.toList().take(50),
      memberRoles = rawRoles,
      privilegedUids = managerUids,
      financeUids = financeUids,
      managerUids = managerUids,
      memberEmails = memberEmails,
      privilegedEmails = privilegedEmails,
      financeEmails = financeEmails,
      callerRole = callerRole
    )
  }

  private fun sanitizeInviteId(restaurantToken: String, emailLower: String): String {
    val cleanRest = QrUrlValidator.sanitizeToken(restaurantToken)
    val cleanMail = emailLower.replace(Regex("[^a-z0-9]"), "_").take(54)
    return "inv_${cleanRest}_$cleanMail".take(128)
  }

  suspend fun discoverAccessibleWorkspaces(uid: String): Result<List<CloudRestaurantWorkspace>> {
    val firestore = firestoreOrNull()
      ?: return Result.failure(IllegalStateException("Firebase Firestore is not initialized."))
    return try {
      val ownerQuery = firestore.collection("restaurants")
        .whereEqualTo("ownerUid", uid)
        .get()
        .await()
      val memberQuery = firestore.collection("restaurants")
        .whereArrayContains("memberUids", uid)
        .get()
        .await()
      val merged = (ownerQuery.documents + memberQuery.documents)
        .mapNotNull { CloudRestaurantWorkspace.fromSnapshot(it) }
        .associateBy { it.restaurantToken }
        .values
        .sortedBy { it.restaurantName }
      Result.success(merged)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "restaurants")
      Result.failure(e)
    }
  }

  suspend fun claimInvitesForSignedInUser(
    uid: String,
    email: String?,
    emailVerified: Boolean
  ): Result<List<CloudWorkspaceInvite>> {
    if (!emailVerified || email.isNullOrBlank()) return Result.success(emptyList())
    val firestore = firestoreOrNull() ?: return Result.success(emptyList())
    val cleanEmail = email.trim().lowercase()
    return try {
      val snap = firestore.collection("staff_invites")
        .whereEqualTo("email", cleanEmail)
        .get()
        .await()
      val claimed = mutableListOf<CloudWorkspaceInvite>()
      for (doc in snap.documents) {
        val invite = CloudWorkspaceInvite.fromSnapshot(doc) ?: continue
        if (invite.status == "Revoked") continue

        val restRef = firestore.collection("restaurants").document(invite.restaurantToken)
        val restSnap = runCatching { restRef.get().await() }.getOrNull() ?: continue
        if (!restSnap.exists()) continue

        val existingUids = ((restSnap.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList())
          .toMutableSet()
        val existingRoles = (restSnap.get("memberRoles") as? Map<*, *>)?.entries
          ?.mapNotNull { (k, v) ->
            val ks = k as? String
            val vs = v as? String
            if (ks != null && vs != null) ks to vs else null
          }?.toMap()?.toMutableMap() ?: mutableMapOf()

        if (uid !in existingUids || existingRoles[uid] != invite.role) {
          existingUids.add(uid)
          existingRoles[uid] = invite.role
          runCatching {
            restRef.update(
              mapOf(
                "memberUids" to existingUids.toList().take(50),
                "memberRoles" to existingRoles,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            ).await()
          }
        }

        val authRef = restRef.collection("authorized_emails").document(cleanEmail)
        runCatching {
          authRef.update(
            mapOf(
              "claimedUid" to uid,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          ).await()
        }

        if (invite.status != "Active" || invite.claimedUid != uid) {
          runCatching {
            doc.reference.update(
              mapOf(
                "status" to "Active",
                "claimedUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            ).await()
          }
        }
        claimed.add(invite.copy(status = "Active", claimedUid = uid))
      }
      Result.success(claimed)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "staff_invites")
      Result.failure(e)
    }
  }

  suspend fun authorizeStaffEmail(
    restaurantToken: String,
    restaurantName: String,
    email: String,
    name: String,
    role: String
  ): Result<Unit> {
    val callerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first to authorize multi-device users."))
    val cleanEmail = email.trim().lowercase()
    if (!Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$").matches(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Enter a valid staff email address."))
    }
    val cleanRole = role.trim().takeIf { it in listOf("Manager", "Cashier", "Chef", "Waiter") } ?: "Waiter"
    val cleanName = name.trim().ifBlank { cleanEmail.substringBefore("@") }.take(100)
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val firestore = requireFirestore()

    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid)
        ?: return Result.failure(IllegalStateException("Sync your workspace catalog once before authorizing team members."))
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") {
        return Result.failure(IllegalStateException("Only the Owner or a Manager can authorize team access."))
      }

      val restRef = firestore.collection("restaurants").document(cleanToken)
      val authEmailRef = restRef.collection("authorized_emails").document(cleanEmail)
      val existingAuth = authEmailRef.get().await()
      val authFields = mutableMapOf<String, Any>(
        "name" to cleanName,
        "role" to cleanRole,
        "status" to "Active",
        "managerUids" to acl.managerUids,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (existingAuth.exists()) {
        authEmailRef.update(authFields).await()
      } else {
        authFields["ownerUid"] = acl.ownerUid
        authFields["restaurantToken"] = cleanToken
        authFields["email"] = cleanEmail
        authFields["createdAt"] = FieldValue.serverTimestamp()
        authEmailRef.set(authFields).await()
      }

      val inviteId = sanitizeInviteId(cleanToken, cleanEmail)
      val inviteRef = firestore.collection("staff_invites").document(inviteId)
      val existingInvite = inviteRef.get().await()
      val inviteFields = mutableMapOf<String, Any>(
        "restaurantName" to restaurantName.trim().ifBlank { "ELVORA Cafe" }.take(120),
        "name" to cleanName,
        "role" to cleanRole,
        "status" to (if (existingInvite.exists() && existingInvite.getString("claimedUid").orEmpty().isNotBlank()) "Active" else "Pending"),
        "managerUids" to acl.managerUids,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (existingInvite.exists()) {
        inviteRef.update(inviteFields).await()
      } else {
        inviteFields["restaurantToken"] = cleanToken
        inviteFields["ownerUid"] = acl.ownerUid
        inviteFields["email"] = cleanEmail
        inviteFields["createdAt"] = FieldValue.serverTimestamp()
        inviteRef.set(inviteFields).await()
      }

      // If member already claimed a UID earlier, update their role on restaurant immediately
      val claimedUid = existingAuth.getString("claimedUid").orEmpty()
      if (claimedUid.isNotBlank()) {
        val nextUids = (acl.memberUids + claimedUid).distinct().take(50)
        val nextRoles = acl.memberRoles.toMutableMap().apply { put(claimedUid, cleanRole) }
        restRef.update(
          mapOf(
            "memberUids" to nextUids,
            "memberRoles" to nextRoles,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "restaurants/$cleanToken/authorized_emails/$cleanEmail")
      Result.failure(e)
    }
  }

  suspend fun revokeStaffEmail(
    restaurantToken: String,
    email: String,
    claimedUid: String
  ): Result<Unit> {
    val callerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Google Sign-In required."))
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val cleanEmail = email.trim().lowercase()
    val firestore = requireFirestore()

    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid)
        ?: return Result.failure(IllegalStateException("Workspace not found in cloud."))
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") {
        return Result.failure(IllegalStateException("Only the Owner or a Manager can revoke team access."))
      }

      val restRef = firestore.collection("restaurants").document(cleanToken)
      val authEmailRef = restRef.collection("authorized_emails").document(cleanEmail)
      if (authEmailRef.get().await().exists()) {
        authEmailRef.update(
          mapOf(
            "status" to "Revoked",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      val inviteId = sanitizeInviteId(cleanToken, cleanEmail)
      val inviteRef = firestore.collection("staff_invites").document(inviteId)
      if (inviteRef.get().await().exists()) {
        inviteRef.update(
          mapOf(
            "status" to "Revoked",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      if (claimedUid.isNotBlank() && claimedUid != acl.ownerUid) {
        val nextUids = acl.memberUids.filter { it != claimedUid }.distinct()
        val nextRoles = acl.memberRoles.toMutableMap().apply { remove(claimedUid) }
        restRef.update(
          mapOf(
            "memberUids" to nextUids,
            "memberRoles" to nextRoles,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "restaurants/$cleanToken/authorized_emails/$cleanEmail")
      Result.failure(e)
    }
  }

  fun observeAuthorizedMembers(restaurantToken: String, uid: String): Flow<List<CloudAuthorizedMember>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("authorized_emails")
      .whereArrayContains("managerUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        snap.documents.mapNotNull { CloudAuthorizedMember.fromSnapshot(it) }
          .sortedBy { it.name.lowercase() }
      }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspaceTables(restaurantToken: String, uid: String): Flow<List<CloudTableRecord>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("tables")
      .whereArrayContains("memberUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudTableRecord.fromSnapshot(it) } }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspacePosOrders(restaurantToken: String, uid: String): Flow<List<CloudPosOrder>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("pos_orders")
      .whereArrayContains("memberUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        snap.documents.mapNotNull { CloudPosOrder.fromSnapshot(it) }
          .sortedByDescending { it.timestampMillis }
      }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspaceInventory(restaurantToken: String, uid: String): Flow<List<CloudInventoryRecord>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("inventory")
      .whereArrayContains("memberUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudInventoryRecord.fromSnapshot(it) } }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspaceStaff(restaurantToken: String, uid: String): Flow<List<CloudStaffRecord>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("staff")
      .whereArrayContains("privilegedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudStaffRecord.fromSnapshot(it) } }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspaceCustomers(restaurantToken: String, uid: String): Flow<List<CloudCustomerRecord>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("customers")
      .whereArrayContains("financeUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudCustomerRecord.fromSnapshot(it) } }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  fun observeWorkspaceTransactions(restaurantToken: String, uid: String): Flow<List<CloudTransactionRecord>> {
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants").document(cleanToken)
      .collection("transactions")
      .whereArrayContains("financeUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        snap.documents.mapNotNull { CloudTransactionRecord.fromSnapshot(it) }
          .sortedByDescending { it.dateMillis }
      }
      .catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
      }
  }

  suspend fun syncWorkspaceEntitiesToCloud(
    restaurantToken: String,
    tables: List<TableEntity>,
    orders: List<OrderEntity>,
    inventory: List<InventoryItemEntity>,
    staff: List<StaffEntity>,
    customers: List<CustomerEntity>,
    transactions: List<TransactionEntity>
  ): Result<CloudMultiDeviceSyncSummary> {
    val callerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Google Sign-In required to sync workspace data."))
    val firestore = requireFirestore()
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)

    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid)
        ?: return Result.failure(IllegalStateException("Workspace '$cleanToken' has not been initialized in Cloud yet."))
      val restRef = firestore.collection("restaurants").document(cleanToken)
      val isManager = acl.callerRole == "Owner" || acl.callerRole == "Manager"
      val isFinance = isManager || acl.callerRole == "Cashier"

      var tCount = 0
      if (isManager) {
        for (tbl in tables) {
          if (upsertTableDocInternal(restRef, acl, tbl)) tCount++
        }
      }

      var oCount = 0
      if (acl.callerRole in listOf("Owner", "Manager", "Cashier", "Waiter")) {
        for (ord in orders.take(100)) {
          if (upsertOrderDocInternal(restRef, acl, ord)) oCount++
        }
      }

      var iCount = 0
      if (isManager) {
        for (inv in inventory) {
          if (upsertInventoryDocInternal(restRef, acl, inv)) iCount++
        }
      }

      var sCount = 0
      if (isManager) {
        for (stf in staff) {
          if (upsertStaffDocInternal(restRef, acl, stf)) sCount++
        }
      }

      var cCount = 0
      var txCount = 0
      if (isFinance) {
        for (cust in customers) {
          if (upsertCustomerDocInternal(restRef, acl, cust)) cCount++
        }
        for (tx in transactions.take(150)) {
          if (upsertTransactionDocInternal(restRef, acl, tx)) txCount++
        }
      }

      Result.success(
        CloudMultiDeviceSyncSummary(
          restaurantToken = cleanToken,
          tablesSynced = tCount,
          ordersSynced = oCount,
          inventorySynced = iCount,
          staffSynced = sCount,
          customersSynced = cCount,
          transactionsSynced = txCount
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "restaurants/$cleanToken")
      Result.failure(e)
    }
  }

  suspend fun upsertTableToCloud(restaurantToken: String, table: TableEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertTableDocInternal(restRef, acl, table)
    }
  }

  suspend fun deleteTableFromCloud(restaurantToken: String, localTableId: Long) {
    if (localTableId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("tables").document("tbl_$localTableId")
        .delete().await()
    }
  }

  suspend fun upsertPosOrderToCloud(restaurantToken: String, order: OrderEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertOrderDocInternal(restRef, acl, order)
    }
  }

  suspend fun deletePosOrderFromCloud(restaurantToken: String, localOrderId: Long) {
    if (localOrderId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("pos_orders").document("pos_$localOrderId")
        .delete().await()
    }
  }

  suspend fun upsertInventoryToCloud(restaurantToken: String, item: InventoryItemEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertInventoryDocInternal(restRef, acl, item)
    }
  }

  suspend fun deleteInventoryFromCloud(restaurantToken: String, localInventoryId: Long) {
    if (localInventoryId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("inventory").document("inv_$localInventoryId")
        .delete().await()
    }
  }

  suspend fun upsertStaffToCloud(restaurantToken: String, staff: StaffEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertStaffDocInternal(restRef, acl, staff)
    }
  }

  suspend fun deleteStaffFromCloud(restaurantToken: String, localStaffId: Long) {
    if (localStaffId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("staff").document("stf_$localStaffId")
        .delete().await()
    }
  }

  suspend fun upsertCustomerToCloud(restaurantToken: String, customer: CustomerEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      if (acl.callerRole !in listOf("Owner", "Manager", "Cashier")) return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertCustomerDocInternal(restRef, acl, customer)
    }
  }

  suspend fun deleteCustomerFromCloud(restaurantToken: String, localCustomerId: Long) {
    if (localCustomerId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("customers").document("cust_$localCustomerId")
        .delete().await()
    }
  }

  suspend fun upsertTransactionToCloud(restaurantToken: String, tx: TransactionEntity) {
    val callerUid = currentOwnerUid() ?: return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return
      if (acl.callerRole !in listOf("Owner", "Manager", "Cashier")) return
      val restRef = firestore.collection("restaurants").document(cleanToken)
      upsertTransactionDocInternal(restRef, acl, tx)
    }
  }

  suspend fun deleteTransactionFromCloud(restaurantToken: String, localTxId: Long) {
    if (localTxId <= 0L || currentOwnerUid() == null) return
    val firestore = firestoreOrNull() ?: return
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    runCatching {
      firestore.collection("restaurants").document(cleanToken)
        .collection("transactions").document("tx_$localTxId")
        .delete().await()
    }
  }

  private suspend fun upsertTableDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    tbl: TableEntity
  ): Boolean {
    if (tbl.id <= 0L) return false
    val docId = "tbl_${tbl.id}"
    val docRef = restRef.collection("tables").document(docId)
    val snap = docRef.get().await()
    val validStatus = tbl.status.takeIf { it in listOf("Available", "Occupied", "Reserved") } ?: "Available"
    val cleanNumber = tbl.tableNumber.trim().ifBlank { "T-${tbl.id}" }.take(40)
    val cleanName = tbl.tableName.trim().ifBlank { "Table $cleanNumber" }.take(80)
    val cleanArea = tbl.area.trim().ifBlank { "Main Hall" }.take(60)

    if (snap.exists()) {
      val updateMap = if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
        mutableMapOf<String, Any>(
          "memberUids" to acl.memberUids,
          "memberEmails" to acl.memberEmails,
          "localTableId" to tbl.id,
          "tableNumber" to cleanNumber,
          "tableName" to cleanName,
          "capacity" to tbl.capacity.coerceIn(1, 50),
          "area" to cleanArea,
          "status" to validStatus,
          "updatedAt" to FieldValue.serverTimestamp()
        ).apply {
          tbl.currentOrderId?.takeIf { it >= 0L }?.let { put("currentOrderId", it) }
        }
      } else {
        mutableMapOf<String, Any>(
          "status" to validStatus,
          "updatedAt" to FieldValue.serverTimestamp()
        ).apply {
          tbl.currentOrderId?.takeIf { it >= 0L }?.let { put("currentOrderId", it) }
        }
      }
      docRef.update(updateMap).await()
    } else if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
      val createMap = mutableMapOf<String, Any>(
        "ownerUid" to acl.ownerUid,
        "restaurantToken" to acl.restaurantToken,
        "memberUids" to acl.memberUids,
        "memberEmails" to acl.memberEmails,
        "localTableId" to tbl.id,
        "tableNumber" to cleanNumber,
        "tableName" to cleanName,
        "capacity" to tbl.capacity.coerceIn(1, 50),
        "area" to cleanArea,
        "status" to validStatus,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      ).apply {
        tbl.currentOrderId?.takeIf { it >= 0L }?.let { put("currentOrderId", it) }
      }
      docRef.set(createMap).await()
    }
    return true
  }

  private suspend fun upsertOrderDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    order: OrderEntity
  ): Boolean {
    if (order.id <= 0L) return false
    val docId = "pos_${order.id}"
    val docRef = restRef.collection("pos_orders").document(docId)
    val snap = docRef.get().await()
    val validType = order.orderType.takeIf { it in listOf("Dine-in", "Takeaway", "Delivery", "Counter") } ?: "Dine-in"
    val validStatus = order.status.takeIf { it in listOf("Active", "KOT", "Ready", "Completed", "Cancelled") } ?: "Active"
    val cleanNumber = order.orderNumber.trim().ifBlank { "ORD-${order.id}" }.take(40)
    val cleanTable = order.tableName.trim().ifBlank { "Counter" }.take(80)
    val cleanItems = order.itemsSummary.trim().ifBlank { "Order Items" }.take(1500)
    val cleanPay = order.paymentMethod.trim().ifBlank { "Cash" }.take(40)

    if (snap.exists()) {
      val updateMap = if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
        mutableMapOf<String, Any>(
          "memberUids" to acl.memberUids,
          "memberEmails" to acl.memberEmails,
          "localOrderId" to order.id,
          "orderType" to validType,
          "tableName" to cleanTable,
          "customerName" to order.customerName.trim().take(100),
          "itemsSummary" to cleanItems,
          "totalAmount" to order.totalAmount.coerceIn(0.0, 10_000_000.0),
          "discount" to order.discount.coerceIn(0.0, 5_000_000.0),
          "tax" to order.tax.coerceIn(0.0, 5_000_000.0),
          "status" to validStatus,
          "paymentMethod" to cleanPay,
          "prepDurationMinutes" to order.prepDurationMinutes.coerceIn(1, 240),
          "delayed" to order.isDelayed,
          "sourceDevice" to "ANDROID",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      } else {
        val currentCloudStatus = snap.getString("status") ?: "Active"
        if (currentCloudStatus in listOf("Completed", "Cancelled")) return false
        mutableMapOf<String, Any>(
          "status" to validStatus,
          "paymentMethod" to cleanPay,
          "delayed" to order.isDelayed,
          "prepDurationMinutes" to order.prepDurationMinutes.coerceIn(1, 240),
          "sourceDevice" to "ANDROID",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      }
      docRef.update(updateMap).await()
    } else if (acl.callerRole in listOf("Owner", "Manager", "Cashier", "Waiter")) {
      val createMap = mutableMapOf<String, Any>(
        "ownerUid" to acl.ownerUid,
        "restaurantToken" to acl.restaurantToken,
        "memberUids" to acl.memberUids,
        "memberEmails" to acl.memberEmails,
        "localOrderId" to order.id,
        "localRestaurantId" to order.restaurantId.coerceAtLeast(1L),
        "orderNumber" to cleanNumber,
        "orderType" to validType,
        "tableName" to cleanTable,
        "customerName" to order.customerName.trim().take(100),
        "itemsSummary" to cleanItems,
        "totalAmount" to order.totalAmount.coerceIn(0.0, 10_000_000.0),
        "discount" to order.discount.coerceIn(0.0, 5_000_000.0),
        "tax" to order.tax.coerceIn(0.0, 5_000_000.0),
        "status" to validStatus,
        "paymentMethod" to cleanPay,
        "timestampMillis" to order.timestamp.coerceAtLeast(0L),
        "startTimeMillis" to order.startTime.coerceAtLeast(0L),
        "prepDurationMinutes" to order.prepDurationMinutes.coerceIn(1, 240),
        "delayed" to order.isDelayed,
        "sourceDevice" to "ANDROID",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      docRef.set(createMap).await()
    }
    return true
  }

  private suspend fun upsertInventoryDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    inv: InventoryItemEntity
  ): Boolean {
    if (inv.id <= 0L) return false
    val docId = "inv_${inv.id}"
    val docRef = restRef.collection("inventory").document(docId)
    val snap = docRef.get().await()

    if (snap.exists()) {
      val updateMap = if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
        mutableMapOf<String, Any>(
          "memberUids" to acl.memberUids,
          "memberEmails" to acl.memberEmails,
          "localInventoryId" to inv.id,
          "itemName" to inv.itemName.trim().ifBlank { "Item" }.take(120),
          "category" to inv.category.trim().ifBlank { "General" }.take(60),
          "currentStock" to inv.currentStock.coerceIn(0, 10_000_000),
          "minStock" to inv.minStock.coerceIn(0, 10_000_000),
          "unit" to inv.unit.trim().ifBlank { "Pieces" }.take(30),
          "unitPrice" to inv.unitPrice.coerceIn(0.0, 10_000_000.0),
          "supplierName" to inv.supplierName.trim().take(120),
          "expiryDate" to inv.expiryDate.trim().take(40),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      } else if (acl.callerRole == "Chef") {
        mutableMapOf<String, Any>(
          "currentStock" to inv.currentStock.coerceIn(0, 10_000_000),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      } else {
        return false
      }
      docRef.update(updateMap).await()
    } else if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
      val createMap = mutableMapOf<String, Any>(
        "ownerUid" to acl.ownerUid,
        "restaurantToken" to acl.restaurantToken,
        "memberUids" to acl.memberUids,
        "memberEmails" to acl.memberEmails,
        "localInventoryId" to inv.id,
        "itemName" to inv.itemName.trim().ifBlank { "Item" }.take(120),
        "category" to inv.category.trim().ifBlank { "General" }.take(60),
        "currentStock" to inv.currentStock.coerceIn(0, 10_000_000),
        "minStock" to inv.minStock.coerceIn(0, 10_000_000),
        "unit" to inv.unit.trim().ifBlank { "Pieces" }.take(30),
        "unitPrice" to inv.unitPrice.coerceIn(0.0, 10_000_000.0),
        "supplierName" to inv.supplierName.trim().take(120),
        "expiryDate" to inv.expiryDate.trim().take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      docRef.set(createMap).await()
    }
    return true
  }

  private suspend fun upsertStaffDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    staff: StaffEntity
  ): Boolean {
    if (staff.id <= 0L) return false
    if (acl.callerRole != "Owner" && acl.callerRole != "Manager") return false
    val docId = "stf_${staff.id}"
    val docRef = restRef.collection("staff").document(docId)
    val snap = docRef.get().await()
    val validStatus = staff.status.takeIf { it in listOf("Active", "On Leave", "Inactive") } ?: "Active"
    val cleanRole = staff.role.trim().ifBlank { "Waiter" }.take(40)

    val mutableFields = mutableMapOf<String, Any>(
      "privilegedUids" to acl.privilegedUids,
      "privilegedEmails" to acl.privilegedEmails,
      "localStaffId" to staff.id,
      "name" to staff.name.trim().ifBlank { "Staff" }.take(100),
      "role" to cleanRole,
      "phone" to staff.phone.trim().take(30),
      "email" to staff.email.trim().take(120),
      "status" to validStatus,
      "salary" to staff.salary.coerceIn(0.0, 100_000_000.0),
      "attendance" to staff.attendance.trim().ifBlank { "Present" }.take(40),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    if (snap.exists()) {
      docRef.update(mutableFields).await()
    } else {
      mutableFields["ownerUid"] = acl.ownerUid
      mutableFields["restaurantToken"] = acl.restaurantToken
      mutableFields["createdAt"] = FieldValue.serverTimestamp()
      docRef.set(mutableFields).await()
    }
    return true
  }

  private suspend fun upsertCustomerDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    cust: CustomerEntity
  ): Boolean {
    if (cust.id <= 0L) return false
    if (acl.callerRole !in listOf("Owner", "Manager", "Cashier")) return false
    val docId = "cust_${cust.id}"
    val docRef = restRef.collection("customers").document(docId)
    val snap = docRef.get().await()

    if (snap.exists()) {
      val updateMap = mutableMapOf<String, Any>(
        "name" to cust.name.trim().ifBlank { "Guest" }.take(100),
        "phone" to cust.phone.trim().take(30),
        "email" to cust.email.trim().take(120),
        "address" to cust.address.trim().take(200),
        "totalSpending" to cust.totalSpending.coerceIn(0.0, 100_000_000.0),
        "visitsCount" to cust.visitsCount.coerceIn(0, 1_000_000),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (acl.callerRole == "Owner" || acl.callerRole == "Manager") {
        updateMap["financeUids"] = acl.financeUids
        updateMap["financeEmails"] = acl.financeEmails
        updateMap["localCustomerId"] = cust.id
      }
      docRef.update(updateMap).await()
    } else {
      val createMap = mutableMapOf<String, Any>(
        "ownerUid" to acl.ownerUid,
        "restaurantToken" to acl.restaurantToken,
        "financeUids" to acl.financeUids,
        "financeEmails" to acl.financeEmails,
        "localCustomerId" to cust.id,
        "name" to cust.name.trim().ifBlank { "Guest" }.take(100),
        "phone" to cust.phone.trim().take(30),
        "email" to cust.email.trim().take(120),
        "address" to cust.address.trim().take(200),
        "totalSpending" to cust.totalSpending.coerceIn(0.0, 100_000_000.0),
        "visitsCount" to cust.visitsCount.coerceIn(0, 1_000_000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      docRef.set(createMap).await()
    }
    return true
  }

  private suspend fun upsertTransactionDocInternal(
    restRef: com.google.firebase.firestore.DocumentReference,
    acl: WorkspaceAcl,
    tx: TransactionEntity
  ): Boolean {
    if (tx.id <= 0L) return false
    if (acl.callerRole !in listOf("Owner", "Manager", "Cashier")) return false
    val docId = "tx_${tx.id}"
    val docRef = restRef.collection("transactions").document(docId)
    val snap = docRef.get().await()
    val validType = tx.type.takeIf { it in listOf("Income", "Expense", "Purchase", "Sale") } ?: "Sale"
    val cleanTitle = tx.title.trim().ifBlank { validType }.take(160)
    val cleanPay = tx.paymentMethod.trim().ifBlank { "Cash" }.take(40)

    if (snap.exists()) {
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") return false
      docRef.update(
        mapOf(
          "financeUids" to acl.financeUids,
          "financeEmails" to acl.financeEmails,
          "localTxId" to tx.id,
          "type" to validType,
          "title" to cleanTitle,
          "amount" to tx.amount.coerceIn(0.0, 100_000_000.0),
          "paymentMethod" to cleanPay,
          "dateMillis" to tx.date.coerceAtLeast(0L),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    } else {
      docRef.set(
        mapOf(
          "ownerUid" to acl.ownerUid,
          "restaurantToken" to acl.restaurantToken,
          "financeUids" to acl.financeUids,
          "financeEmails" to acl.financeEmails,
          "localTxId" to tx.id,
          "type" to validType,
          "title" to cleanTitle,
          "amount" to tx.amount.coerceIn(0.0, 100_000_000.0),
          "paymentMethod" to cleanPay,
          "dateMillis" to tx.date.coerceAtLeast(0L),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }
    return true
  }

  // =========================================================================
  // DIGITAL QR MENU, TABLE QR CODES, SCAN ANALYTICS & CUSTOMER ORDERS SYNC
  // =========================================================================

  suspend fun updateRestaurantMenuPublished(
    restaurantToken: String,
    menuPublished: Boolean
  ): Result<Unit> {
    val callerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first."))
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val firestore = firestoreOrNull() ?: return Result.failure(IllegalStateException("Firestore unavailable."))
    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid)
        ?: return Result.failure(IllegalStateException("Restaurant workspace not synced yet."))
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") {
        return Result.failure(IllegalStateException("Only Owner or Manager can publish/unpublish the digital menu."))
      }
      firestore.collection("restaurants").document(cleanToken).update(
        mapOf(
          "menuPublished" to menuPublished,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "restaurants/$cleanToken")
      Result.failure(e)
    }
  }

  suspend fun upsertQrCodeToCloud(
    restaurantToken: String,
    qr: QrCodeEntity
  ): Result<Unit> {
    val callerUid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first to sync table QR codes."))
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val validatedUrl = QrUrlValidator.validatePublicMenuBaseUrl(
      qr.targetUrl.substringBefore("/menu").substringBefore("?")
    )
    if (validatedUrl.isFailure || !qr.targetUrl.startsWith("https://")) {
      return Result.failure(
        validatedUrl.exceptionOrNull()
          ?: IllegalArgumentException("QR targetUrl must be a public https:// URL.")
      )
    }
    val firestore = requireFirestore()
    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid)
        ?: return Result.failure(IllegalStateException("Sync restaurant catalog first before pushing QRs."))
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") {
        return Result.failure(IllegalStateException("Only Owner or Manager can create/update cloud QR codes."))
      }
      val qrRef = firestore.collection("restaurants").document(cleanToken)
        .collection("qr_codes").document(qr.qrToken)
      val snap = qrRef.get().await()
      val mutableFields = mutableMapOf<String, Any>(
        "memberUids" to acl.memberUids,
        "qrType" to if (qr.qrType == "RESTAURANT_MENU") "RESTAURANT_MENU" else "TABLE",
        "localTableId" to qr.tableId.coerceAtLeast(0L),
        "tableNumber" to qr.tableNumber.trim().take(40),
        "tableName" to qr.tableName.trim().ifBlank { "Restaurant Menu" }.take(80),
        "area" to qr.area.trim().take(60),
        "targetUrl" to qr.targetUrl.trim().take(500),
        "active" to qr.isActive,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (snap.exists()) {
        qrRef.update(mutableFields).await()
      } else {
        mutableFields["qrToken"] = qr.qrToken
        mutableFields["ownerUid"] = acl.ownerUid
        mutableFields["restaurantToken"] = cleanToken
        mutableFields["createdAt"] = FieldValue.serverTimestamp()
        qrRef.set(mutableFields).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "restaurants/$cleanToken/qr_codes/${qr.qrToken}")
      Result.failure(e)
    }
  }

  suspend fun deleteQrCodeFromCloud(restaurantToken: String, qrToken: String): Result<Unit> {
    val callerUid = currentOwnerUid() ?: return Result.success(Unit)
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    val firestore = firestoreOrNull() ?: return Result.success(Unit)
    return try {
      val acl = resolveWorkspaceAcl(firestore, cleanToken, callerUid) ?: return Result.success(Unit)
      if (acl.callerRole != "Owner" && acl.callerRole != "Manager") return Result.success(Unit)
      firestore.collection("restaurants").document(cleanToken)
        .collection("qr_codes").document(qrToken).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun observeWorkspaceQrCodes(restaurantToken: String, memberUid: String?): Flow<List<CloudQrCodeRecord>> {
    val uid = memberUid ?: currentOwnerUid() ?: return flowOf(emptyList())
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants")
      .document(cleanToken)
      .collection("qr_codes")
      .whereArrayContains("memberUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudQrCodeRecord.fromSnapshot(it) } }
      .catch { err ->
        FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, "restaurants/$cleanToken/qr_codes")
        emit(emptyList())
      }
  }

  fun observeQrScansForRestaurant(restaurantToken: String, memberUid: String?): Flow<List<CloudQrScanRecord>> {
    val uid = memberUid ?: currentOwnerUid() ?: return flowOf(emptyList())
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return firestore.collection("restaurants")
      .document(cleanToken)
      .collection("qr_scans")
      .whereArrayContains("memberUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudQrScanRecord.fromSnapshot(it) } }
      .catch { err ->
        FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, "restaurants/$cleanToken/qr_scans")
        emit(emptyList())
      }
  }

  fun observeCustomerOrdersForWorkspace(uid: String?): Flow<List<CloudCustomerOrder>> {
    val activeUid = uid ?: currentOwnerUid() ?: return flowOf(emptyList())
    val firestore = firestoreOrNull() ?: return flowOf(emptyList())
    val ownerFlow = firestore.collection("customer_orders")
      .whereEqualTo("ownerUid", activeUid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudCustomerOrder.fromSnapshot(it) } }
      .catch { err ->
        FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, "customer_orders")
        emit(emptyList())
      }

    val memberFlow = firestore.collection("customer_orders")
      .whereArrayContains("memberUids", activeUid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.documents.mapNotNull { CloudCustomerOrder.fromSnapshot(it) } }
      .catch { err ->
        FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, "customer_orders")
        emit(emptyList())
      }

    return combine(ownerFlow, memberFlow) { ownerList, memberList ->
      (ownerList + memberList)
        .associateBy { it.id }
        .values
        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }
  }

  suspend fun submitCustomerOrderToCloud(
    restaurantToken: String,
    localRestaurantId: Long,
    qrId: String,
    idempotencyKey: String,
    orderNumber: String,
    tableNumber: String,
    tableName: String,
    orderType: String,
    customerName: String,
    customerPhone: String,
    specialInstructions: String,
    itemsSummary: String,
    itemsLines: List<String>,
    itemsDetails: List<Map<String, Any>>,
    subtotal: Double,
    discount: Double,
    tax: Double,
    grandTotal: Double,
    paymentMethod: String,
    source: String = "ANDROID_PREVIEW"
  ): Result<CloudCustomerOrder> {
    val firestore = requireFirestore()
    val cleanToken = QrUrlValidator.sanitizeToken(restaurantToken)
    return try {
      val restSnap = firestore.collection("restaurants").document(cleanToken).get().await()
      if (!restSnap.exists()) {
        return Result.failure(IllegalStateException("Restaurant '$cleanToken' is not synced to cloud yet."))
      }
      val ownerUid = restSnap.getString("ownerUid")
        ?: return Result.failure(IllegalStateException("Missing restaurant ownerUid."))
      val memberUids = (restSnap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }
        ?.takeIf { it.isNotEmpty() } ?: listOf(ownerUid)

      val cleanKey = idempotencyKey.trim().ifBlank { "idem_${System.currentTimeMillis()}_${(1000..9999).random()}" }
      val deterministicId = "ord_" + sha256Hex(cleanKey).take(26)
      val orderRef = firestore.collection("customer_orders").document(deterministicId)
      val existing = runCatching { orderRef.get().await() }.getOrNull()
      if (existing != null && existing.exists()) {
        CloudCustomerOrder.fromSnapshot(existing)?.let { return Result.success(it) }
      }

      val payload = mutableMapOf<String, Any>(
        "orderNumber" to orderNumber.trim().take(40),
        "restaurantToken" to cleanToken,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.take(50),
        "localRestaurantId" to localRestaurantId.coerceAtLeast(1L),
        "qrId" to qrId.trim().ifBlank { "DIRECT_MENU" }.take(128),
        "idempotencyKey" to cleanKey.take(128),
        "tableNumber" to tableNumber.trim().take(40),
        "tableName" to tableName.trim().ifBlank { "Walk-in" }.take(80),
        "orderType" to if (orderType == "Takeaway") "Takeaway" else "Dine-in",
        "customerName" to customerName.trim().ifBlank { "Guest" }.take(80),
        "customerPhone" to customerPhone.trim().take(30),
        "specialInstructions" to specialInstructions.trim().take(300),
        "itemsSummary" to itemsSummary.trim().ifBlank { "Order" }.take(1000),
        "itemsLines" to itemsLines.take(50).ifEmpty { listOf("Order Item") },
        "subtotal" to subtotal.coerceAtLeast(0.0),
        "discount" to discount.coerceAtLeast(0.0),
        "tax" to tax.coerceAtLeast(0.0),
        "grandTotal" to grandTotal.coerceAtLeast(1.0),
        "status" to "Pending",
        "paymentMethod" to paymentMethod.trim().ifBlank { "Pay at Counter" }.take(40),
        "source" to source.trim().take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (itemsDetails.isNotEmpty()) {
        payload["itemsDetails"] = itemsDetails.take(50)
      }
      orderRef.set(payload).await()
      val savedSnap = orderRef.get().await()
      val created = CloudCustomerOrder.fromSnapshot(savedSnap)
        ?: CloudCustomerOrder(
          id = deterministicId,
          orderNumber = orderNumber,
          restaurantToken = cleanToken,
          ownerUid = ownerUid,
          localRestaurantId = localRestaurantId,
          qrId = qrId,
          idempotencyKey = cleanKey,
          tableNumber = tableNumber,
          tableName = tableName,
          orderType = orderType,
          customerName = customerName,
          itemsSummary = itemsSummary,
          itemsLines = itemsLines,
          subtotal = subtotal,
          discount = discount,
          tax = tax,
          grandTotal = grandTotal,
          status = "Pending",
          paymentMethod = paymentMethod,
          source = source
        )
      Result.success(created)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "customer_orders")
      Result.failure(e)
    }
  }

  suspend fun updateCustomerOrderStatus(
    cloudOrderId: String,
    newStatus: String,
    rejectionReason: String = "",
    prepMinutes: Int = 12
  ): Result<Unit> {
    val uid = currentOwnerUid()
      ?: return Result.failure(IllegalStateException("Connect Google Sign-In first."))
    val firestore = firestoreOrNull() ?: return Result.failure(IllegalStateException("Firestore unavailable."))
    return try {
      val validStatus = newStatus.takeIf {
        it in listOf("Pending", "Accepted", "Preparing", "Ready", "Completed", "Rejected", "Cancelled")
      } ?: "Accepted"
      val updates = mutableMapOf<String, Any>(
        "status" to validStatus,
        "prepMinutes" to prepMinutes.coerceIn(1, 240),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (rejectionReason.isNotBlank()) {
        updates["rejectionReason"] = rejectionReason.trim().take(200)
      }
      firestore.collection("customer_orders").document(cloudOrderId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "customer_orders/$cloudOrderId ($uid)")
      Result.failure(e)
    }
  }

  private fun sha256Hex(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }
}
