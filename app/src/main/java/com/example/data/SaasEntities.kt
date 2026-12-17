package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "tenant_users",
  indices = [
    Index(name = "idx_users_email", value = ["email"]),
    Index(name = "idx_users_phone", value = ["phone"])
  ]
)
data class TenantUserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val fullName: String,
  val email: String,
  val phone: String,
  val country: String = "Nepal",
  val passwordHash: String,
  val isVerified: Boolean = false,
  val isSuperAdmin: Boolean = false
)

@Entity(
  tableName = "restaurant_tenants",
  indices = [
    Index(name = "idx_tenants_owner", value = ["ownerId"]),
    Index(name = "idx_tenants_token", value = ["restaurantToken"]),
    Index(name = "idx_tenants_status", value = ["subscriptionStatus"])
  ]
)
data class RestaurantTenantEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val ownerId: Long,
  val restaurantName: String,
  val restaurantType: String, // Cafe, Restaurant, Bakery, etc.
  val phone: String,
  val email: String,
  val country: String = "Nepal",
  val city: String = "Kathmandu",
  val address: String,
  val currency: String = "NPR (Rs.)",
  val timeZone: String = "Asia/Kathmandu",
  val subscriptionPlan: String = "Free Trial", // Free Trial, Standard, Professional, Enterprise
  val subscriptionStatus: String = "Active", // Active, Expired, Suspended
  val restaurantToken: String = "",
  val coverImageUrl: String = "res:img_restaurant_cover",
  val latitude: Double = 27.7116,
  val longitude: Double = 85.3156,
  val googleMapsUrl: String = "",
  val menuPublished: Boolean = true,
  val tagline: String = "",
  val logoUrl: String = ""
)
