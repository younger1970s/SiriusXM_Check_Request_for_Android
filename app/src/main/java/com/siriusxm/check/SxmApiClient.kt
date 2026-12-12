package com.siriusxm.check

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class SubscriptionResult(
    val radioId: String,
    val isActive: Boolean,
    val planName: String,
    val endDate: String,
    val market: String,
    val rawDetails: String
)

object SxmApiClient {
    private const val TAG = "SxmApiClient"
    private val REGIONS = listOf("com", "ca")
    private val REGION_NAMES = mapOf("com" to "United States", "ca" to "Canada")

    private fun extractProperty(obj: JsonObject, keys: List<String>): String? {
        for (key in keys) {
            if (obj.has(key) && !obj.get(key).isJsonNull) {
                val str = obj.get(key).asString
                if (str.isNotBlank()) return str
            }
        }
        return null
    }

    private fun findSubscriptionObjects(element: JsonElement): List<JsonObject> {
        val results = mutableListOf<JsonObject>()
        when {
            element.isJsonObject -> {
                val obj = element.asJsonObject
                val hasPlan = listOf("packageDescription", "description", "displayName", "planName", "packageName", "package", "plan", "subscriptionName", "name", "tier", "packageCode")
                    .any { obj.has(it) && !obj.get(it).isJsonNull }
                val hasDate = listOf("endDate", "expirationDate", "termEndDate", "expiryDate", "validUntil", "dtEnd", "expiration")
                    .any { obj.has(it) && !obj.get(it).isJsonNull }
                val hasStatus = listOf("status", "subStatus", "subscriptionStatus", "accountStatus", "state", "active")
                    .any { obj.has(it) && !obj.get(it).isJsonNull }

                if (hasPlan || hasDate || hasStatus) {
                    results.add(obj)
                }

                for ((_, child) in obj.entrySet()) {
                    if (child.isJsonObject || child.isJsonArray) {
                        results.addAll(findSubscriptionObjects(child))
                    }
                }
            }
            element.isJsonArray -> {
                for (item in element.asJsonArray) {
                    results.addAll(findSubscriptionObjects(item))
                }
            }
        }
        return results.distinct()
    }

    private fun extractPlanNameFromRaw(raw: String): String {
        val patterns = listOf(
            Regex("(?i)\"(?:packageDescription|description|displayName|marketingName|planDescription)\"\\s*:\\s*\"([^\"]+)\""),
            Regex("(?i)(OEM\\s+Trial[^\"\\r\\n,}]*)"),
            Regex("(?i)(Platinum[^\"\\r\\n,}]*)"),
            Regex("(?i)(Music\\s+[^\"\\r\\n,}]*)"),
            Regex("(?i)(All\\s+Access[^\"\\r\\n,}]*)"),
            Regex("(?i)(Select\\s+[^\"\\r\\n,}]*)"),
            Regex("(?i)\"(?:planName|packageName|subscriptionName|package|plan|tier|name)\"\\s*:\\s*\"([^\"]+)\"")
        )
        for (pattern in patterns) {
            val match = pattern.find(raw)
            if (match != null && match.groupValues.size > 1) {
                val found = match.groupValues[1].trim()
                if (found.isNotBlank() && !found.equals("ACTIVE", true) && !found.equals("SUCCESS", true) && !found.equals("OK", true)) {
                    return found
                }
            }
        }
        return "SiriusXM Plan"
    }

    private fun extractEndDateFromRaw(raw: String): String {
        val patterns = listOf(
            Regex("(?i)\"(?:endDate|expirationDate|termEndDate|expiryDate|validUntil|dtEnd|expiration)\"\\s*:\\s*\"([^\"]+)\""),
            Regex("\\b(20\\d{2}-\\d{2}-\\d{2})\\b"),
            Regex("\\b(\\d{2}/\\d{2}/20\\d{2})\\b")
        )
        for (pattern in patterns) {
            val match = pattern.find(raw)
            if (match != null && match.groupValues.size > 1) {
                val found = match.groupValues[1].trim()
                if (found.isNotBlank() && !found.equals("Active", true) && !found.equals("Unknown", true)) {
                    return found
                }
            }
        }
        return "Unknown"
    }

    private fun getBestPlanName(subObj: JsonObject, responseStr: String): String {
        val descriptiveKeys = listOf("packageDescription", "description", "displayName", "marketingName", "planDescription", "planName")
        for (key in descriptiveKeys) {
            if (subObj.has(key) && !subObj.get(key).isJsonNull) {
                val valStr = subObj.get(key).asString.trim()
                if (valStr.isNotBlank() && valStr.contains(" ") && !valStr.startsWith("SXM_", ignoreCase = true)) {
                    return valStr
                }
            }
        }

        val rawDescriptive = extractPlanNameFromRaw(responseStr)
        if (rawDescriptive != "SiriusXM Plan" && !rawDescriptive.startsWith("SXM_", ignoreCase = true) && rawDescriptive.contains(" ")) {
            return rawDescriptive
        }

        val fallbackKeys = listOf("packageDescription", "description", "displayName", "planName", "packageName", "package", "plan", "subscriptionName", "name", "tier", "packageCode")
        for (key in fallbackKeys) {
            if (subObj.has(key) && !subObj.get(key).isJsonNull) {
                val valStr = subObj.get(key).asString.trim()
                if (valStr.isNotBlank()) return valStr
            }
        }

        return rawDescriptive
    }

    suspend fun checkSubscription(radioId: String, verbose: Boolean, logCallback: (String) -> Unit): SubscriptionResult = withContext(Dispatchers.IO) {
        val cleanId = radioId.trim().uppercase()
        logCallback("[$cleanId] Starting subscription check across markets...")

        var latestResult: SubscriptionResult? = null

        for (region in REGIONS) {
            val urlString = "https://care.siriusxm.$region/services/account/registration/non-pii"
            if (verbose) {
                logCallback("[$cleanId] Querying endpoint: $urlString")
            }

            try {
                val url = URL(urlString)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Origin", "https://care.siriusxm.$region")
                    setRequestProperty("Referer", "https://care.siriusxm.$region/")
                    doOutput = true
                    connectTimeout = 12000
                    readTimeout = 12000
                }

                val payload = JsonObject().apply {
                    addProperty("radioId", cleanId)
                }.toString()

                OutputStreamWriter(connection.outputStream, "UTF-8").use { it.write(payload) }

                val responseCode = connection.responseCode
                if (verbose) {
                    logCallback("[$cleanId] Response code from $region: $responseCode")
                }

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val responseStream = BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                    val responseStr = responseStream.use { it.readText() }
                    if (verbose) {
                        logCallback("[$cleanId] Response body ($region): ${responseStr.take(300)}...")
                    }

                    val jsonElement = JsonParser.parseString(responseStr)
                    val subObjects = findSubscriptionObjects(jsonElement)

                    if (subObjects.isNotEmpty()) {
                        for (subObj in subObjects) {
                            val planName = getBestPlanName(subObj, responseStr)

                            val rawDate = extractProperty(subObj, listOf("endDate", "expirationDate", "termEndDate", "expiryDate", "validUntil", "dtEnd", "expiration"))
                            val endDate = rawDate ?: extractEndDateFromRaw(responseStr)

                            val status = extractProperty(subObj, listOf("status", "subStatus", "subscriptionStatus", "accountStatus", "state", "active")) ?: "ACTIVE"

                            val activeKeywords = listOf("ACTIVE", "DEMO", "TRIAL", "VALID", "CURRENT", "SUBSCRIBED", "ACTIVE_TRIAL", "IN_SERVICE")
                            val isActive = status.uppercase() in activeKeywords || endDate != "Unknown"

                            val result = SubscriptionResult(
                                radioId = cleanId,
                                isActive = isActive,
                                planName = planName,
                                endDate = endDate,
                                market = REGION_NAMES[region] ?: region,
                                rawDetails = responseStr
                            )

                            if (isActive) {
                                logCallback("[$cleanId] Found active subscription in ${REGION_NAMES[region]}! Plan: $planName, Ends: $endDate")
                                return@withContext result
                            } else if (latestResult == null) {
                                latestResult = result
                            }
                        }
                    } else {
                        // Fallback check if raw response string indicates active subscription
                        if (responseStr.contains("\"status\":\"ACTIVE\"", ignoreCase = true) || responseStr.contains("\"ACTIVE\"", ignoreCase = true)) {
                            val planName = extractPlanNameFromRaw(responseStr)
                            val endDate = extractEndDateFromRaw(responseStr)

                            val result = SubscriptionResult(
                                radioId = cleanId,
                                isActive = true,
                                planName = planName,
                                endDate = endDate,
                                market = REGION_NAMES[region] ?: region,
                                rawDetails = responseStr
                            )
                            logCallback("[$cleanId] Found active subscription in ${REGION_NAMES[region]}! Plan: $planName, Ends: $endDate")
                            return@withContext result
                        }

                        if (verbose) {
                            logCallback("[$cleanId] No subscription details found in response for $region.")
                        }
                    }
                } else {
                    val errStream = connection.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }
                    if (verbose) {
                        logCallback("[$cleanId] Error response from $region: $errStream")
                    }
                }
            } catch (e: Exception) {
                if (verbose) {
                    logCallback("[$cleanId] Exception querying $region: ${e.message}")
                }
            }
        }

        return@withContext latestResult ?: SubscriptionResult(
            radioId = cleanId,
            isActive = false,
            planName = "No Active Subscription",
            endDate = "Unknown",
            market = "United States",
            rawDetails = "Failed to find active subscription across queried markets."
        )
    }

    fun getSignalUrl(regionCode: String, radioId: String): String {
        val market = if (regionCode.lowercase() == "canada" || regionCode.lowercase() == "ca") "ca" else "com"
        return "https://www.siriusxm.$market/refresh"
    }
}