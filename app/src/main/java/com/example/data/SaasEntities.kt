package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tenant_users")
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

@Entity(tableName = "restaurant_tenants")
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
  val googleMapsUrl: String = ""
)
