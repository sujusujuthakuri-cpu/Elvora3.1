package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SaasDao {
  @Query("SELECT * FROM tenant_users WHERE email = :email LIMIT 1")
  suspend fun getUserByEmail(email: String): TenantUserEntity?

  @Query("SELECT * FROM tenant_users WHERE phone = :phone LIMIT 1")
  suspend fun getUserByPhone(phone: String): TenantUserEntity?

  @Query("SELECT * FROM tenant_users WHERE id = :id LIMIT 1")
  suspend fun getUserById(id: Long): TenantUserEntity?

  @Query("SELECT * FROM tenant_users WHERE email = :input OR phone = :input LIMIT 1")
  suspend fun getUserByEmailOrPhone(input: String): TenantUserEntity?

  @Query("SELECT * FROM tenant_users")
  fun getAllUsers(): Flow<List<TenantUserEntity>>

  @Query("SELECT * FROM tenant_users")
  suspend fun getAllUsersOnce(): List<TenantUserEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertUser(user: TenantUserEntity): Long

  @Update
  suspend fun updateUser(user: TenantUserEntity)

  @Query("SELECT * FROM restaurant_tenants WHERE ownerId = :ownerId")
  fun getRestaurantsForUser(ownerId: Long): Flow<List<RestaurantTenantEntity>>

  @Query("SELECT * FROM restaurant_tenants")
  fun getAllRestaurants(): Flow<List<RestaurantTenantEntity>>

  @Query("SELECT * FROM restaurant_tenants WHERE ownerId = :ownerId LIMIT 1")
  suspend fun getRestaurantForOwner(ownerId: Long): RestaurantTenantEntity?

  @Query("SELECT * FROM restaurant_tenants ORDER BY id ASC LIMIT 1")
  suspend fun getFirstRestaurant(): RestaurantTenantEntity?

  @Query("SELECT * FROM restaurant_tenants WHERE id = :id LIMIT 1")
  suspend fun getRestaurantById(id: Long): RestaurantTenantEntity?

  @Query("SELECT * FROM restaurant_tenants WHERE restaurantToken = :token LIMIT 1")
  suspend fun getRestaurantByToken(token: String): RestaurantTenantEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRestaurant(restaurant: RestaurantTenantEntity): Long

  @Update
  suspend fun updateRestaurant(restaurant: RestaurantTenantEntity)
}
