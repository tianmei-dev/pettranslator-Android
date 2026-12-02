package com.example.pettranslator.data.membership

fun interface MembershipPlansRepository {
    suspend fun fetchPlans(): Result<List<MembershipPlan>>
}
