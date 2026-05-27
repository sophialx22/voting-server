package com.example.models
import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(val success: Boolean, val message: String? = null, val token: String? = null)

@Serializable
data class PollResponse(
    val id: Int,
    val title: String,
    val description: String,
    val createdAt: Long,
    val createdBy: String,
    val isActive: Boolean,
    val options: List<OptionResponse>
)

@Serializable
data class OptionResponse(
    val id: Int,
    val text: String,
    val votesCount: Int = 0
)

@Serializable
data class CreatePollRequest(val title: String, val description: String, val options: List<String>)

@Serializable
data class VoteRequest(val pollId: Int, val optionId: Int)

@Serializable
data class VoteResponse(val success: Boolean, val message: String? = null)

@Serializable
data class PollResultResponse(
    val pollId: Int,
    val title: String,
    val totalVotes: Int,
    val options: List<OptionResultResponse>
)

@Serializable
data class OptionResultResponse(
    val optionId: Int,
    val text: String,
    val votes: Int,
    val percentage: Double
)