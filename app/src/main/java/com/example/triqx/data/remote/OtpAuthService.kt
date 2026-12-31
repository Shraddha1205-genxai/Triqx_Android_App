package com.example.triqx.data.remote

import com.example.triqx.data.local.UserProfile

/**
 * Result data holder for OTP verification.
 */
data class VerifyOtpResult(
    val userProfile: UserProfile,
    val accessToken: String,
    val refreshToken: String
)

/**
 * Exception thrown when a refresh token is rejected as invalid, expired, or revoked by the server.
 */
class InvalidRefreshTokenException(message: String = "Invalid or revoked refresh token") : Exception(message)

/**
 * Interface defining OTP authentication and user profile service contract.
 */
interface OtpAuthService {
    suspend fun sendOtp(phoneNumber: String): Result<String>
    suspend fun verifyOtp(phoneNumber: String, otpCode: String): Result<VerifyOtpResult>
    suspend fun resendOtp(phoneNumber: String): Result<String>
    suspend fun updateProfile(accessToken: String?, profile: UserProfile): Result<UserProfile>
    suspend fun logout(accessToken: String?, refreshToken: String?): Result<Unit>
    suspend fun refreshToken(refreshToken: String): Result<Pair<String, String>>
}
