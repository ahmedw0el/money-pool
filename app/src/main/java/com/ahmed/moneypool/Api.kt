package com.ahmed.moneypool

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class PoolApi {
    private val client = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private var accessToken: String? = null
    private var isAdmin = false

    private val base: String get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anon: String get() = BuildConfig.SUPABASE_ANON_KEY

    fun configured() = base.startsWith("https://") && anon.isNotBlank()
    fun adminMode() = isAdmin
    fun tokenPresent() = accessToken != null

    private fun request(path: String, method: String = "GET", body: String? = null, prefer: String? = null): String {
        if (!configured()) throw IOException("Add your Supabase URL and anon key in app/build.gradle.kts first.")
        val builder = Request.Builder().url("$base$path")
            .header("apikey", anon)
            .header("Authorization", "Bearer ${accessToken ?: anon}")
        if (prefer != null) builder.header("Prefer", prefer)
        val reqBody = body?.toRequestBody(jsonType)
        when (method) {
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonType))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonType))
            "DELETE" -> builder.delete(reqBody)
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = try { JSONObject(text).optString("message", text) } catch (_: Exception) { text }
                throw IOException(detail.ifBlank { "Request failed (${response.code})" })
            }
            return text
        }
    }

    fun adminLogin(email: String, password: String) {
        val result = request("/auth/v1/token?grant_type=password", "POST", JSONObject().put("email", email).put("password", password).toString())
        accessToken = JSONObject(result).getString("access_token")
        isAdmin = true
    }

    fun memberSignIn() {
        val result = request("/auth/v1/signup", "POST", JSONObject().put("data", JSONObject().put("member", true)).toString())
        val obj = JSONObject(result)
        accessToken = obj.optString("access_token").takeIf { it.isNotBlank() }
            ?: throw IOException("Could not create member session. Enable Anonymous Sign-ins in Supabase Authentication settings.")
        isAdmin = false
    }

    fun logout() { accessToken = null; isAdmin = false }

    fun redeemCode(code: String, memberName: String) {
        rpc("redeem_group_code", JSONObject().put("p_code", code.trim()).put("p_member_name", memberName.trim()))
    }

    fun myGroups(): JSONArray = JSONArray(request("/rest/v1/group_access?select=group_id,groups(id,name,contribution_amount,currency,member_count)", "GET"))
    fun adminGroups(): JSONArray = JSONArray(request("/rest/v1/groups?select=id,name,contribution_amount,currency,member_count&order=created_at.desc", "GET"))

    fun createGroup(name: String, contribution: Int): JSONObject {
        val result = request("/rest/v1/rpc/create_group", "POST", JSONObject().put("p_name", name).put("p_contribution_amount", contribution).toString())
        val arr = JSONArray(result)
        if (arr.length() == 0) throw IOException("Group was not created")
        return arr.getJSONObject(0)
    }

    fun groupDetails(groupId: String): JSONObject {
        val arr = JSONArray(request("/rest/v1/group_dashboard?group_id=eq.$groupId", "GET"))
        if (arr.length() == 0) throw IOException("Group not found or you do not have access")
        return arr.getJSONObject(0)
    }

    fun members(groupId: String): JSONArray = JSONArray(request("/rest/v1/member_status?group_id=eq.$groupId&select=member_no,member_name,is_paid,paid_at&order=member_no", "GET"))
    fun cycles(groupId: String): JSONArray = JSONArray(request("/rest/v1/pool_cycles?group_id=eq.$groupId&select=id,cycle_number,recipient_member_no,status,created_at&order=cycle_number.desc&limit=1", "GET"))

    fun confirmPayment(groupId: String, memberNo: Int) {
        rpc("confirm_payment", JSONObject().put("p_group_id", groupId).put("p_member_no", memberNo))
    }
    fun completePayout(groupId: String) { rpc("complete_payout", JSONObject().put("p_group_id", groupId)) }
    fun startNextCycle(groupId: String) { rpc("start_next_cycle", JSONObject().put("p_group_id", groupId)) }

    private fun rpc(name: String, body: JSONObject): String = request("/rest/v1/rpc/$name", "POST", body.toString())
}
