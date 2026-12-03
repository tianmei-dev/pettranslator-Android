package com.example.pettranslator.data.membership

fun interface MembershipStatusRepository {
    suspend fun fetchMyMembership(): MembershipQueryResult
}
