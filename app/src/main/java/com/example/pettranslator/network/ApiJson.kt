package com.example.pettranslator.network

import org.json.JSONArray
import org.json.JSONObject

/** Minimal envelope parser matching Aurora `{ code, message, data }` responses. */
object ApiJson {
    fun requireSuccessData(body: String): Any? {
        val root = JSONObject(body)
        val code = root.getInt("code")
        if (code != 0) {
            val message = root.optString("message").ifBlank { "请求失败($code)" }
            throw ApiException(code, message)
        }
        return if (root.isNull("data")) null else root.get("data")
    }

    fun asObjectArray(data: Any?): List<JSONObject> {
        val array = data as? JSONArray
            ?: throw ApiException(-1, "响应 data 不是数组")
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                add(array.getJSONObject(i))
            }
        }
    }
}

class ApiException(
    val code: Int,
    override val message: String,
) : Exception(message)
